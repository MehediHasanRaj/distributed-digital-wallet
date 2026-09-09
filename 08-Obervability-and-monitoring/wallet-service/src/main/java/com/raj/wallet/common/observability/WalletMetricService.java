package com.raj.wallet.common.observability;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class WalletMetricService {

    private final MeterRegistry meterRegistry;

    private Counter walletCreatedCounter;

    public WalletMetricService(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
    }

    @PostConstruct
    public void init() {

        walletCreatedCounter = Counter.builder("wallet.created.total")
                .description("Total wallets created")
                .register(meterRegistry);
    }

    public void walletCreated() {
        walletCreatedCounter.increment();

        log.info("Wallet created metric incremented");
    }
}