package dev.jayver.client.fabric.hud;

import dev.jayver.client.core.hud.HudWidget;
import dev.jayver.client.core.telemetry.TelemetrySnapshot;
import dev.jayver.client.fabric.JayverClientState;
import dev.jayver.client.fabric.Theme;
import net.minecraft.client.MinecraftClient;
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

/**
 * Draws the Jayver glass-pill HUD widgets at their layout positions with
 * per-widget scaling — text pills (FPS, frame time, ping, coordinates, CPS,
 * clock, status effects), the keystroke pad and the armor/tool row — plus the
 * quiet fair-play notice and the sprint/sneak status badges.
 */
public final class HudRenderer {

    private static final DateTimeFormatter CLOCK_24 = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter CLOCK_12 = DateTimeFormatter.ofPattern("h:mm a");

    // Keystroke pad geometry (local widget units, 72 x 74 base).
    private static final int KEY_W = 20;
    private static final int KEY_H = 18;
    private static final int KEY_GAP = 2;
    private static final int KEY_PAD = 4;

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
            switch (widget.id()) {
                case "keystrokes" -> drawKeystrokes(context, widget, client);
                case "armor" -> drawArmor(context, widget, client);
                default -> {
                    String[] lines = content(widget.id(), state, client, snapshot, server);
                    if (lines != null) {
                        drawPill(context, widget, lines);
                    }
                }
            }
        }

        drawStatusBadges(context, client, width);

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
            case "frame_time" -> new String[]{String.format(Locale.ROOT, "%.1f ms", snapshot.frameTimeMs())};
            case "ping" -> new String[]{server == null ? "Local" : server.ping + " ms"};
            case "coords" -> {
                var player = client.player;
                String facing = cardinal(player.getYaw());
                String biome = biomeName(client);
                yield new String[]{
                        "X " + (int) Math.floor(player.getX())
                                + "  Y " + (int) Math.floor(player.getY())
                                + "  Z " + (int) Math.floor(player.getZ()),
                        biome == null ? facing : facing + "  \u00b7  " + biome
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
            case "effects" -> effectLines(client);
            default -> null;
        };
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
        int bg = down ? 0xE8F5F5F5 : 0x99121418;
        int fg = down ? 0xFF0A0A0C : Theme.TEXT_MUTED;
        context.fill(x, y, x + w, y + h, bg);
        context.fill(x, y, x + w, y + 1, Theme.GLASS_BORDER);
        context.fill(x, y + h - 1, x + w, y + h, Theme.GLASS_BORDER);
        context.fill(x, y, x + 1, y + h, Theme.GLASS_BORDER);
        context.fill(x + w - 1, y, x + w, y + h, Theme.GLASS_BORDER);
        if (!label.isEmpty()) {
            net.minecraft.client.font.TextRenderer fonts = Theme.textRenderer();
            context.drawText(fonts, label, x + (w - fonts.getWidth(label)) / 2, y + (h - 8) / 2, fg, false);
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
        Theme.pill(context, 0, 0, pillW, pillH, false);

        net.minecraft.client.font.TextRenderer fonts = Theme.textRenderer();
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

    private void drawPill(DrawContext context, HudWidget widget, String[] lines) {
        net.minecraft.client.font.TextRenderer fonts = Theme.textRenderer();
        int textWidth = 0;
        for (String line : lines) {
            textWidth = Math.max(textWidth, fonts.getWidth(line));
        }
        // The FPS pill carries the live accent dot at its right edge — pad
        // it wide enough (≥4px gap) that the dot never touches the number.
        int pillWidth = textWidth + (widget.id().equals("fps") ? 20 : 14);
        int pillHeight = lines.length * 10 + 8;

        float scale = (float) widget.scale();
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(widget.pixelX(windowWidth()), widget.pixelY(windowHeight()));
        matrices.scale(scale, scale);

        Theme.pill(context, 0, 0, pillWidth, pillHeight, false);
        int y = 4;
        for (int i = 0; i < lines.length; i++) {
            // First line carries the headline; follow-ups read as quiet detail.
            Theme.text(context, lines[i], 7, y, i == 0 ? Theme.TEXT_PRIMARY : Theme.TEXT_MUTED);
            y += 10;
        }
        // Live accent dot on the FPS pill.
        if (widget.id().equals("fps")) {
            context.fill(pillWidth - 8, 5, pillWidth - 4, 9, Theme.ACCENT_LIVE);
        }

        matrices.popMatrix();
    }

    /** Quiet top-centre badges for the movement toggles. */
    private void drawStatusBadges(DrawContext context, MinecraftClient client, int width) {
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
        net.minecraft.client.font.TextRenderer fonts = Theme.textRenderer();
        int y = 26;
        for (String badge : badges) {
            int pillWidth = fonts.getWidth(badge) + 14;
            int x = (width - pillWidth) / 2;
            Theme.pill(context, x, y, pillWidth, 14, false);
            context.drawText(fonts, badge, x + 7, y + 3, Theme.TEXT_MUTED, false);
            y += 18;
        }
    }

    private void drawNotice(DrawContext context, String notice, int width) {
        net.minecraft.client.font.TextRenderer fonts = Theme.textRenderer();
        int pillWidth = fonts.getWidth(notice) + 16;
        int x = (width - pillWidth) / 2;
        Theme.pill(context, x, 6, pillWidth, 16, false);
        context.drawText(fonts, notice, x + 8, 10, Theme.TEXT_MUTED, false);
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
