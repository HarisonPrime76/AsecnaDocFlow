/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.mycompany.asecnadocflow.service;

/**
 *
 * @author Ivan Elric
 */


import com.mycompany.asecnadocflow.service.pdfService.ResultatEnregistrementLot;
import com.mycompany.asecnadocflow.dao.ProductDAO;
import com.mycompany.asecnadocflow.dao.ResultatDao;
import com.mycompany.asecnadocflow.model.Product;
import com.mycompany.asecnadocflow.util.Task.QueryCacheManager;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

public class ProductService {

    private final ProductDAO productDAO;

    public ProductService() {
        this(new ProductDAO());
    }

    public ProductService(ProductDAO productDAO) {
        this.productDAO = Objects.requireNonNull(productDAO, "productDAO ne peut pas être null");
    }

    public static Optional<String> valider(Product p) {
        if (p == null) {
            return Optional.of("Article manquant.");
        }
        if (p.getNumFacture() == null || p.getNumFacture().isBlank()
                || p.getDesignation() == null || p.getDesignation().isBlank()) {
            return Optional.of("Veuillez remplir le N° Facture, la désignation, la quantité et le prix unitaire.");
        }
        if (p.getQuantite() < 0 || p.getPrixUnitaire() < 0) {
            return Optional.of("La quantité et le prix unitaire doivent être positifs ou nuls.");
        }
        return Optional.empty();
    }

    public static boolean estValeurManquante(String val) {
        if (val == null || val.isBlank()) {
            return true;
        }
        String upper = val.strip().toUpperCase(Locale.ROOT);
        return upper.equals("N/A") || upper.startsWith("N/A-");
    }

    public static boolean contientAnomalieOcr(Product p) {
        return p != null && p.isOcr() && (
                estValeurManquante(p.getNumFacture())
                        || estValeurManquante(p.getOrigine())
                        || estValeurManquante(p.getReference())
                        || estValeurManquante(p.getDesignation())
                        || p.getQuantite() <= 0
        );
    }

    public ResultatEnregistrementLot enregistrerFactureComplete(String numFacture, List<Product> articles) {
        String numPropre = Objects.requireNonNullElse(numFacture, "").strip();
        if (numPropre.isEmpty()) {
            return new ResultatEnregistrementLot.Invalide("Veuillez renseigner le N° de facture.");
        }
        if (articles == null || articles.isEmpty()) {
            return new ResultatEnregistrementLot.Invalide("Veuillez ajouter au moins un article avant d'enregistrer.");
        }

        List<Product> valides = articles.stream()
                .filter(Objects::nonNull)
                .filter(p -> !"Article non détecté".equals(p.getDesignation()))
                .filter(p -> valider(p).isEmpty())
                .toList();
        if (valides.isEmpty()) {
            return new ResultatEnregistrementLot.Invalide("Aucun article valide à enregistrer.");
        }

        return switch (productDAO.insertBatchAtomique(numPropre, valides)) {
            case ResultatDao.Succes s -> {
                if (s.nbLignes() > 0) {
                    QueryCacheManager.invaliderTout();
                    yield new ResultatEnregistrementLot.Succes(numPropre, s.nbLignes());
                }
                yield new ResultatEnregistrementLot.EchecTechnique("Aucune ligne insérée en base H2.");
            }
            case ResultatDao.Doublon d -> new ResultatEnregistrementLot.Doublon(d.numFacture());
            case ResultatDao.Introuvable i -> new ResultatEnregistrementLot.EchecTechnique("Bordereau introuvable.");
            case ResultatDao.EchecSql err -> new ResultatEnregistrementLot.EchecTechnique(err.message());
        };
    }

    public Optional<Product> trouverPremierArticle(String numFacture) {
        return listerParFacture(numFacture).stream().findFirst();
    }

    public boolean enregistrerOuModifier(Product product) {
        if (valider(product).isPresent() || product.getId() <= 0) {
            return false;
        }
        return mutationReussie(productDAO.updateAtomique(product));
    }

    public boolean supprimer(int id) {
        return id > 0 && mutationReussie(productDAO.deleteAtomique(id));
    }

    private static boolean mutationReussie(ResultatDao resultat) {
        return switch (resultat) {
            case ResultatDao.Succes s -> {
                if (s.nbLignes() > 0) {
                    QueryCacheManager.invaliderTout();
                    yield true;
                }
                yield false;
            }
            case ResultatDao.Introuvable i -> false;
            case ResultatDao.Doublon d -> false;
            case ResultatDao.EchecSql err -> false;
        };
    }

    public List<Product> rechercherOuListerPage(String motCle, int page, int lignesParPage) {
        return (motCle == null || motCle.isBlank())
                ? productDAO.findAllPaginated(page, lignesParPage)
                : productDAO.searchPaginated(motCle.strip(), page, lignesParPage);
    }

    public int compterTotal(String motCle) {
        return (motCle == null || motCle.isBlank())
                ? productDAO.countAll()
                : productDAO.countByKeyword(motCle.strip());
    }

    public List<Product> listerParFacture(String numFacture) {
        return productDAO.findByNumFacture(numFacture);
    }

    public List<String> listerNumerosFactures() {
        return productDAO.findAllDistinctNumFactures();
    }

    public long calculerMontantGlobal() {
        return productDAO.sumTotalMontant();
    }

    public int compterFacturesDistinctes() {
        return productDAO.countDistinctFactures();
    }

    public List<Product> listerDernieresFactures(int limite) {
        return productDAO.findRecentFacturesGrouped(limite);
    }

    public int compterAnomaliesOcr() {
        return productDAO.countAnomaliesOcr();
    }

    public boolean factureExisteDeja(String numFacture) {
        return productDAO.existsByNumFacture(numFacture);
    }
}
