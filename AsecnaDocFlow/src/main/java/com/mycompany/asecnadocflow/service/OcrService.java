package com.mycompany.asecnadocflow.service;

import com.mycompany.asecnadocflow.util.Task.MemoryManager;
import com.mycompany.asecnadocflow.util.Task.TaskExecutorManager;
import net.sourceforge.tess4j.ITessAPI;
import net.sourceforge.tess4j.Tesseract;
import net.sourceforge.tess4j.TesseractException;
import net.sourceforge.tess4j.Word;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.bytedeco.javacpp.indexer.FloatIndexer;
import org.bytedeco.javacv.Java2DFrameUtils;
import org.bytedeco.opencv.opencv_core.*;

import javax.imageio.ImageIO;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.CancellationException;

import static org.bytedeco.opencv.global.opencv_core.*;
import static org.bytedeco.opencv.global.opencv_imgproc.*;



public class OcrService {

    private static OcrService instance;
    private final Tesseract tesseract;

    public record ResultatOcrDocument(String texteGlobal, List<String[]> lignesTableau) {
        public ResultatOcrDocument {
            texteGlobal = Objects.requireNonNullElse(texteGlobal, "");
            lignesTableau = (lignesTableau == null) ? List.of() : List.copyOf(lignesTableau);
        }

        public String getTexteGlobal() {
            return texteGlobal;
        }

        public List<String[]> getLignesTableau() {
            return lignesTableau;
        }
    }

    private OcrService() {
        tesseract = new Tesseract();
        tesseract.setDatapath(resoudreTessdataPath());
        tesseract.setLanguage("fra");
        tesseract.setPageSegMode(6);
        tesseract.setVariable("preserve_interword_spaces", "1");
    }

    public static synchronized OcrService getInstance() {
        if (instance == null) {
            instance = new OcrService();
        }
        return instance;
    }

    private String resoudreTessdataPath() {
        File devDir = new File("src/main/resources/tessdata");
        if (devDir.isDirectory()) {
            return devDir.getAbsolutePath();
        }
        try {
            Path targetDir = Path.of(System.getProperty("user.home"), ".asecnadocflow", "tessdata");
            Files.createDirectories(targetDir);
            Path fraFile = targetDir.resolve("fra.traineddata");
            if (Files.notExists(fraFile)) {
                try (InputStream is = getClass().getResourceAsStream("/tessdata/fra.traineddata")) {
                    if (is != null) {
                        Files.copy(is, fraFile, StandardCopyOption.REPLACE_EXISTING);
                    }
                }
            }
            return targetDir.toAbsolutePath().toString();
        } catch (Exception e) {
            return "tessdata";
        }
    }

    public ResultatOcrDocument analyserDocumentComplet(File fichier) {
        if (fichier == null || !fichier.exists()) {
            return new ResultatOcrDocument("", List.of());
        }
        TaskExecutorManager.verifierNonAnnule();
        String nom = fichier.getName().toLowerCase(Locale.ROOT);
        try (MemoryManager.MemoryScope scope = MemoryManager.openHeavyScope()) {
            if (nom.endsWith(".pdf")) {
                return extraireDepuisPdf(fichier);
            }
            BufferedImage img = scope.track(ImageIO.read(fichier));
            if (img == null) {
                return new ResultatOcrDocument("", List.of());
            }
            TaskExecutorManager.verifierNonAnnule();
            return analyserImageUniverselle(img);
        } catch (CancellationException e) {
            throw e;
        } catch (Exception e) {
            e.printStackTrace();
            return new ResultatOcrDocument("", List.of());
        }
    }

    public String extraireTexte(File fichier) {
        return analyserDocumentComplet(fichier).texteGlobal();
    }

