package com.mycompany.asecnadocflow.service.pdfService;

/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */

/**
 *
 * @author Ivan Elric
 */


public sealed interface ResultatEnregistrementLot
        permits ResultatEnregistrementLot.Succes,
                ResultatEnregistrementLot.Doublon,
                ResultatEnregistrementLot.Invalide,
                ResultatEnregistrementLot.EchecTechnique {

    record Succes(String numFacture, int nbInseres) implements ResultatEnregistrementLot {}

    record Doublon(String numFacture) implements ResultatEnregistrementLot {}

    record Invalide(String message) implements ResultatEnregistrementLot {}

    record EchecTechnique(String raison) implements ResultatEnregistrementLot {}
}
