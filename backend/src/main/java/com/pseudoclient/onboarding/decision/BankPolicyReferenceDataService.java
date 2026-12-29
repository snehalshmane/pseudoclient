package com.pseudoclient.onboarding.decision;

import com.pseudoclient.onboarding.config.OnboardingProperties;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;

@Service
public class BankPolicyReferenceDataService {

    private final OnboardingProperties properties;

    public BankPolicyReferenceDataService(OnboardingProperties properties) {
        this.properties = properties;
    }

    public PolicyReferenceLists loadRequiredLists() {
        OnboardingProperties.Policy policy = properties.decision().referencePolicy();
        return new PolicyReferenceLists(
                requireList(policy.euMemberStates()),
                requireList(policy.prohibitedNaceCodes()),
                requireList(policy.sanctionedHighRiskCountries())
        );
    }

    private static List<String> requireList(List<String> configured) {
        if (configured == null || configured.stream().anyMatch(Objects::isNull)) {
            throw new PolicyReferenceDataUnavailableException();
        }
        return configured.stream().map(String::trim).toList();
    }

    public record PolicyReferenceLists(
            List<String> euMemberStates,
            List<String> prohibitedNaceCodes,
            List<String> sanctionedHighRiskCountries
    ) {
        public PolicyReferenceLists {
            euMemberStates = List.copyOf(euMemberStates);
            prohibitedNaceCodes = List.copyOf(prohibitedNaceCodes);
            sanctionedHighRiskCountries = List.copyOf(sanctionedHighRiskCountries);
        }
    }

    public static class PolicyReferenceDataUnavailableException extends RuntimeException {
        public static final String MESSAGE = "Bank policy reference list unavailable during evaluation.";

        public PolicyReferenceDataUnavailableException() {
            super(MESSAGE);
        }
    }
}
