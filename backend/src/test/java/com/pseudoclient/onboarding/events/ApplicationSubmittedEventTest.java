package com.pseudoclient.onboarding.events;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ApplicationSubmittedEventTest {

    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    @Test
    void carriesReferenceSubmittedStatusSessionAndFormattedTriggerTimestamp() {
        Instant triggeredAt = Instant.parse("2026-12-29T13:14:15Z");
        ApplicationSubmittedEvent event = ApplicationSubmittedEvent.of(
                "PC-EU-2026-000042", "session-42", "Submitted for compliance review", triggeredAt);

        assertThat(event.applicationReference()).isEqualTo("PC-EU-2026-000042");
        assertThat(event.sessionId()).isEqualTo("session-42");
        assertThat(event.incomingStatus()).isEqualTo("Submitted for compliance review");
        assertThat(event.triggeredAt()).isEqualTo(triggeredAt);
        String expected = FORMAT.format(LocalDateTime.ofInstant(triggeredAt, ZoneId.systemDefault()));
        assertThat(event.triggerTimestamp()).isEqualTo(expected);
        assertThat(event.triggerTimestamp()).matches("^\\d{2}/\\d{2}/\\d{4} \\d{2}:\\d{2}:\\d{2}$");
    }

    @Test
    void rejectsAnyIncomingStatusOtherThanSubmittedForComplianceReview() {
        for (String status : new String[]{"Active", "Rejected", "IN_PROGRESS", "Submitted", "", null}) {
            assertThatThrownBy(() -> ApplicationSubmittedEvent.of(
                    "PC-EU-2026-000042", "session-42", status, Instant.now()))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void rejectsMissingReferenceSessionOrTimestamp() {
        Instant now = Instant.now();
        assertThatThrownBy(() -> ApplicationSubmittedEvent.of(" ", "session-42",
                "Submitted for compliance review", now)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ApplicationSubmittedEvent.of("PC-EU-2026-000042", null,
                "Submitted for compliance review", now)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ApplicationSubmittedEvent.of("PC-EU-2026-000042", "session-42",
                "Submitted for compliance review", null)).isInstanceOf(IllegalArgumentException.class);
    }
}
