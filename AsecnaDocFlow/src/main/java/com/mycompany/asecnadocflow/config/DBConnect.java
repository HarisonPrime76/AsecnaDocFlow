/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.mycompany.asecnadocflow.config; 

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Comparator;

/**
 *
 * @author Ivan Elric
 */


public class DBConnect {

    private static final String DB_DIR = System.getProperty("user.home") + File.separator + ".asecnadocflow" + File.separator + "data";
    private static final String BACKUP_DIR = System.getProperty("user.home") + File.separator + ".asecnadocflow" + File.separator + "backups";
    private static final String DB_URL = "jdbc:h2:file:" + DB_DIR + File.separator + "asecna_db;CIPHER=AES;DB_CLOSE_DELAY=-1;CACHE_SIZE=16384";
    private static final String DB_USER = "asecna_admin";
    private static final String DB_PASS = "AsecnaFileKey2026! AsecnaUserPass2026!";

    private static volatile boolean schemaInitialise = false;
    private static final Object SCHEMA_LOCK = new Object();

    public static Connection getConnection() throws SQLException {
        new File(DB_DIR).mkdirs();
        Connection conn = DriverManager.getConnection(DB_URL, DB_USER, DB_PASS);
        assurerSchemaInitialise(conn);
        return conn;
    }

    private static void assurerSchemaInitialise(Connection conn) {
        if (schemaInitialise) return;
        synchronized (SCHEMA_LOCK) {
            if (schemaInitialise) return;
            initialiserSchema(conn);
            schemaInitialise = true;
            Thread.ofVirtual().name("ASECNA-AutoBackup").start(DBConnect::creerBackupAutomatiqueQuotidien);
        }
    }

    private static void initialiserSchema(Connection conn) {
        String sqlBordereau = """
            CREATE TABLE IF NOT EXISTS bordereau (
                id INT AUTO_INCREMENT PRIMARY KEY,
                num_facture VARCHAR(100) NOT NULL UNIQUE,
                date_bordereau VARCHAR(30) NOT NULL,
                reference VARCHAR(255),
                origine VARCHAR(150),
                is_ocr BOOLEAN NOT NULL DEFAULT FALSE,
                source_type VARCHAR(20) NOT NULL DEFAULT 'MANUEL',
                created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
            )
            """;

        String sqlProduct = """
            CREATE TABLE IF NOT EXISTS product (
                id INT AUTO_INCREMENT PRIMARY KEY,
                bordereau_id INT NOT NULL,
                designation VARCHAR(500) NOT NULL,
                quantite INT NOT NULL,
                prix_unitaire INT NOT NULL,
                prix_total INT NOT NULL,
                observation VARCHAR(500),
                poids VARCHAR(100),
                colisage VARCHAR(100),
                CONSTRAINT fk_bordereau FOREIGN KEY (bordereau_id)
                    REFERENCES bordereau(id) ON DELETE CASCADE
            )
            """;

        String[] migrations = {
            "CREATE INDEX IF NOT EXISTS idx_bordereau_num ON bordereau(num_facture)",
            "CREATE INDEX IF NOT EXISTS idx_bordereau_created ON bordereau(created_at DESC)"
        };

        try (Statement stmt = conn.createStatement()) {
            stmt.execute(sqlBordereau);
            stmt.execute(sqlProduct);
            for (String sql : migrations) stmt.execute(sql);
        } catch (SQLException e) {
            System.err.println("Erreur initialisation base H2 chiffrée : " + e.getMessage());
        }
    }

    public static boolean creerBackup(File fichierZipDestination) {
        if (fichierZipDestination == null) return false;
        String sqlBackup = "BACKUP TO '" + fichierZipDestination.getAbsolutePath().replace("'", "''") + "'";
        try (Connection conn = getConnection(); Statement stmt = conn.createStatement()) {
            stmt.execute(sqlBackup);
            return true;
        } catch (SQLException e) {
            System.err.println("Erreur lors de la sauvegarde H2 : " + e.getMessage());
            return false;
        }
    }

    public static void creerBackupAutomatiqueQuotidien() {
        try {
            File dir = new File(BACKUP_DIR);
            if (!dir.exists()) dir.mkdirs();

            File backupJour = new File(dir, "asecna_backup_" + LocalDate.now() + ".zip");
            if (!backupJour.exists()) creerBackup(backupJour);

            File[] fichiers = dir.listFiles((d, name) -> name.startsWith("asecna_backup_") && name.endsWith(".zip"));
            if (fichiers != null && fichiers.length > 7) {
                Arrays.sort(fichiers, Comparator.comparingLong(File::lastModified));
                for (int i = 0; i < fichiers.length - 7; i++) fichiers[i].delete();
            }
        } catch (Exception e) {
            System.err.println("Erreur backup automatique : " + e.getMessage());
        }
    }
}