    private ResultatOcrDocument extraireDepuisPdf(File fichierPdf) throws IOException, TesseractException {
        try (MemoryManager.MemoryScope pdfScope = MemoryManager.openScope()) {
            PDDocument document = pdfScope.track(Loader.loadPDF(fichierPdf));
            TaskExecutorManager.verifierNonAnnule();

            String texteNatif = new PDFTextStripper().getText(document);
            String upper = Objects.requireNonNullElse(texteNatif, "").toUpperCase(Locale.ROOT);
            if (upper.contains("FACTURE") && upper.contains("DESIGNATION")) {
                return new ResultatOcrDocument(texteNatif, List.of());
            }

            PDFRenderer renderer = new PDFRenderer(document);
            StringBuilder texteTotal = new StringBuilder();
            List<String[]> toutesLignes = new ArrayList<>();

            for (int page = 0; page < document.getNumberOfPages(); page++) {
                TaskExecutorManager.verifierNonAnnule();
                try (MemoryManager.MemoryScope pageScope = MemoryManager.openScope()) {
                    BufferedImage imagePage = pageScope.track(renderer.renderImageWithDPI(page, 280, ImageType.RGB));
                    TaskExecutorManager.verifierNonAnnule();
                    ResultatOcrDocument resPage = analyserImageUniverselle(imagePage);
                    texteTotal.append(resPage.texteGlobal()).append('\n');
                    toutesLignes.addAll(resPage.lignesTableau());
                }
            }
            return new ResultatOcrDocument(texteTotal.toString(), toutesLignes);
        }
    }

    private ResultatOcrDocument analyserImageUniverselle(BufferedImage source) throws TesseractException {
        try (MemoryManager.MemoryScope scope = MemoryManager.openScope()) {
            TaskExecutorManager.verifierNonAnnule();
            Mat src = scope.track(Java2DFrameUtils.toMat(source));

            if (src.cols() > src.rows()) {
                Mat rotated = scope.track(new Mat());
                rotate(src, rotated, ROTATE_90_CLOCKWISE);
                src = rotated;
            }

            Mat gray = scope.track(new Mat());
            if (src.channels() > 1) {
                cvtColor(src, gray, COLOR_BGR2GRAY);
            } else {
                gray = scope.track(src.clone());
            }

            if (gray.cols() != 2200) {
                double scale = 2200.0 / gray.cols();
                resize(gray, gray, new Size(), scale, scale, scale > 1.0 ? INTER_CUBIC : INTER_AREA);
            }

            Mat fond = scope.track(new Mat());
            Mat kernelFond = scope.track(getStructuringElement(MORPH_RECT, new Size(45, 45)));
            morphologyEx(gray, fond, MORPH_CLOSE, kernelFond);

            Mat eclaire = scope.track(new Mat());
            divide(gray, fond, eclaire, 255.0, -1);

            Mat binaryInv = scope.track(new Mat());
            adaptiveThreshold(eclaire, binaryInv, 255, ADAPTIVE_THRESH_GAUSSIAN_C, THRESH_BINARY_INV, 35, 9);

            TaskExecutorManager.verifierNonAnnule();
            Mat alignedInv = scope.track(redresserInclinaison(binaryInv));
            int[] colonnesDetectees = detecterColonnesVerticalesTableau(alignedInv);

            Mat sansBordures = scope.track(supprimerLignesTableau(alignedInv));
            Mat pageBlanche = scope.track(new Mat());
            bitwise_not(sansBordures, pageBlanche);

            BufferedImage imgPropre = scope.track(Java2DFrameUtils.toBufferedImage(pageBlanche));
            int largeurPage = pageBlanche.cols();

            TaskExecutorManager.verifierNonAnnule();
            tesseract.setPageSegMode(6);
            tesseract.setVariable("tessedit_char_whitelist", "");
            String texteGlobal = tesseract.doOCR(imgPropre);

            TaskExecutorManager.verifierNonAnnule();
            List<Word> mots = tesseract.getWords(imgPropre, ITessAPI.TessPageIteratorLevel.RIL_WORD);

            TaskExecutorManager.verifierNonAnnule();
            return new ResultatOcrDocument(texteGlobal, reconstruireTableauUniversel(mots, largeurPage, colonnesDetectees));
        }
    }

