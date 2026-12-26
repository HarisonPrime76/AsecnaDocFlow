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
import com.mycompany.asecnadocflow.dao.query.Query;
import com.mycompany.asecnadocflow.dao.query.Query.RequeteSql;
import com.mycompany.asecnadocflow.model.Bordereau;
import com.mycompany.asecnadocflow.model.Product;
import com.mycompany.asecnadocflow.util.DateUtil;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

public class ProductDAO {

    @FunctionalInterface
    private interface ParamBinder {
        void bind(PreparedStatement ps) throws SQLException;
    }

    @FunctionalInterface
    private interface RowMapper<T> {
        T map(ResultSet rs) throws SQLException;
    }

    public ResultatDao insertBatchAtomique(String numFacture, List<Product> products) {
        if (products == null || products.isEmpty()) return new ResultatDao.Succes(0);
        String numPropre = Objects.requireNonNullElse(numFacture, "").strip();
        return TransactionRunner.executerResultat(numPropre, conn -> {
            if (existe(conn, Query.SQL_EXISTS_NUM_FACTURE, ps -> ps.setString(1, numPropre))) {
                return new ResultatDao.Doublon(numPropre);
            }
            Product premier = products.getFirst();
            int bordereauId = insererNouveauBordereau(conn, new Bordereau(
                    0, numPropre, premier.getDateBordereau(),
                    premier.getReference(), premier.getOrigine(),
                    premier.isOcr(), premier.getSourceType()
            ));
            return new ResultatDao.Succes(executerBatchProduits(conn, bordereauId, products));
        });
    }

    public ResultatDao updateAtomique(Product product) {
        if (product == null || product.getId() <= 0) {
            return new ResultatDao.Introuvable(product != null ? product.getId() : 0);
        }
        String numPropre = Objects.requireNonNullElse(product.getNumFacture(), "").strip();
        String sqlProd = Query.sqlPour(new RequeteSql.Ecriture(RequeteSql.Ecriture.Kind.UPDATE_PRODUIT));
        String sqlBord = Query.sqlPour(new RequeteSql.Ecriture(RequeteSql.Ecriture.Kind.UPDATE_BORDEREAU));
        return TransactionRunner.executerResultat(numPropre, conn -> {
            if (product.getBordereauId() > 0 && existe(conn, Query.SQL_EXISTS_NUM_FACTURE_AUTRE_BORDEREAU, ps -> {
                ps.setString(1, numPropre);
                ps.setInt(2, product.getBordereauId());
            })) {
                return new ResultatDao.Doublon(numPropre);
            }
            int modifiees = executerUpdate(conn, sqlProd, ps -> {
                lierChampsProduit(ps, product);
                ps.setInt(8, product.getId());
            });
            if (modifiees == 0) return new ResultatDao.Introuvable(product.getId());

            if (product.getBordereauId() > 0) {
                executerUpdate(conn, sqlBord, ps -> {
                    ps.setString(1, numPropre);
                    ps.setString(2, product.getDateBordereau() != null ? product.getDateBordereau().toString() : "");
                    ps.setString(3, Objects.requireNonNullElse(product.getReference(), "").strip());
                    ps.setString(4, Objects.requireNonNullElse(product.getOrigine(), "").strip());
                    ps.setInt(5, product.getBordereauId());
                });
            }
            return new ResultatDao.Succes(modifiees);
        });
    }

    public ResultatDao deleteAtomique(int produitId) {
        if (produitId <= 0) return new ResultatDao.Introuvable(produitId);
        String sqlDel = Query.sqlPour(new RequeteSql.Ecriture(RequeteSql.Ecriture.Kind.DELETE_PRODUIT));
        String sqlClean = Query.sqlPour(new RequeteSql.Ecriture(RequeteSql.Ecriture.Kind.CLEAN_EMPTY_BORDEREAU));
        return TransactionRunner.executerResultat("", conn -> {
            int supprimees = executerUpdate(conn, sqlDel, ps -> ps.setInt(1, produitId));
            if (supprimees == 0) return new ResultatDao.Introuvable(produitId);
            try (Statement st = conn.createStatement()) {
                st.executeUpdate(sqlClean);
            }
            return new ResultatDao.Succes(supprimees);
        });
    }

