package com.pseudoclient.onboarding;

import com.pseudoclient.onboarding.assistant.OpenRouterProperties;
import com.pseudoclient.onboarding.config.OnboardingProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@EnableConfigurationProperties({OnboardingProperties.class, OpenRouterProperties.class})
public class OnboardingBackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(OnboardingBackendApplication.class, args);
    }
}