    private int[] detecterColonnesVerticalesTableau(Mat alignedInv) {
        try (MemoryManager.MemoryScope scope = MemoryManager.openScope()) {
            int yStart = (int) (alignedInv.rows() * 0.25);
            int yHeight = (int) (alignedInv.rows() * 0.40);
            Mat bandeTableau = scope.track(new Mat(alignedInv, new Rect(0, yStart, alignedInv.cols(), yHeight)));

            Mat vKernel = scope.track(getStructuringElement(MORPH_RECT, new Size(1, 55)));
            Mat vLines = scope.track(new Mat());
            morphologyEx(bandeTableau, vLines, MORPH_OPEN, vKernel);

            Mat proj = scope.track(new Mat());
            reduce(vLines, proj, 0, REDUCE_AVG, CV_32F);
            FloatIndexer idx = scope.track(proj.createIndexer());

            List<Integer> traitsX = new ArrayList<>();
            int debut = -1;
            for (int x = 0; x < proj.cols(); x++) {
                if (idx.get(0, x) >= 35.0f) {
                    if (debut == -1) debut = x;
                } else if (debut != -1) {
                    int centre = (debut + x - 1) / 2;
                    if (traitsX.isEmpty() || (centre - traitsX.getLast()) > 35) {
                        traitsX.add(centre);
                    }
                    debut = -1;
                }
            }

            int xQte = -1, xPu = -1, xTotal = -1;
            int w = alignedInv.cols();
            for (int x : traitsX) {
                double ratio = (double) x / w;
                if (ratio >= 0.52 && ratio <= 0.62) xQte = x;
                else if (ratio > 0.62 && ratio <= 0.72) xPu = x;
                else if (ratio >= 0.77 && ratio <= 0.88) xTotal = x;
            }
            return new int[]{xQte, xPu, xTotal};
        }
    }

    private List<String[]> reconstruireTableauUniversel(List<Word> mots, int largeurPage, int[] colsPhysiques) {
        List<String[]> resultat = new ArrayList<>();
        if (mots == null || mots.isEmpty()) return resultat;

        int yDebutTableau = -1;
        int yFinTableau = Integer.MAX_VALUE;
        int xColQte = colsPhysiques[0] > 0 ? colsPhysiques[0] : (int) (largeurPage * 0.575);
        int xColPu = colsPhysiques[1] > 0 ? colsPhysiques[1] : (int) (largeurPage * 0.645);
        int xColTotal = colsPhysiques[2] > 0 ? colsPhysiques[2] : (int) (largeurPage * 0.815);

        for (Word w : mots) {
            String txt = w.getText().strip().toLowerCase(Locale.ROOT);
            Rectangle box = w.getBoundingBox();
            if (txt.contains("désignation") || txt.contains("designation")) {
                yDebutTableau = box.y + box.height;
            } else if (txt.equals("qté") || txt.equals("qte")) {
                if (colsPhysiques[0] <= 0) xColQte = box.x - 30;
                if (colsPhysiques[1] <= 0) xColPu = box.x + box.width + 6;
                if (yDebutTableau == -1) yDebutTableau = box.y + box.height;
            } else if (txt.equals("prix") && box.x > largeurPage * 0.72) {
                if (colsPhysiques[2] <= 0) xColTotal = box.x - 20;
            } else if ((txt.startsWith("arrêté") || txt.startsWith("arrete") || txt.startsWith("observation"))
                    && yDebutTableau != -1 && box.y > yDebutTableau + 15) {
                yFinTableau = Math.min(yFinTableau, box.y - 5);
            }
        }

        if (yDebutTableau == -1) return resultat;

        int yMin = yDebutTableau;
        int yMax = yFinTableau;
        List<Word> motsTableau = mots.stream()
                .filter(w -> {
                    int centreY = w.getBoundingBox().y + w.getBoundingBox().height / 2;
                    return centreY > yMin && centreY < yMax
                            && !w.getText().replaceAll("[|_\\[\\]]", "").isBlank();
                })
                .sorted(Comparator.comparingInt((Word w) -> w.getBoundingBox().y)
                        .thenComparingInt(w -> w.getBoundingBox().x))
                .toList();

        if (motsTableau.isEmpty()) return resultat;

        List<List<Word>> bandes = new ArrayList<>();
        for (Word w : motsTableau) {
            int y = w.getBoundingBox().y + w.getBoundingBox().height / 2;
            if (bandes.isEmpty() || Math.abs(y - (bandes.getLast().getFirst().getBoundingBox().y
                    + bandes.getLast().getFirst().getBoundingBox().height / 2)) > 22) {
                bandes.add(new ArrayList<>(List.of(w)));
            } else {
                bandes.getLast().add(w);
            }
        }

        for (List<Word> bande : bandes) {
            bande.sort(Comparator.comparingInt(w -> w.getBoundingBox().x));
            StringBuilder des = new StringBuilder();
            List<Word> motsDroite = new ArrayList<>();

            for (Word w : bande) {
                int centreX = w.getBoundingBox().x + w.getBoundingBox().width / 2;
                String t = w.getText().replaceAll("[|_\\[\\]]", "").strip();
                if (t.isEmpty()) continue;

                if (centreX < xColQte) {
                    if (!des.isEmpty()) des.append(' ');
                    des.append(t);
                } else {
                    motsDroite.add(w);
                }
            }

            String sDes = des.toString().strip();
            String[] chiffres = extraireQteEtPuSecurise(motsDroite, xColPu, xColTotal);
            if (sDes.isEmpty() && chiffres[0].isEmpty() && chiffres[1].isEmpty()) continue;

            if (chiffres[0].isEmpty() && chiffres[1].isEmpty() && !resultat.isEmpty()) {
                String[] prev = resultat.getLast();
                prev[0] = (prev[0] + " " + sDes).strip();
            } else {
                resultat.add(new String[]{sDes, chiffres[0], chiffres[1], ""});
            }
        }
        return resultat;
    }

