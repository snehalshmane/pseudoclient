package com.pseudoclient.onboarding.service;

import org.junit.jupiter.api.Test;

import java.time.Year;
import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class ApplicationReferenceGeneratorTest {

    @Test
    void issuesUniqueReferencesInExpectedFormat() {
        ApplicationReferenceGenerator generator = new ApplicationReferenceGenerator();
        Set<String> references = new HashSet<>();
        for (int i = 0; i < 25; i++) {
            references.add(generator.next());
        }

        String year = String.valueOf(Year.now().getValue());
        assertThat(references).hasSize(25);
        assertThat(references).allMatch(ref -> ref.matches("^PC-EU-" + year + "-\\d{6}$"));
        assertThat(references).contains("PC-EU-" + year + "-000001");
    }
}
