package dev.jayver.client.fabric26.screen;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.FaviconTexture;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerStatusPinger;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.network.EventLoopGroupHolder;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;

import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Debounced async live server preview row for {@code ManageServerScreen} and
 * {@code DirectJoinServerScreen}.
 *
 * <p>Uses Minecraft's own {@link ServerStatusPinger}, {@link ServerData}, and
 * {@link FaviconTexture} off the main thread for DNS resolution and handshake,
 * uploading favicon bytes and ticking the pinger strictly on the render thread.</p>
 */
public final class ServerPreviewWidget {

    /** Implemented by screen mixins so {@code Screen.removed()} always disposes preview resources. */
    public interface Owner {
        void jayver$closePreview();
    }

    private enum PreviewState {
        IDLE,
        DEBOUNCING,
        PINGING,
        SUCCESS,
        INCOMPATIBLE,
        UNREACHABLE
    }

    private static final long DEBOUNCE_MS = 450L;
    private static final int ICON_BOX = 30;

    private static final Identifier PING_1 = Identifier.withDefaultNamespace("server_list/ping_1");
    private static final Identifier PING_2 = Identifier.withDefaultNamespace("server_list/ping_2");
    private static final Identifier PING_3 = Identifier.withDefaultNamespace("server_list/ping_3");
    private static final Identifier PING_4 = Identifier.withDefaultNamespace("server_list/ping_4");
    private static final Identifier PING_5 = Identifier.withDefaultNamespace("server_list/ping_5");
    private static final Identifier PINGING_1 = Identifier.withDefaultNamespace("server_list/pinging_1");
    private static final Identifier PINGING_2 = Identifier.withDefaultNamespace("server_list/pinging_2");
    private static final Identifier PINGING_3 = Identifier.withDefaultNamespace("server_list/pinging_3");
    private static final Identifier PINGING_4 = Identifier.withDefaultNamespace("server_list/pinging_4");
    private static final Identifier PINGING_5 = Identifier.withDefaultNamespace("server_list/pinging_5");
    private static final Identifier UNREACHABLE_SPRITE = Identifier.withDefaultNamespace("server_list/unreachable");
    private static final Identifier INCOMPATIBLE_SPRITE = Identifier.withDefaultNamespace("server_list/incompatible");

    private static final Component TEXT_PINGING = Component.literal("Pinging...").withStyle(ChatFormatting.GRAY);
    private static final Component TEXT_CANT_RESOLVE = Component.literal("Can't resolve hostname").withStyle(ChatFormatting.RED);
    private static final Component TEXT_CANT_CONNECT = Component.literal("Can't connect to server").withStyle(ChatFormatting.RED);
    private static final Component TEXT_HINT = Component.literal("Enter a server address for live preview");

