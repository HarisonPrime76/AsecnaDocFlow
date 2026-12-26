/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.mycompany.asecnadocflow.util;

/**
 *
 * @author Ivan Elric
 * 
 */

import javafx.geometry.Pos;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

public final class TableColumnUtil {

    private static final DecimalFormat FORMAT_PRIX = creerFormateur();

    private TableColumnUtil() {}

    private static DecimalFormat creerFormateur() {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.FRANCE);
        symbols.setGroupingSeparator(' ');
        return new DecimalFormat("#,##0", symbols);
    }

    public static String formaterMontant(long montant) {
        return FORMAT_PRIX.format(montant) + " Ar";
    }

    public static <T> void appliquerFormatMonetaire(TableColumn<T, Integer> colonne) {
        colonne.setCellFactory(tc -> new TableCell<>() {
            @Override
            protected void updateItem(Integer prix, boolean empty) {
                super.updateItem(prix, empty);
                if (empty || prix == null) {
                    setText(null);
                } else {
                    setText(formaterMontant(prix));
                    setAlignment(Pos.CENTER_RIGHT);
                }
            }
        });
    }
}
