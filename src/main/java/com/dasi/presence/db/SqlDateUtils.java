package com.dasi.presence.db;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * Outils simples pour convertir les dates et heures entre Java ({@link LocalDate}, {@link LocalTime},
 * {@link LocalDateTime}) et le format texte stocké dans SQLite.
 */
public final class SqlDateUtils {

    public static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ISO_LOCAL_DATE;
    public static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");
    public static final DateTimeFormatter DATETIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private SqlDateUtils() {
    }

    /**
     * Convertit une date Java en texte {@code yyyy-MM-dd}.
     */
    public static String formatDate(LocalDate date) {
        if (date == null) {
            return null;
        }
        return date.format(DATE_FORMATTER);
    }

    /**
     * Convertit un texte {@code yyyy-MM-dd} en {@link LocalDate}.
     */
    public static LocalDate parseDate(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return LocalDate.parse(value.trim(), DATE_FORMATTER);
    }

    /**
     * Convertit une heure Java en texte {@code HH:mm}.
     */
    public static String formatTime(LocalTime time) {
        if (time == null) {
            return null;
        }
        return time.format(TIME_FORMATTER);
    }

    /**
     * Convertit un texte {@code HH:mm} (ou format ISO) en {@link LocalTime}.
     */
    public static LocalTime parseTime(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String texte = value.trim();
        try {
            return LocalTime.parse(texte, TIME_FORMATTER);
        } catch (DateTimeParseException ignored) {
            return LocalTime.parse(texte, DateTimeFormatter.ISO_LOCAL_TIME);
        }
    }

    /**
     * Convertit une date-heure Java en texte {@code yyyy-MM-dd HH:mm:ss}.
     */
    public static String formatDateTime(LocalDateTime dateTime) {
        if (dateTime == null) {
            return null;
        }
        return dateTime.format(DATETIME_FORMATTER);
    }

    /**
     * Convertit un texte {@code yyyy-MM-dd HH:mm:ss} (ou format ISO) en {@link LocalDateTime}.
     */
    public static LocalDateTime parseDateTime(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String texte = value.trim();
        try {
            return LocalDateTime.parse(texte, DATETIME_FORMATTER);
        } catch (DateTimeParseException ignored) {
            return LocalDateTime.parse(texte, DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        }
    }
}
