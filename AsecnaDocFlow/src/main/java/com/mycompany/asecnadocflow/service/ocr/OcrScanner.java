package com.mycompany.asecnadocflow.service.ocr;

import com.jacob.activeX.ActiveXComponent;
import com.jacob.com.ComThread;
import com.jacob.com.Dispatch;
import com.jacob.com.LibraryLoader;
import com.jacob.com.Variant;
import com.mycompany.asecnadocflow.util.Task.MemoryManager;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;


public class OcrScanner {

    private static final String JACOB_DLL_X64 = "jacob-1.21-x64.dll";
    private static final String WIA_FORMAT_BMP = "{B96B3CAB-0728-11D3-9D7B-0000F81EF32E}";

    public OcrScanner() {
        preparerDllJacob();
    }

    private static synchronized void preparerDllJacob() {
        try {
            Path nativeDir = Path.of(System.getProperty("user.home"), ".asecnadocflow", "native");
            Files.createDirectories(nativeDir);
            Path dllTarget = nativeDir.resolve(JACOB_DLL_X64);

            if (Files.notExists(dllTarget)) {
                try (InputStream is = OcrScanner.class.getResourceAsStream("/native/" + JACOB_DLL_X64)) {
                    if (is != null) {
                        Files.copy(is, dllTarget, StandardCopyOption.REPLACE_EXISTING);
                    }
                }
            }
            if (Files.exists(dllTarget)) {
                System.setProperty(LibraryLoader.JACOB_DLL_PATH, dllTarget.toAbsolutePath().toString());
            }
        } catch (Exception e) {
            System.err.println("Erreur préparation DLL JACOB : " + e.getMessage());
        }
    }

    public ResultatScan numeriserAvecDialogueWindows() {
        Path tempBmp = null;
        Path sortiePng = null;
        boolean imageRecue = false;

        try {
            tempBmp = Files.createTempFile("asecna_raw_", ".bmp");
            sortiePng = Files.createTempFile("asecna_scan_", ".png");

            ComThread.InitSTA();
            try {
                ActiveXComponent dm = new ActiveXComponent("WIA.DeviceManager");
                Dispatch infos = dm.getProperty("DeviceInfos").toDispatch();
                int count = Dispatch.get(infos, "Count").getInt();
                int nbScanners = 0;
                for (int i = 1; i <= count; i++) {
                    Dispatch info = Dispatch.call(infos, "Item", new Variant(i)).toDispatch();
                    if (Dispatch.get(info, "Type").getInt() == 1) {
                        nbScanners++;
                    }
                }
                if (nbScanners == 0) {
                    Files.deleteIfExists(tempBmp);
                    Files.deleteIfExists(sortiePng);
                    return new ResultatScan.AucunScanner(
                            "Aucune imprimante avec scanner WIA n'a été détectée. Vérifiez le branchement USB/réseau et le pilote Windows."
                    );
                }

                ActiveXComponent dialog = new ActiveXComponent("WIA.CommonDialog");
                Variant result = Dispatch.callN(dialog, "ShowAcquireImage", new Object[]{
                    new Variant(1), new Variant(2), new Variant(131072),
                    new Variant(WIA_FORMAT_BMP), new Variant(true), new Variant(true), new Variant(false)
                });

                if (result != null && !result.isNull()) {
                    Dispatch imageFile = result.toDispatch();
                    if (imageFile != null && imageFile.m_pDispatch != 0) {
                        Files.deleteIfExists(tempBmp);
                        Dispatch.call(imageFile, "SaveFile", new Variant(tempBmp.toAbsolutePath().toString()));
                        imageRecue = Files.exists(tempBmp) && Files.size(tempBmp) > 0;
                    }
                }
            } finally {
                ComThread.Release();
            }

            if (!imageRecue) {
                Files.deleteIfExists(tempBmp);
                Files.deleteIfExists(sortiePng);
                return new ResultatScan.Annule();
            }

            try (MemoryManager.MemoryScope scope = MemoryManager.openScope()) {
                BufferedImage img = scope.track(ImageIO.read(tempBmp.toFile()));
                Files.deleteIfExists(tempBmp);
                if (img == null) {
                    Files.deleteIfExists(sortiePng);
                    return new ResultatScan.ErreurTechnique("Image numérisée illisible.");
                }
                ImageIO.write(img, "png", sortiePng.toFile());
                return new ResultatScan.Succes(sortiePng.toFile());
            }
        } catch (Throwable e) {
            nettoyerSilencieusement(tempBmp);
            nettoyerSilencieusement(sortiePng);
            return new ResultatScan.ErreurTechnique(e.getMessage());
        }
    }

    private static void nettoyerSilencieusement(Path chemin) {
        if (chemin == null) {
            return;
        }
        try {
            Files.deleteIfExists(chemin);
        } catch (Exception ignored) {
        }
    }
}
