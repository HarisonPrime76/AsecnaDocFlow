/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.mycompany.asecnadocflow.util;

/**
 *
 * @author Ivan Elric
 */

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;

public final class DateUtil {

    private static final DateTimeFormatter FORMAT_FR = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final List<DateTimeFormatter> PARSEURS = List.of(FORMAT_FR, DateTimeFormatter.ISO_LOCAL_DATE);

    private DateUtil() {}

    public static LocalDate parseFlexible(String dateStr) {
        if (dateStr == null || dateStr.isBlank()) {
            return LocalDate.now();
        }
        String propre = dateStr.strip();
        String normaliseFr = propre.replace('-', '/');
        for (DateTimeFormatter fmt : PARSEURS) {
            try {
                return LocalDate.parse(fmt == FORMAT_FR ? normaliseFr : propre, fmt);
            } catch (DateTimeParseException ignored) {}
        }
        return LocalDate.now();
    }

    public static String formatFr(LocalDate date) {
        return date != null ? date.format(FORMAT_FR) : "";
    }
}