    private String[] extraireQteEtPuSecurise(List<Word> motsDroite, int xColPu, int xColTotal) {
        if (motsDroite.isEmpty()) return new String[]{"", ""};

        StringBuilder qte = new StringBuilder();
        StringBuilder pu = new StringBuilder();

        for (Word w : motsDroite) {
            int cx = w.getBoundingBox().x + w.getBoundingBox().width / 2;
            if (cx >= xColTotal) break;

            String t = w.getText().replaceAll("[|_\\[\\]\\uFFFD;:]", "").strip();
            if (t.isEmpty()) continue;
            if (t.matches("(?i)^[A4][rRiI1]?$")) break;

            if (t.matches("(?i)^[0-9SOoIlLB.,]+[A4][rRiI1]?$")) {
                if (!pu.isEmpty()) pu.append(' ');
                pu.append(t.replaceAll("(?i)[A4][rRiI1]?$", ""));
                break;
            }

            if (cx < xColPu && qte.isEmpty() && t.length() <= 2) {
                qte.append(t);
            } else {
                if (!pu.isEmpty()) pu.append(' ');
                pu.append(t);
            }
        }
        return new String[]{qte.toString().strip(), pu.toString().strip()};
    }

    private Mat redresserInclinaison(Mat binaryInv) {
        try (MemoryManager.MemoryScope scope = MemoryManager.openScope()) {
            Mat hKernel = scope.track(getStructuringElement(MORPH_RECT, new Size(binaryInv.cols() / 5, 1)));
            Mat hLines = scope.track(new Mat());
            morphologyEx(binaryInv, hLines, MORPH_OPEN, hKernel);

            Mat nonZero = scope.track(new Mat());
            findNonZero(hLines, nonZero);
            if (nonZero.rows() < 100) return binaryInv.clone();

            double angle = minAreaRect(nonZero).angle();
            if (angle < -45.0) angle += 90.0;
            else if (angle > 45.0) angle -= 90.0;
            if (Math.abs(angle) < 0.3 || Math.abs(angle) > 15.0) return binaryInv.clone();

            Point2f center = scope.track(new Point2f(binaryInv.cols() / 2.0f, binaryInv.rows() / 2.0f));
            Mat rotMat = scope.track(getRotationMatrix2D(center, angle, 1.0));
            Mat deskewed = new Mat();
            warpAffine(binaryInv, deskewed, rotMat, binaryInv.size(), INTER_LINEAR, BORDER_CONSTANT, Scalar.all(0));
            return deskewed;
        }
    }

    private Mat supprimerLignesTableau(Mat binaryInv) {
        try (MemoryManager.MemoryScope scope = MemoryManager.openScope()) {
            Mat hKernel = scope.track(getStructuringElement(MORPH_RECT, new Size(80, 1)));
            Mat hLines = scope.track(new Mat());
            morphologyEx(binaryInv, hLines, MORPH_OPEN, hKernel);

            Mat vKernel = scope.track(getStructuringElement(MORPH_RECT, new Size(1, 80)));
            Mat vLines = scope.track(new Mat());
            morphologyEx(binaryInv, vLines, MORPH_OPEN, vKernel);

            Mat mask = scope.track(new Mat());
            add(hLines, vLines, mask);
            dilate(mask, mask, scope.track(getStructuringElement(MORPH_RECT, new Size(3, 3))));

            Mat sansLignes = new Mat();
            subtract(binaryInv, mask, sansLignes);
            return sansLignes;
        }
    }
}
