package com.pseudoclient.onboarding.service;

import org.springframework.http.HttpStatus;

import java.time.LocalDate;
import java.time.Period;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.regex.Pattern;

import com.pseudoclient.onboarding.exception.OnboardingException;

final class ValidationSupport {

    private static final Pattern DISPLAY_DATE = Pattern.compile("^\\d{2}/\\d{2}/\\d{4}$");
    private static final DateTimeFormatter DISPLAY_DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT);
    private static final int MINIMUM_AGE = 18;

    private ValidationSupport() {
    }

    static LocalDate parseDisplayDate(String value, String formatMessage, String calendarMessage) {
        if (value == null || !DISPLAY_DATE.matcher(value.trim()).matches()) {
            throw new OnboardingException(HttpStatus.BAD_REQUEST, formatMessage);
        }
        try {
            return LocalDate.parse(value.trim(), DISPLAY_DATE_FORMAT);
        } catch (DateTimeParseException ex) {
            throw new OnboardingException(HttpStatus.BAD_REQUEST, calendarMessage);
        }
    }

    static void requireAdult(LocalDate dateOfBirth, String message) {
        if (Period.between(dateOfBirth, LocalDate.now()).getYears() < MINIMUM_AGE) {
            throw new OnboardingException(HttpStatus.BAD_REQUEST, message);
        }
    }

    static String requireText(String value, String message) {
        if (value == null || value.trim().isEmpty()) {
            throw new OnboardingException(HttpStatus.BAD_REQUEST, message);
        }
        return value.trim();
    }

    static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
