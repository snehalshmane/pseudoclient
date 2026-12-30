package com.pseudoclient.onboarding.assistant;

import java.util.Set;
import java.util.regex.Pattern;

/** The 19 assistant-eligible canonical field keys and their source-document allowlists. */
public final class CanonicalFields {

    public static final Set<String> CORPORATE_KEYS = Set.of(
            "corporate.legalName",
            "corporate.tradingName",
            "corporate.legalForm",
            "corporate.countryOfIncorporation",
            "corporate.companyRegistrationNumber",
            "corporate.lei",
            "corporate.vatNumber",
            "corporate.registeredStreetAddress",
            "corporate.registeredPostalCode",
            "corporate.registeredCity",
            "corporate.registeredCountry",
            "corporate.naceCode"
    );

    public static final Set<String> REPRESENTATIVE_KEYS = Set.of(
            "representative.fullLegalName",
            "representative.dateOfBirth",
            "representative.nationality",
            "representative.roleOrTitle"
    );

    public static final Set<String> SENIOR_OFFICIAL_KEYS = Set.of("seniorOfficial.roleOrPosition");

    public static final Set<String> BENEFICIAL_OWNER_SUFFIXES = Set.of(
            "fullLegalName", "dateOfBirth", "nationality", "countryOfResidence", "ownershipPercentage"
    );

    private static final Pattern BENEFICIAL_OWNER_KEY =
            Pattern.compile("^beneficialOwner\\.[A-Za-z0-9_-]{1,64}\\.(fullLegalName|dateOfBirth|nationality|countryOfResidence|ownershipPercentage)$");

    /** JSON Schema pattern covering the complete canonical-field allowlist. */
    public static final String ALLOWLIST_PATTERN =
            "^(corporate\\.(legalName|tradingName|legalForm|countryOfIncorporation|companyRegistrationNumber|lei|vatNumber|registeredStreetAddress|registeredPostalCode|registeredCity|registeredCountry|naceCode)"
                    + "|representative\\.(fullLegalName|dateOfBirth|nationality|roleOrTitle)"
                    + "|seniorOfficial\\.roleOrPosition"
                    + "|beneficialOwner\\.[A-Za-z0-9_-]{1,64}\\.(fullLegalName|dateOfBirth|nationality|countryOfResidence|ownershipPercentage))$";

    private CanonicalFields() {
    }

    public static boolean isAllowed(String key) {
        if (key == null) {
            return false;
        }
        return CORPORATE_KEYS.contains(key)
                || REPRESENTATIVE_KEYS.contains(key)
                || SENIOR_OFFICIAL_KEYS.contains(key)
                || BENEFICIAL_OWNER_KEY.matcher(key).matches();
    }

    public static boolean isAllowedForType(String detectedDocumentType, String key) {
        if (!isAllowed(key)) {
            return false;
        }
        return switch (detectedDocumentType) {
            case "CERTIFICATE_OF_INCORPORATION", "ARTICLES_OF_ASSOCIATION" -> CORPORATE_KEYS.contains(key);
            case "IDENTITY_DOCUMENT" -> REPRESENTATIVE_KEYS.contains(key)
                    || SENIOR_OFFICIAL_KEYS.contains(key)
                    || BENEFICIAL_OWNER_KEY.matcher(key).matches();
            default -> false;
        };
    }
}