    private static final ExecutorService PING_EXECUTOR = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "Jayver Server Preview");
        t.setDaemon(true);
        return t;
    });

    private final ServerStatusPinger pinger = new ServerStatusPinger();
    private final FaviconTexture favicon;
    private final AtomicInteger generation = new AtomicInteger(0);

    private String lastPolledRaw = "";
    private String activeAddress = "";
    private long triggerAtMs;
    private PreviewState previewState = PreviewState.IDLE;
    private ServerData activeData;
    private byte[] lastIconBytes;
    private Component errorText = TEXT_CANT_CONNECT;
    private boolean closed;

    public ServerPreviewWidget() {
        Minecraft mc = Minecraft.getInstance();
        String key = "jayver_preview_" + UUID.randomUUID().toString().replace("-", "");
        this.favicon = FaviconTexture.forServer(mc.getTextureManager(), key);
    }

    public void updateAddress(String rawAddress) {
        if (closed) {
            return;
        }
        String safe = rawAddress == null ? "" : rawAddress;
        if (safe.equals(lastPolledRaw)) {
            return;
        }
        lastPolledRaw = safe;
        String trimmed = safe.trim();
        if (trimmed.equals(activeAddress)) {
            return;
        }
        activeAddress = trimmed;
        generation.incrementAndGet();
        try {
            pinger.removeAll();
        } catch (Throwable ignored) {
        }
        activeData = null;
        lastIconBytes = null;
        favicon.clear();

        if (trimmed.isEmpty() || !ServerAddress.isValidAddress(trimmed)) {
            previewState = PreviewState.IDLE;
            return;
        }
        previewState = PreviewState.DEBOUNCING;
        triggerAtMs = Util.getMillis() + DEBOUNCE_MS;
    }

    private void tickInternal() {
        if (closed) {
            return;
        }
        try {
            pinger.tick();
        } catch (Throwable ignored) {
        }
        if (previewState == PreviewState.DEBOUNCING && Util.getMillis() >= triggerAtMs) {
            startPing();
        }
        ServerData data = activeData;
        if (data != null && previewState == PreviewState.PINGING) {
            ServerData.State st = data.state();
            if (st == ServerData.State.SUCCESSFUL) {
                previewState = PreviewState.SUCCESS;
            } else if (st == ServerData.State.INCOMPATIBLE) {
                previewState = PreviewState.INCOMPATIBLE;
            } else if (st == ServerData.State.UNREACHABLE) {
                previewState = PreviewState.UNREACHABLE;
                errorText = (data.motd != null && !data.motd.getString().isEmpty())
                        ? data.motd
                        : TEXT_CANT_CONNECT;
            }
        }
        if (data != null) {
            byte[] bytes = data.getIconBytes();
            if (!Arrays.equals(bytes, lastIconBytes)) {
                lastIconBytes = bytes;
                uploadFavicon(bytes);
            }
        }
    }

    private void startPing() {
        Minecraft mc = Minecraft.getInstance();
        String addr = activeAddress;
        if (mc == null || addr.isEmpty() || !ServerAddress.isValidAddress(addr)) {
            previewState = PreviewState.IDLE;
            return;
        }
        int gen = generation.incrementAndGet();
        ServerData data = new ServerData(addr, addr, ServerData.Type.OTHER);
        data.setState(ServerData.State.PINGING);
        data.motd = Component.empty();
        data.status = Component.empty();
        this.activeData = data;
        this.previewState = PreviewState.PINGING;
        this.errorText = TEXT_CANT_CONNECT;

        boolean nativeTransport = mc.options != null && mc.options.useNativeTransport();
        PING_EXECUTOR.submit(() -> {
            if (closed || generation.get() != gen) {
                return;
            }
            try {
                pinger.pingServer(
                        data,
                        () -> mc.execute(() -> {
                            if (!closed && generation.get() == gen) {
                                byte[] bytes = data.getIconBytes();
                                if (!Arrays.equals(bytes, lastIconBytes)) {
                                    lastIconBytes = bytes;
                                    uploadFavicon(bytes);
                                }
                            }
                        }),
                        () -> mc.execute(() -> {
                            if (!closed && generation.get() == gen) {
                                if (data.state() == ServerData.State.INCOMPATIBLE) {
                                    previewState = PreviewState.INCOMPATIBLE;
                                } else {
                                    previewState = PreviewState.SUCCESS;
                                }
                            }
                        }),
                        EventLoopGroupHolder.remote(nativeTransport)
                );
                if (closed || generation.get() != gen) {
                    try {
                        pinger.removeAll();
                    } catch (Throwable ignored) {
                    }
                }
            } catch (UnknownHostException ex) {
                mc.execute(() -> {
                    if (!closed && generation.get() == gen) {
                        previewState = PreviewState.UNREACHABLE;
                        errorText = TEXT_CANT_RESOLVE;
                    }
                });
            } catch (Exception ex) {
                mc.execute(() -> {
                    if (!closed && generation.get() == gen) {
                        previewState = PreviewState.UNREACHABLE;
                        errorText = TEXT_CANT_CONNECT;
                    }
                });
            }
        });
    }

    private void uploadFavicon(byte[] bytes) {
        if (closed || !RenderSystem.isOnRenderThread()) {
            return;
        }
        if (bytes == null) {
            favicon.clear();
            return;
        }
        try {
            NativeImage image = NativeImage.read(bytes);
            favicon.upload(image);
        } catch (Throwable ignored) {
            favicon.clear();
        }
    }

    public void render(GuiGraphicsExtractor graphics, Font font, int x, int y, int width, int height,
                       int mouseX, int mouseY, String typedName, String currentIp) {
        if (closed || font == null) {
            return;
        }
        updateAddress(currentIp);
        tickInternal();

        // Subtle quiet-obsidian framed preview card.
        graphics.fill(x, y, x + width, y + height, 0xCC0C0E13);
        graphics.fill(x, y, x + width, y + 1, 0x26FFFFFF);
        graphics.fill(x, y + height - 1, x + width, y + height, 0x26FFFFFF);
        graphics.fill(x, y, x + 1, y + height, 0x26FFFFFF);
        graphics.fill(x + width - 1, y, x + width, y + height, 0x26FFFFFF);

        if (previewState == PreviewState.IDLE) {
            int hintW = font.width(TEXT_HINT);
            graphics.text(font, TEXT_HINT, x + (width - hintW) / 2, y + (height - 8) / 2, 0xFF7D8593);
            return;
        }

        int iconX = x + 4;
        int iconY = y + (height - ICON_BOX) / 2;
        graphics.blit(RenderPipelines.GUI_TEXTURED, favicon.textureLocation(),
                iconX, iconY, 0.0f, 0.0f, ICON_BOX, ICON_BOX, 32, 32, 32, 32);

        int textX = iconX + ICON_BOX + 5;
        int rightPad = x + width - 4;
        int pingIconX = rightPad - 10;
        int pingIconY = y + 4;

        Identifier pingSprite = selectPingSprite();
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, pingSprite, pingIconX, pingIconY, 10, 8);

        ServerData data = activeData;
        Component countComp = null;
        int countW = 0;
        if (data != null && (previewState == PreviewState.SUCCESS || previewState == PreviewState.INCOMPATIBLE)) {
            if (previewState == PreviewState.INCOMPATIBLE && data.version != null) {
                countComp = data.version.copy().withStyle(ChatFormatting.RED);
            } else if (data.players != null) {
                countComp = ServerStatusPinger.formatPlayerCount(data.players.online(), data.players.max());
            } else if (data.status != null && !data.status.getString().isEmpty()) {
                countComp = data.status;
            }
            if (countComp != null) {
                countW = font.width(countComp);
                graphics.text(font, countComp, pingIconX - countW - 4, y + 4, 0xFFCBD2DC);
            }
        }

        String displayTitle = (typedName != null && !typedName.trim().isEmpty())
                ? typedName.trim()
                : activeAddress;
        int maxTitleW = Math.max(20, (countComp != null ? pingIconX - countW - 8 : pingIconX - 4) - textX);
        if (font.width(displayTitle) > maxTitleW) {
            displayTitle = font.plainSubstrByWidth(displayTitle, Math.max(8, maxTitleW - 6)) + "...";
        }
        graphics.text(font, displayTitle, textX, y + 4, 0xFFF4F6FA);

        int motdMaxW = Math.max(30, rightPad - textX);
        int motdY = y + 15;
        if (previewState == PreviewState.DEBOUNCING || previewState == PreviewState.PINGING) {
            graphics.text(font, TEXT_PINGING, textX, motdY, 0xFF949BA6);
        } else if (previewState == PreviewState.UNREACHABLE) {
            List<FormattedCharSequence> errLines = font.split(errorText, motdMaxW);
            int lines = Math.min(2, errLines.size());
            for (int i = 0; i < lines; i++) {
                graphics.text(font, errLines.get(i), textX, motdY + i * 9, 0xFFF87171);
            }
        } else if (data != null && data.motd != null) {
            List<FormattedCharSequence> motdLines = font.split(data.motd, motdMaxW);
            int lines = Math.min(2, motdLines.size());
            for (int i = 0; i < lines; i++) {
                graphics.text(font, motdLines.get(i), textX, motdY + i * 9, 0xFF9CA3AF);
            }
        }

        if (mouseX >= pingIconX - 1 && mouseX <= pingIconX + 11
                && mouseY >= pingIconY - 1 && mouseY <= pingIconY + 9) {
            Component tip = buildPingTooltip();
            if (tip != null) {
                graphics.setTooltipForNextFrame(tip, mouseX, mouseY);
            }
        }
    }

    private Identifier selectPingSprite() {
        if (previewState == PreviewState.DEBOUNCING || previewState == PreviewState.PINGING) {
            int frame = (int) ((Util.getMillis() / 100L) & 7L);
            if (frame > 4) {
                frame = 8 - frame;
            }
            return switch (frame) {
                case 1 -> PINGING_2;
                case 2 -> PINGING_3;
                case 3 -> PINGING_4;
                case 4 -> PINGING_5;
                default -> PINGING_1;
            };
        }
        if (previewState == PreviewState.UNREACHABLE) {
            return UNREACHABLE_SPRITE;
        }
        if (previewState == PreviewState.INCOMPATIBLE) {
            return INCOMPATIBLE_SPRITE;
        }
        long ping = activeData != null ? activeData.ping : -1L;
        if (ping < 0L) {
            return PINGING_1;
        }
        if (ping < 150L) {
            return PING_5;
        }
        if (ping < 300L) {
            return PING_4;
        }
        if (ping < 600L) {
            return PING_3;
        }
        if (ping < 1000L) {
            return PING_2;
        }
        return PING_1;
    }

    private Component buildPingTooltip() {
        if (previewState == PreviewState.DEBOUNCING || previewState == PreviewState.PINGING) {
            return TEXT_PINGING;
        }
        if (previewState == PreviewState.UNREACHABLE) {
            return errorText;
        }
        if (previewState == PreviewState.INCOMPATIBLE) {
            return Component.literal("Incompatible version");
        }
        if (activeData != null && activeData.ping >= 0L) {
            return Component.literal(activeData.ping + " ms");
        }
        return null;
    }

    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        generation.incrementAndGet();
        try {
            pinger.removeAll();
        } catch (Throwable ignored) {
        }
        try {
            if (RenderSystem.isOnRenderThread()) {
                favicon.close();
            } else {
                Minecraft mc = Minecraft.getInstance();
                if (mc != null) {
                    mc.execute(favicon::close);
                }
            }
        } catch (Throwable ignored) {
        }
    }
}
