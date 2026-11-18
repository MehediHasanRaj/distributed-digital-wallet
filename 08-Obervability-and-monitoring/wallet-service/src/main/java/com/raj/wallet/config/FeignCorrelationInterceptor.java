package com.raj.wallet.config;

import feign.RequestInterceptor;
import feign.RequestTemplate;
import org.slf4j.MDC;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class FeignCorrelationInterceptor {

    @Bean
    public RequestInterceptor correlationInterceptor() {

        return new RequestInterceptor() {

            @Override
            public void apply(RequestTemplate template) {

                String correlationId =
                        MDC.get("correlationId");

                if (correlationId != null) {

                    template.header(
                            "X-Correlation-ID",
                            correlationId
                    );

                }

            }

        };

    }

}