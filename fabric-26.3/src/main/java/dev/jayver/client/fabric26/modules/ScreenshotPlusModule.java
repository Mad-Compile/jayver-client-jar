package dev.jayver.client.fabric26.modules;

import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleCategory;

import javax.imageio.ImageIO;
import java.awt.GraphicsEnvironment;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.RandomAccessFile;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Clean F2 screenshot toast, collision-safe timestamped filenames, and safe
 * async clipboard copy (waits for complete PNG flush / IEND marker).
 */
public final class ScreenshotPlusModule extends ClientModule {

    private static final DateTimeFormatter FILE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss_SSS");
    private static final AtomicInteger SEQ = new AtomicInteger(0);
    private static final byte[] PNG_IEND = {0x49, 0x45, 0x4E, 0x44, (byte) 0xAE, 0x42, 0x60, (byte) 0x82};
    private static final ExecutorService COPY_EXEC = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "jayver-screenshot-copy");
        t.setDaemon(true);
        return t;
    });

    public ScreenshotPlusModule() {
        super("screenshot_plus", "Screenshot Plus",
                "Shows a clean toast on F2 screenshot, uses collision-safe timestamp filenames and copies to clipboard.",
                ModuleCategory.QOL);
        settings().defineBoolean("copyToClipboard", true);
        settings().defineBoolean("cleanToast", true);
        settings().defineBoolean("cleanFilename", true);
    }

    public boolean copyToClipboard() {
        return isEnabled() && settings().getBoolean("copyToClipboard");
    }

    public boolean cleanToast() {
        return isEnabled() && settings().getBoolean("cleanToast");
    }

    public boolean cleanFilename() {
        return isEnabled() && settings().getBoolean("cleanFilename");
    }

    public String formatFilename() {
        int n = SEQ.getAndIncrement() % 1000;
        String base = "jayver_" + LocalDateTime.now().format(FILE_FMT);
        return n == 0 ? base + ".png" : base + "_" + n + ".png";
    }

    public void copyFileAsync(File file) {
        if (file == null || !copyToClipboard() || GraphicsEnvironment.isHeadless()) {
            return;
        }
        COPY_EXEC.execute(() -> {
            try {
                if (!waitForCompletePng(file)) {
                    return;
                }
                BufferedImage img = ImageIO.read(file);
                if (img == null) {
                    return;
                }
                Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new ImageSelection(img), null);
            } catch (Throwable ignored) {
            }
        });
    }

    private static boolean waitForCompletePng(File file) throws InterruptedException {
        long prevLen = -1L;
        int stableChecks = 0;
        for (int i = 0; i < 30; i++) {
            if (file.exists()) {
                long len = file.length();
                if (len > 16L) {
                    if (endsWithIend(file, len)) {
                        return true;
                    }
                    if (len == prevLen) {
                        stableChecks++;
                        if (stableChecks >= 2) {
                            return true;
                        }
                    } else {
                        stableChecks = 0;
                    }
                    prevLen = len;
                }
            }
            Thread.sleep(60L);
        }
        return file.exists() && file.length() > 16L;
    }

    private static boolean endsWithIend(File file, long len) {
        try (RandomAccessFile raf = new RandomAccessFile(file, "r")) {
            raf.seek(len - PNG_IEND.length);
            byte[] tail = new byte[PNG_IEND.length];
            raf.readFully(tail);
            for (int i = 0; i < PNG_IEND.length; i++) {
                if (tail[i] != PNG_IEND[i]) {
                    return false;
                }
            }
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private record ImageSelection(BufferedImage image) implements Transferable {
        @Override
        public DataFlavor[] getTransferDataFlavors() {
            return new DataFlavor[]{DataFlavor.imageFlavor};
        }

        @Override
        public boolean isDataFlavorSupported(DataFlavor flavor) {
            return DataFlavor.imageFlavor.equals(flavor);
        }

        @Override
        public Object getTransferData(DataFlavor flavor) throws UnsupportedFlavorException {
            if (!isDataFlavorSupported(flavor)) {
                throw new UnsupportedFlavorException(flavor);
            }
            return image;
        }
    }
}
