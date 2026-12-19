package com.raj.wallet.wallet.service;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

@Component
public class WalletObservability {

    private final MeterRegistry meterRegistry;

    public WalletObservability(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
    }

    public void recordOperation(String operation, String outcome, long durationNanos) {

        Counter.builder("wallet.operations")
                .description("Wallet business operations")
                .tag("operation", operation)
                .tag("outcome", outcome)
                .register(meterRegistry)
                .increment();

        Timer.builder("wallet.operation.duration")
                .description("Wallet operation duration")
                .tag("operation", operation)
                .register(meterRegistry)
                .record(durationNanos, TimeUnit.NANOSECONDS);
    }
}