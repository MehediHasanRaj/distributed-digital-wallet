package com.raj.wallet.health;

import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;


// custom actuator implementation, like, wallet depends on fraud service
@Component
public class FraudServiceHealthIndicator
        implements HealthIndicator {

    @Override
    public Health health() {

        boolean fraudServiceAvailable = true;

        if (fraudServiceAvailable) {
            return Health.up()
                    .withDetail("Fraud Service", "Available")
                    .build();
        }

        return Health.down()
                .withDetail(
                        "Fraud Service",
                        "Unavailable"
                )
                .build();

    }

}