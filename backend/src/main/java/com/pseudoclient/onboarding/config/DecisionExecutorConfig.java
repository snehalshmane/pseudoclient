package com.pseudoclient.onboarding.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

@Configuration
@EnableAsync
public class DecisionExecutorConfig {

    @Bean(name = "decisionExecutor")
    public Executor decisionExecutor(OnboardingProperties properties) {
        OnboardingProperties.Decision decision = properties.decision();
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(decision.corePoolSize());
        executor.setMaxPoolSize(decision.maxPoolSize());
        executor.setQueueCapacity(decision.queueCapacity());
        executor.setThreadNamePrefix("decision-eval-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(5);
        executor.initialize();
        return executor;
    }
}
