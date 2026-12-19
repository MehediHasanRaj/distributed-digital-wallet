package com.raj.wallet.wallet.service;

import com.raj.wallet.common.observability.WalletMetricService;
import com.raj.wallet.identity.client.IdentityFeignClient;
import com.raj.wallet.identity.dto.UserSummaryResponse;
import com.raj.wallet.wallet.dto.request.CreateWalletRequest;
import com.raj.wallet.wallet.dto.request.DepositRequest;
import com.raj.wallet.wallet.dto.request.WithdrawRequest;
import com.raj.wallet.wallet.dto.response.WalletResponse;
import com.raj.wallet.wallet.entity.Wallet;
import com.raj.wallet.wallet.enums.WalletStatus;
import com.raj.wallet.wallet.exception.InsufficientBalanceException;
import com.raj.wallet.wallet.exception.WalletAlreadyExistsException;
import com.raj.wallet.wallet.exception.WalletFrozenException;
import com.raj.wallet.wallet.exception.WalletNotFoundException;
import com.raj.wallet.wallet.mapper.WalletMapper;
import com.raj.wallet.wallet.repository.WalletRepository;
import io.github.resilience4j.bulkhead.annotation.Bulkhead;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import io.github.resilience4j.retry.annotation.Retry;
import io.github.resilience4j.timelimiter.annotation.TimeLimiter;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class WalletServiceImpl implements WalletService {

    private final WalletRepository walletRepository;
    private final WalletMapper walletMapper;


    //Openfegn client
    private final IdentityFeignClient identityFeignClient;

    // for micrometer(metrics)
    private final WalletMetricService walletMetricService;

//    This is for observability
    private final WalletObservability walletObservability;


    @Override
    @Transactional
    public WalletResponse createWallet(CreateWalletRequest request) {

        //check user exist or not
        identityFeignClient.getUser(request.userId());

        //check wallet exist already or not
        if (walletRepository.existsByUserId(request.userId())) {
            throw new WalletAlreadyExistsException(request.userId());
        }

        log.info("Creating wallet for user {}", request.userId());

        Wallet wallet = new Wallet();
        wallet.setUserId(request.userId());
        wallet.setCurrency(request.currency());

        Wallet saved = walletRepository.save(wallet);

        //Increament metric
        walletMetricService.walletCreated();

        log.info("Wallet {} created successfully", saved.getWalletId());

        return walletMapper.toResponse(saved);
    }





    // Adding Circuit breaker
    @RateLimiter(name = "walletRateLimiter")
    @Retry(name = "identityRetry")
    @TimeLimiter(name = "identityTimeout")
    @Bulkhead(
            name = "identityBulkhead",
            type = Bulkhead.Type.THREADPOOL
    )
    @CircuitBreaker(
            name = "identityCircuitBreaker",
            fallbackMethod = "identityFallback"
    )
    public CompletableFuture<UserSummaryResponse> getUser(UUID userId) {

        return CompletableFuture.supplyAsync(() ->
                identityFeignClient.getUser(userId)
        );
    }

    private CompletableFuture<UserSummaryResponse> identityFallback(UUID userId,
            Throwable throwable) {

        return CompletableFuture.completedFuture(
                new UserSummaryResponse(
                        userId,
                        "Identity Service Unavailable",
                        "unknown",
                        "mehedihasanraj.com",
                        "unavailable"
                )
        );
    }


    @Override
    public WalletResponse getWallet(String walletId) {

        Wallet wallet = findWallet(walletId);

        return walletMapper.toResponse(wallet);
    }

    @Override
    @Transactional
    public WalletResponse deposit(String walletId,
                                  DepositRequest request) {

        long start = System.nanoTime();

        String outcome = "success";

        try {

            Wallet wallet = findWallet(walletId);
            validateActive(wallet);
            wallet.setBalance(wallet.getBalance().add(request.amount()));

            log.info("Deposit completed for wallet {}", walletId);

            return walletMapper.toResponse(wallet);

        } catch (RuntimeException exception) {
            outcome = "failure";
            throw exception;
        } finally {

            walletObservability.recordOperation(
                    "deposit",
                    outcome,
                    System.nanoTime() - start
            );
        }
    }

    @Override
    @Transactional
    public WalletResponse withdraw(String walletId,
                                   WithdrawRequest request) {

        Wallet wallet = findWallet(walletId);

        validateActive(wallet);

        validateBalance(wallet, request.amount());

        wallet.setBalance(
                wallet.getBalance().subtract(request.amount())
        );

        log.info("Withdraw {} from wallet {}",
                request.amount(),
                walletId);

        return walletMapper.toResponse(wallet);
    }

    @Override
    @Transactional
    public void freezeWallet(String walletId) {

        Wallet wallet = findWallet(walletId);

        wallet.setStatus(WalletStatus.FROZEN);

    }

    @Override
    @Transactional
    public void unfreezeWallet(String walletId) {

        Wallet wallet = findWallet(walletId);

        wallet.setStatus(WalletStatus.ACTIVE);

    }

    private Wallet findWallet(String walletId) {

        return walletRepository.findByWalletId(UUID.fromString(walletId))
                .orElseThrow(() -> new WalletNotFoundException(walletId));
    }

    private void validateActive(Wallet wallet) {

        if (wallet.getStatus() != WalletStatus.ACTIVE) {
            throw new WalletFrozenException();
        }

    }

    private void validateBalance(Wallet wallet,
                                 BigDecimal amount) {

        if (wallet.getBalance().compareTo(amount) < 0) {
            throw new InsufficientBalanceException();
        }

    }

}