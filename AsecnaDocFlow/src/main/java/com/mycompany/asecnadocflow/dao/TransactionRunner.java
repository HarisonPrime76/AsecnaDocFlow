/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.mycompany.asecnadocflow.dao;

/**
 *
 * @author Ivan Elric
 */

import com.mycompany.asecnadocflow.config.DBConnect;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Objects;

public final class TransactionRunner {

    @FunctionalInterface
    public interface SqlWork<T> {
        T apply(Connection conn) throws SQLException;
    }

    private TransactionRunner() {}

    public static <T> T executer(SqlWork<T> work) throws SQLException {
        Objects.requireNonNull(work, "work ne peut pas être null");
        try (Connection conn = DBConnect.getConnection()) {
            conn.setAutoCommit(false);
            try {
                T resultat = work.apply(conn);
                conn.commit();
                return resultat;
            } catch (SQLException e) {
                rollbackSilencieux(conn);
                throw e;
            } finally {
                restaurerAutoCommit(conn);
            }
        }
    }

    public static ResultatDao executerResultat(String numFactureDoublon, SqlWork<ResultatDao> work) {
        String numPropre = Objects.requireNonNullElse(numFactureDoublon, "").strip();
        try {
            return executer(work);
        } catch (SQLException e) {
            return "23505".equals(e.getSQLState())
                    ? new ResultatDao.Doublon(numPropre)
                    : new ResultatDao.EchecSql(e.getMessage());
        }
    }

    private static void rollbackSilencieux(Connection conn) {
        try {
            conn.rollback();
        } catch (SQLException ignored) {}
    }

    private static void restaurerAutoCommit(Connection conn) {
        try {
            conn.setAutoCommit(true);
        } catch (SQLException ignored) {}
    }
}