    public Optional<Product> findById(int id) {
        if (id <= 0) return Optional.empty();
        String sql = """
                SELECT p.*, b.num_facture, b.date_bordereau, b.reference, b.origine, b.is_ocr
                FROM product p INNER JOIN bordereau b ON p.bordereau_id = b.id
                WHERE p.id = ? LIMIT 1
                """;
        return lister(sql, ps -> ps.setInt(1, id), this::mapResultSet).stream().findFirst();
    }

    public List<Product> findAllPaginated(int page, int numberPerPage) {
        return lister(Query.SQL_SELECT_PAGINATED, ps -> {
            ps.setInt(1, numberPerPage);
            ps.setInt(2, Math.max(0, (page - 1) * numberPerPage));
        }, this::mapResultSet);
    }

    public List<Product> findByNumFacture(String numFacture) {
        return lister(Query.SQL_FIND_BY_NUM_FACTURE,
                ps -> ps.setString(1, Objects.requireNonNullElse(numFacture, "").strip()),
                this::mapResultSet);
    }

    public List<String> findAllDistinctNumFactures() {
        return lister(Query.SQL_DISTINCT_FACTURES, ps -> {}, rs -> rs.getString("num_facture"));
    }

    public List<Product> findRecentFacturesGrouped(int limit) {
        return lister(Query.SQL_FIND_RECENT_FACTURES, ps -> ps.setInt(1, limit), rs -> {
            Product p = new Product();
            p.setBordereauId(rs.getInt("bordereau_id"));
            p.setNumFacture(rs.getString("num_facture"));
            p.setDateBordereau(DateUtil.parseFlexible(rs.getString("date_bordereau")));
            p.setReference(rs.getString("reference"));
            p.setOrigine(rs.getString("origine"));
            p.setOcr(rs.getBoolean("is_ocr"));
            p.setSourceType(rs.getString("source_type"));
            p.setEstRecent(rs.getBoolean("est_recent"));
            p.setDesignation(rs.getString("designation"));
            p.setQuantite(rs.getInt("quantite"));
            p.setPrixTotal(rs.getInt("prix_total"));
            return p;
        });
    }

    public List<Product> searchPaginated(String motCle, int page, int numberPerPage) {
        String motif = motifRecherche(motCle);
        return lister(Query.SQL_SEARCH_PAGINATED, ps -> {
            for (int i = 1; i <= 5; i++) ps.setString(i, motif);
            ps.setInt(6, numberPerPage);
            ps.setInt(7, Math.max(0, (page - 1) * numberPerPage));
        }, this::mapResultSet);
    }

    public int countAll() {
        return (int) scalaire(Query.sqlPour(new RequeteSql.Compteur(RequeteSql.Compteur.Kind.TOTAL_PRODUITS)), ps -> {});
    }

    public int countDistinctFactures() {
        return (int) scalaire(Query.sqlPour(new RequeteSql.Compteur(RequeteSql.Compteur.Kind.FACTURES_DISTINCTES)), ps -> {});
    }

    public int countAnomaliesOcr() {
        return (int) scalaire(Query.sqlPour(new RequeteSql.Compteur(RequeteSql.Compteur.Kind.ANOMALIES_OCR)), ps -> {});
    }

    public long sumTotalMontant() {
        return scalaire(Query.SQL_SUM_MONTANT, ps -> {});
    }

    public int countByKeyword(String motCle) {
        String motif = motifRecherche(motCle);
        return (int) scalaire(Query.SQL_COUNT_BY_KEYWORD, ps -> {
            for (int i = 1; i <= 5; i++) ps.setString(i, motif);
        });
    }

