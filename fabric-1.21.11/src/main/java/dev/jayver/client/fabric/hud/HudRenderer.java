package dev.jayver.client.fabric.hud;

import dev.jayver.client.core.hud.HudWidget;
import dev.jayver.client.core.telemetry.TelemetrySnapshot;
import dev.jayver.client.fabric.JayverClientState;
import dev.jayver.client.fabric.Theme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ServerInfo;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * Draws the six Jayver glass-pill HUD widgets at their layout positions with
 * per-widget scaling, plus the quiet fair-play notice.
 */
public final class HudRenderer {

    private static final DateTimeFormatter CLOCK_24 = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter CLOCK_12 = DateTimeFormatter.ofPattern("h:mm a");

    public void render(DrawContext context, MinecraftClient client, JayverClientState state) {
        if (client.player == null) {
            return;
        }
        int width = client.getWindow().getScaledWidth();
        int height = client.getWindow().getScaledHeight();
        state.hud().clampAll(width, height);

        TelemetrySnapshot snapshot = state.telemetry().snapshot();
        ServerInfo server = client.getCurrentServerEntry();

        for (HudWidget widget : state.hud().all()) {
            if (!widget.isVisible()) {
                continue;
            }
            String[] lines = content(widget.id(), state, client, snapshot, server);
            if (lines == null) {
                continue; // e.g. ping widget while singleplayer
            }
            drawPill(context, widget, lines);
        }

        String notice = state.activeNotice();
        if (notice != null) {
            drawNotice(context, notice, width);
        }
    }

    /** @return the text lines for a widget, or {@code null} to skip it. */
    private String[] content(String id, JayverClientState state, MinecraftClient client,
                             TelemetrySnapshot snapshot, ServerInfo server) {
        return switch (id) {
            case "fps" -> {
                String main = "FPS " + Math.round(snapshot.fps());
                if (state.config().client.showFpsLow) {
                    yield new String[]{main, "1% " + Math.round(snapshot.fps1PctLow())};
                }
                yield new String[]{main};
            }
            case "frame_time" -> new String[]{String.format(java.util.Locale.ROOT, "%.1f ms", snapshot.frameTimeMs())};
            case "ping" -> server == null ? null : new String[]{server.ping + " ms"};
            case "coords" -> {
                var player = client.player;
                String card = cardinal(player.getYaw());
                yield new String[]{
                        "X " + (int) Math.floor(player.getX())
                                + "  Y " + (int) Math.floor(player.getY())
                                + "  Z " + (int) Math.floor(player.getZ()),
                        card
                };
            }
            case "cps" -> new String[]{
                    state.clicks().leftCps() + " | " + state.clicks().rightCps()
            };
            case "clock" -> new String[]{
                    state.config().client.clock24h
                            ? LocalTime.now().format(CLOCK_24)
                            : LocalTime.now().format(CLOCK_12)
            };
            default -> null;
        };
    }

    private void drawPill(DrawContext context, HudWidget widget, String[] lines) {
        net.minecraft.client.font.TextRenderer fonts = Theme.textRenderer();
        int textWidth = 0;
        for (String line : lines) {
            textWidth = Math.max(textWidth, fonts.getWidth(line));
        }
        int pillWidth = textWidth + 14;
        int pillHeight = lines.length * 10 + 8;

        float scale = (float) widget.scale();
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(widget.pixelX(windowWidth()), widget.pixelY(windowHeight()));
        matrices.scale(scale, scale);

        Theme.pill(context, 0, 0, pillWidth, pillHeight, false);
        int y = 4;
        for (int i = 0; i < lines.length; i++) {
            if (lines.length > 1 && i == 1) {
                Theme.text(context, lines[i], 7, y, Theme.TEXT_MUTED);
            } else {
                Theme.text(context, lines[i], 7, y, Theme.TEXT_PRIMARY);
            }
            y += 10;
        }
        // Live accent dot on the FPS pill.
        if (widget.id().equals("fps")) {
            context.fill(pillWidth - 8, 5, pillWidth - 4, 9, Theme.ACCENT_LIVE);
        }

        matrices.popMatrix();
    }

    private void drawNotice(DrawContext context, String notice, int width) {
        net.minecraft.client.font.TextRenderer fonts = Theme.textRenderer();
        int pillWidth = fonts.getWidth(notice) + 16;
        int x = (width - pillWidth) / 2;
        Theme.pill(context, x, 6, pillWidth, 16, false);
        Theme.text(context, notice, x + 8, 10, Theme.TEXT_MUTED);
    }

    private static int windowWidth() {
        return MinecraftClient.getInstance().getWindow().getScaledWidth();
    }

    private static int windowHeight() {
        return MinecraftClient.getInstance().getWindow().getScaledHeight();
    }

    /** MC yaw: 0 = south, 90 = west, 180 = north, 270 = east. */
    private static String cardinal(float yaw) {
        double angle = ((yaw % 360.0) + 360.0) % 360.0;
        if (angle < 45.0 || angle >= 315.0) {
            return "S";
        }
        if (angle < 135.0) {
            return "W";
        }
        if (angle < 225.0) {
            return "N";
        }
        return "E";
    }
}
