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
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Clean F2 screenshot toast, timestamped filenames, and optional async clipboard copy.
 */
public final class ScreenshotPlusModule extends ClientModule {

    private static final DateTimeFormatter FILE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");
    private static final ExecutorService COPY_EXEC = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "jayver-screenshot-copy");
        t.setDaemon(true);
        return t;
    });

    public ScreenshotPlusModule() {
        super("screenshot_plus", "Screenshot Plus",
                "Shows a clean toast on F2 screenshot, uses tidy timestamp filenames and optionally copies to clipboard.",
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
        return "jayver_" + LocalDateTime.now().format(FILE_FMT) + ".png";
    }

    public void copyFileAsync(File file) {
        if (file == null || !copyToClipboard() || GraphicsEnvironment.isHeadless()) {
            return;
        }
        COPY_EXEC.execute(() -> {
            try {
                // Wait briefly for MC's async PNG writer to flush.
                for (int i = 0; i < 10 && (!file.exists() || file.length() == 0L); i++) {
                    Thread.sleep(50L);
                }
                if (!file.exists()) {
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
