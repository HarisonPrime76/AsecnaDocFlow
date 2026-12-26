/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.mycompany.asecnadocflow.dao;

/**
 *
 * @author Ivan Elric
 */

import java.util.Objects;

public sealed interface ResultatDao
        permits ResultatDao.Succes,
                ResultatDao.Introuvable,
                ResultatDao.Doublon,
                ResultatDao.EchecSql {

    record Succes(int nbLignes) implements ResultatDao {}

    record Introuvable(int id) implements ResultatDao {}

    record Doublon(String numFacture) implements ResultatDao {
        public Doublon {
            numFacture = Objects.requireNonNullElse(numFacture, "");
        }
    }

    record EchecSql(String message) implements ResultatDao {
        public EchecSql {
            message = Objects.requireNonNullElse(message, "Erreur SQL inconnue.");
        }
    }
}