    public boolean existsByNumFacture(String numFacture) {
        if (numFacture == null || numFacture.isBlank()) return false;
        try (Connection conn = DBConnect.getConnection()) {
            return existe(conn, Query.SQL_EXISTS_NUM_FACTURE, ps -> ps.setString(1, numFacture.strip()));
        } catch (SQLException e) {
            return false;
        }
    }

    private <T> List<T> lister(String sql, ParamBinder binder, RowMapper<T> mapper) {
        List<T> out = new ArrayList<>();
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            binder.bind(ps);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(mapper.map(rs));
            }
        } catch (SQLException ignored) {}
        return List.copyOf(out);
    }

    private long scalaire(String sql, ParamBinder binder) {
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            binder.bind(ps);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0L;
            }
        } catch (SQLException e) {
            return 0L;
        }
    }

    private boolean existe(Connection conn, String sql, ParamBinder binder) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            binder.bind(ps);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private int executerUpdate(Connection conn, String sql, ParamBinder binder) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            binder.bind(ps);
            return ps.executeUpdate();
        }
    }

    private int insererNouveauBordereau(Connection conn, Bordereau b) throws SQLException {
        String sql = Query.sqlPour(new RequeteSql.Ecriture(RequeteSql.Ecriture.Kind.INSERT_BORDEREAU));
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, Objects.requireNonNullElse(b.getNumFacture(), "").strip());
            ps.setString(2, b.getDateBordereau() != null ? b.getDateBordereau().toString() : "");
            ps.setString(3, Objects.requireNonNullElse(b.getReference(), "").strip());
            ps.setString(4, Objects.requireNonNullElse(b.getOrigine(), "").strip());
            ps.setBoolean(5, b.isOcr());
            ps.setString(6, b.getSourceType());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) return keys.getInt(1);
            }
        }
        throw new SQLException("Impossible de créer le bordereau " + b.getNumFacture());
    }

    private int executerBatchProduits(Connection conn, int bordereauId, List<Product> products) throws SQLException {
        String sql = Query.sqlPour(new RequeteSql.Ecriture(RequeteSql.Ecriture.Kind.INSERT_PRODUIT));
        int ajouts = 0;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (Product p : products) {
                ps.setInt(1, bordereauId);
                ps.setString(2, p.getDesignation());
                ps.setInt(3, p.getQuantite());
                ps.setInt(4, p.getPrixUnitaire());
                ps.setInt(5, p.getPrixTotal());
                ps.setString(6, p.getObservation());
                ps.setString(7, p.getPoids());
                ps.setString(8, p.getColisage());
                ps.addBatch();
            }
            for (int r : ps.executeBatch()) {
                if (r >= 0 || r == Statement.SUCCESS_NO_INFO) ajouts++;
            }
        }
        return ajouts;
    }

    private static void lierChampsProduit(PreparedStatement ps, Product p) throws SQLException {
        ps.setString(1, p.getDesignation());
        ps.setInt(2, p.getQuantite());
        ps.setInt(3, p.getPrixUnitaire());
        ps.setInt(4, p.getPrixTotal());
        ps.setString(5, p.getObservation());
        ps.setString(6, p.getPoids());
        ps.setString(7, p.getColisage());
    }

    private static String motifRecherche(String motCle) {
        return "%" + Objects.requireNonNullElse(motCle, "").strip().toLowerCase(Locale.ROOT) + "%";
    }

    private Product mapResultSet(ResultSet rs) throws SQLException {
        Product p = new Product(
                rs.getInt("id"), rs.getInt("bordereau_id"), rs.getString("designation"),
                rs.getInt("quantite"), rs.getInt("prix_unitaire"),
                rs.getString("observation"), rs.getString("poids"), rs.getString("colisage")
        );
        p.setPrixTotal(rs.getInt("prix_total"));
        p.setNumFacture(rs.getString("num_facture"));
        p.setDateBordereau(DateUtil.parseFlexible(rs.getString("date_bordereau")));
        p.setReference(rs.getString("reference"));
        p.setOrigine(rs.getString("origine"));
        p.setOcr(rs.getBoolean("is_ocr"));
        return p;
    }
}
