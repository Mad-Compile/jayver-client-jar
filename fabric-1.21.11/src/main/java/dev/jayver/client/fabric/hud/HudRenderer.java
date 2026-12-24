package dev.jayver.client.fabric.hud;

import dev.jayver.client.core.config.JayverConfig;
import dev.jayver.client.core.hud.HudWidget;
import dev.jayver.client.core.telemetry.TelemetrySnapshot;
import dev.jayver.client.fabric.JayverClientState;
import dev.jayver.client.fabric.Theme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Draws the Jayver HUD widgets at their layout positions with per-widget
 * scaling.
 *
 * <p>In {@link JayverConfig.HudStyle#NATIVE} mode (default), widgets render
 * purely in {@code minecraft:default} white text ({@code #FFFFFF}) with a
 * vanilla drop shadow and no background box — native to Minecraft and immune
 * to custom-shader TTF quirks. In {@link JayverConfig.HudStyle#PILL} mode
 * (opt-in), widgets render inside architectural smoked-glass
 * {@code hud_pill_6} 9-slices with Inter {@code jayver:ui} text.</p>
 */
public final class HudRenderer {

    private static final DateTimeFormatter CLOCK_24 = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter CLOCK_12 = DateTimeFormatter.ofPattern("h:mm a");
    private static final String[] CARDINALS = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};

    // Keystroke pad geometry (local widget units, 72 x 74 base).
    private static final int KEY_W = 20;
    private static final int KEY_H = 18;
    private static final int KEY_GAP = 2;
    private static final int KEY_PAD = 4;

    // Zero-allocation caches for the two default hot-path widgets.
    private int cachedFps = Integer.MIN_VALUE;
    private int cachedFpsLow = Integer.MIN_VALUE;
    private boolean cachedShowFpsLow;
    private String cachedFpsText = "0 FPS";

    private int cachedX = Integer.MIN_VALUE;
    private int cachedY = Integer.MIN_VALUE;
    private int cachedZ = Integer.MIN_VALUE;
    private boolean cachedShowBiome;
    private String cachedBiome;
    private String cachedCoordsText = "XYZ: 0, 0, 0";

    private int cachedDirIndex = -1;
    private String cachedDirText = "Facing: N";

    public void render(DrawContext context, MinecraftClient client, JayverClientState state) {
        if (client.player == null) {
            return;
        }
        int width = client.getWindow().getScaledWidth();
        int height = client.getWindow().getScaledHeight();
        state.hud().clampAll(width, height);

        boolean nativeStyle = state.config().client.hudStyle != JayverConfig.HudStyle.PILL;
        TelemetrySnapshot snapshot = state.telemetry().snapshot();
        ServerInfo server = client.getCurrentServerEntry();

        for (HudWidget widget : state.hud().all()) {
            if (!widget.isVisible()) {
                continue;
            }
            switch (widget.id()) {
                case "keystrokes" -> drawKeystrokes(context, widget, client);
                case "armor" -> drawArmor(context, widget, client);
                case "fps" -> drawSingleLine(context, widget, formatFps(snapshot, state.config().client.showFpsLow), nativeStyle);
                case "coords" -> drawSingleLine(context, widget, formatCoords(client, state.config().client.showCoordsBiome), nativeStyle);
                case "direction" -> drawSingleLine(context, widget, formatDirection(client), nativeStyle);
                default -> {
                    String[] lines = content(widget.id(), state, client, snapshot, server);
                    if (lines != null) {
                        if (nativeStyle) {
                            drawNativeLines(context, widget, lines);
                        } else {
                            drawPill(context, widget, lines);
                        }
                    }
                }
            }
        }

        drawStatusBadges(context, client, width, nativeStyle);

        String notice = state.activeNotice();
        if (notice != null) {
            drawNotice(context, notice, width, nativeStyle);
        }
    }

    private String formatFps(TelemetrySnapshot snapshot, boolean showLow) {
        int fps = (int) Math.round(snapshot.fps());
        int low = showLow ? (int) Math.round(snapshot.fps1PctLow()) : 0;
        if (fps != cachedFps || showLow != cachedShowFpsLow || (showLow && low != cachedFpsLow)) {
            cachedFps = fps;
            cachedShowFpsLow = showLow;
            cachedFpsLow = low;
            cachedFpsText = showLow
                    ? fps + " FPS  \u00b7  1% " + low
                    : fps + " FPS";
        }
        return cachedFpsText;
    }

    private String formatCoords(MinecraftClient client, boolean showBiome) {
        var player = client.player;
        int bx = (int) Math.floor(player.getX());
        int by = (int) Math.floor(player.getY());
        int bz = (int) Math.floor(player.getZ());
        String biome = showBiome ? biomeName(client) : null;
        if (bx != cachedX || by != cachedY || bz != cachedZ
                || showBiome != cachedShowBiome
                || (showBiome && !Objects.equals(biome, cachedBiome))) {
            cachedX = bx;
            cachedY = by;
            cachedZ = bz;
            cachedShowBiome = showBiome;
            cachedBiome = biome;
            String xyz = "XYZ: " + bx + ", " + by + ", " + bz;
            cachedCoordsText = biome == null ? xyz : xyz + "  \u00b7  " + biome;
        }
        return cachedCoordsText;
    }

    private String formatDirection(MinecraftClient client) {
        float yaw = client.player.getYaw();
        int idx = Math.floorMod(Math.round(yaw / 45.0F), 8);
        if (idx != cachedDirIndex) {
            cachedDirIndex = idx;
            cachedDirText = "Facing: " + CARDINALS[idx];
        }
        return cachedDirText;
    }

    /** @return the text lines for a non-cached widget, or {@code null} to skip it. */
    private String[] content(String id, JayverClientState state, MinecraftClient client,
                             TelemetrySnapshot snapshot, ServerInfo server) {
        return switch (id) {
            case "frame_time" -> new String[]{String.format(Locale.ROOT, "%.1f ms", snapshot.frameTimeMs())};
            case "ping" -> new String[]{server == null ? "Local" : server.ping + " ms"};
            case "cps" -> new String[]{
                    state.clicks().leftCps() + " | " + state.clicks().rightCps()
            };
            case "clock" -> new String[]{
                    state.config().client.clock24h
                            ? LocalTime.now().format(CLOCK_24)
                            : LocalTime.now().format(CLOCK_12)
            };
            case "effects" -> effectLines(client);
            default -> null;
        };
    }

    private void drawSingleLine(DrawContext context, HudWidget widget, String text, boolean nativeStyle) {
        float scale = (float) widget.scale();
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(widget.pixelX(windowWidth()), widget.pixelY(windowHeight()));
        matrices.scale(scale, scale);

        if (nativeStyle) {
            context.drawText(Theme.textRenderer(), text, 0, 0, 0xFFFFFFFF, true);
        } else {
            int pillWidth = Theme.uiWidth(text) + 12;
            Theme.hudPill(context, 0, 0, pillWidth, 14);
            Theme.ui(context, text, 6, 3, Theme.TEXT_PRIMARY);
        }
        matrices.popMatrix();
    }

    private void drawNativeLines(DrawContext context, HudWidget widget, String[] lines) {
        float scale = (float) widget.scale();
        var matrices = context.getMatrices();
        TextRenderer fonts = Theme.textRenderer();
        matrices.pushMatrix();
        matrices.translate(widget.pixelX(windowWidth()), widget.pixelY(windowHeight()));
        matrices.scale(scale, scale);

        int y = 0;
        for (String line : lines) {
            context.drawText(fonts, line, 0, y, 0xFFFFFFFF, true);
            y += 11;
        }
        matrices.popMatrix();
    }

    // ------------------------------------------------------------------
    // Special widgets
    // ------------------------------------------------------------------

    /** Keystroke pad: W / A S D, LMB RMB and the space bar with an ivory
     * pressed state driven by the live key bindings. */
    private void drawKeystrokes(DrawContext context, HudWidget widget, MinecraftClient client) {
        boolean w = client.options.forwardKey.isPressed();
        boolean a = client.options.leftKey.isPressed();
        boolean s = client.options.backKey.isPressed();
        boolean d = client.options.rightKey.isPressed();
        boolean lmb = client.options.attackKey.isPressed();
        boolean rmb = client.options.useKey.isPressed();
        boolean space = client.options.jumpKey.isPressed();

        float scale = (float) widget.scale();
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(widget.pixelX(windowWidth()), widget.pixelY(windowHeight()));
        matrices.scale(scale, scale);

        int col2 = KEY_PAD + KEY_W + KEY_GAP;
        int col3 = KEY_PAD + 2 * (KEY_W + KEY_GAP);
        key(context, col2, KEY_PAD, "W", w);
        key(context, KEY_PAD, KEY_PAD + KEY_H + KEY_GAP, "A", a);
        key(context, col2, KEY_PAD + KEY_H + KEY_GAP, "S", s);
        key(context, col3, KEY_PAD + KEY_H + KEY_GAP, "D", d);

        int row3 = KEY_PAD + 2 * (KEY_H + KEY_GAP);
        wideKey(context, KEY_PAD, row3, 30, 14, "LMB", lmb);
        wideKey(context, KEY_PAD + 32, row3, 30, 14, "RMB", rmb);

        int row4 = row3 + 14 + KEY_GAP;
        wideKey(context, KEY_PAD, row4, 64, 10, "", space);

        matrices.popMatrix();
    }

    private void key(DrawContext context, int x, int y, String label, boolean down) {
        wideKey(context, x, y, KEY_W, KEY_H, label, down);
    }

    private void wideKey(DrawContext context, int x, int y, int w, int h, String label, boolean down) {
        Theme.hudPill(context, x, y, w, h);
        if (down) {
            // Ivory pressed state over the glass.
            context.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xE8F5F5F5);
        }
        if (!label.isEmpty()) {
            int fg = down ? 0xFF0A0A0C : Theme.TEXT_MUTED;
            Theme.ui(context, label, x + (w - Theme.uiWidth(label)) / 2, y + (h - 8) / 2, fg);
        }
    }

    /** Mainhand + armor row: compact icons over a subtle durability bar. */
    private void drawArmor(DrawContext context, HudWidget widget, MinecraftClient client) {
        var player = client.player;
        ItemStack[] slots = {
                player.getEquippedStack(EquipmentSlot.MAINHAND),
                player.getEquippedStack(EquipmentSlot.HEAD),
                player.getEquippedStack(EquipmentSlot.CHEST),
                player.getEquippedStack(EquipmentSlot.LEGS),
                player.getEquippedStack(EquipmentSlot.FEET)
        };
        int present = 0;
        for (ItemStack stack : slots) {
            if (stack != null && !stack.isEmpty()) {
                present++;
            }
        }
        if (present == 0) {
            return;
        }

        int pillW = present * 18 + 6;
        int pillH = 24;
        float scale = (float) widget.scale();
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(widget.pixelX(windowWidth()), widget.pixelY(windowHeight()));
        matrices.scale(scale, scale);
        Theme.hudPill(context, 0, 0, pillW, pillH);

        TextRenderer fonts = Theme.textRenderer();
        int slot = 0;
        for (ItemStack stack : slots) {
            if (stack == null || stack.isEmpty()) {
                continue;
            }
            int x = 4 + slot * 18;
            context.drawItem(stack, x, 4);
            if (stack.getCount() > 1) {
                String count = Integer.toString(stack.getCount());
                context.drawText(fonts, count, x + 16 - fonts.getWidth(count), 12, Theme.TEXT_PRIMARY, false);
            }
            if (stack.isDamaged() && stack.getMaxDamage() > 0) {
                int remain = stack.getMaxDamage() - stack.getDamage();
                int fillW = Math.max(0, Math.min(16, (int) Math.round(16.0 * remain / stack.getMaxDamage())));
                context.fill(x, 21, x + 16, 23, 0x990A0A0C);
                if (fillW > 0) {
                    context.fill(x, 21, x + fillW, 23, Theme.TEXT_PRIMARY);
                }
            }
            slot++;
        }
        matrices.popMatrix();
    }

    /** @return one {@code Name [II]  mm:ss} line per active effect, or null. */
    private String[] effectLines(MinecraftClient client) {
        var effects = new ArrayList<>(client.player.getStatusEffects());
        if (effects.isEmpty()) {
            return null;
        }
        effects.sort(Comparator.comparingInt(e -> e.getDuration()));
        List<String> lines = new ArrayList<>();
        for (var effect : effects) {
            if (lines.size() >= 6) {
                break;
            }
            String name = effect.getEffectType().value().getName().getString();
            int amp = effect.getAmplifier();
            String timer = effect.getDuration() < 0 ? "\u221e" : formatTime(effect.getDuration());
            lines.add(name + (amp > 0 ? " " + roman(amp + 1) : "") + "  " + timer);
        }
        return lines.toArray(new String[0]);
    }

    private static String formatTime(int ticks) {
        int totalSeconds = Math.max(0, ticks / 20);
        return String.format(Locale.ROOT, "%d:%02d", totalSeconds / 60, totalSeconds % 60);
    }

    private static String roman(int value) {
        return switch (Math.max(1, Math.min(5, value))) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            default -> "V";
        };
    }

    // ------------------------------------------------------------------
    // Shared pill rendering
    // ------------------------------------------------------------------

    /**
     * Compact single-style pill: {@code lines * 9 + 5} tall (a single line
     * is 14px), text at x=6 with a 9px line step, width = widest line + 12.
     */
    private void drawPill(DrawContext context, HudWidget widget, String[] lines) {
        int textWidth = 0;
        for (String line : lines) {
            textWidth = Math.max(textWidth, Theme.uiWidth(line));
        }
        int pillWidth = textWidth + 12;
        int pillHeight = lines.length * 9 + 5;

        float scale = (float) widget.scale();
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(widget.pixelX(windowWidth()), widget.pixelY(windowHeight()));
        matrices.scale(scale, scale);

        Theme.hudPill(context, 0, 0, pillWidth, pillHeight);
        int y = 3;
        for (int i = 0; i < lines.length; i++) {
            // First line carries the headline; follow-ups read as quiet detail.
            Theme.ui(context, lines[i], 6, y, i == 0 ? Theme.TEXT_PRIMARY : Theme.TEXT_MUTED);
            y += 9;
        }

        matrices.popMatrix();
    }

    /** Quiet top-centre badges for the movement toggles. */
    private void drawStatusBadges(DrawContext context, MinecraftClient client, int width, boolean nativeStyle) {
        List<String> badges = new ArrayList<>();
        if (client.player.isSprinting()) {
            badges.add("SPRINT");
        }
        if (client.player.isSneaking()) {
            badges.add("SNEAK");
        }
        if (badges.isEmpty()) {
            return;
        }
        TextRenderer fonts = Theme.textRenderer();
        int y = 26;
        for (String badge : badges) {
            if (nativeStyle) {
                int x = (width - fonts.getWidth(badge)) / 2;
                context.drawText(fonts, badge, x, y, 0xFFFFFFFF, true);
                y += 12;
            } else {
                int pillWidth = Theme.uiWidth(badge) + 14;
                int x = (width - pillWidth) / 2;
                Theme.hudPill(context, x, y, pillWidth, 14);
                Theme.ui(context, badge, x + 7, y + 3, Theme.TEXT_MUTED);
                y += 18;
            }
        }
    }

    private void drawNotice(DrawContext context, String notice, int width, boolean nativeStyle) {
        if (nativeStyle) {
            TextRenderer fonts = Theme.textRenderer();
            int x = (width - fonts.getWidth(notice)) / 2;
            context.drawText(fonts, notice, x, 8, 0xFFFFFFFF, true);
        } else {
            int pillWidth = Theme.uiWidth(notice) + 16;
            int x = (width - pillWidth) / 2;
            Theme.hudPill(context, x, 6, pillWidth, 16);
            Theme.ui(context, notice, x + 8, 10, Theme.TEXT_MUTED);
        }
    }

    private static int windowWidth() {
        return MinecraftClient.getInstance().getWindow().getScaledWidth();
    }

    private static int windowHeight() {
        return MinecraftClient.getInstance().getWindow().getScaledHeight();
    }

    /** Current biome name without the {@code minecraft:} namespace, or null. */
    private static String biomeName(MinecraftClient client) {
        if (client.world == null) {
            return null;
        }
        return client.world.getBiome(client.player.getBlockPos())
                .getKey()
                .map(key -> key.getValue().toString())
                .map(HudRenderer::titleCaseBiomePath)
                .orElse(null);
    }

    /** {@code cherry_grove} → {@code Cherry Grove} (snake_case → Title Case). */
    private static String titleCaseBiomePath(String id) {
        int colon = id.indexOf(':');
        String path = colon >= 0 ? id.substring(colon + 1) : id;
        StringBuilder pretty = new StringBuilder(path.length() + 4);
        for (String word : path.split("_")) {
            if (word.isEmpty()) {
                continue;
            }
            if (pretty.length() > 0) {
                pretty.append(' ');
            }
            pretty.append(Character.toUpperCase(word.charAt(0))).append(word, 1, word.length());
        }
        return pretty.length() > 0 ? pretty.toString() : path;
    }
}
