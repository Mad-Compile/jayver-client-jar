package dev.jayver.client.fabric.hud;

import dev.jayver.client.core.config.JayverConfig;
import dev.jayver.client.core.hud.HudWidget;
import dev.jayver.client.core.telemetry.TelemetrySnapshot;
import dev.jayver.client.fabric.JayverClientState;
import dev.jayver.client.fabric.Theme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Zero-allocation competitive PvP HUD renderer (Yarn 1.21.11).
 */
public final class HudRenderer {

    private static final DateTimeFormatter CLOCK_24 = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter CLOCK_12 = DateTimeFormatter.ofPattern("h:mm a");
    private static final String[] CARDINALS = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};

    private static final int KEY_W = 20;
    private static final int KEY_H = 18;
    private static final int KEY_GAP = 2;
    private static final int KEY_PAD = 4;

    private static final Item[] COOLDOWN_ITEMS = {
            Items.ENDER_PEARL, Items.SHIELD, Items.CHORUS_FRUIT, Items.WIND_CHARGE
    };
    private static final String[] COOLDOWN_LABELS = {"Pearl", "Shield", "Chorus", "Wind"};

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

    private int cachedPing = Integer.MIN_VALUE;
    private boolean cachedLocalPing;
    private String cachedPingText = "Local";

    private int cachedLmb = -1;
    private int cachedRmb = -1;
    private String cachedCpsText = "0 | 0";

    private int cachedCombo = -1;
    private String cachedComboText = "0 Combo";

    private int cachedReachCenti = -1;
    private String cachedReachText = "0.00 blocks";

    private int cachedFrameTenths = -1;
    private String cachedFrameText = "0.0 ms";

    private int cachedClockMinute = -1;
    private boolean cachedClock24h;
    private String cachedClockText = "12:00";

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
        long nowMs = System.currentTimeMillis();

        for (HudWidget widget : state.hud().all()) {
            if (!widget.isVisible()) {
                continue;
            }
            switch (widget.id()) {
                case "fps" -> drawSingleLine(context, widget, formatFps(snapshot, state.config().client.showFpsLow), nativeStyle);
                case "coords" -> drawSingleLine(context, widget, formatCoords(client, state.config().client.showCoordsBiome), nativeStyle);
                case "direction" -> drawSingleLine(context, widget, formatDirection(client), nativeStyle);
                case "frame_time" -> drawSingleLine(context, widget, formatFrameTime(snapshot), nativeStyle);
                case "ping" -> drawSingleLine(context, widget, formatPing(server), nativeStyle);
                case "cps" -> drawSingleLine(context, widget, formatCps(state), nativeStyle);
                case "clock" -> drawSingleLine(context, widget, formatClock(state.config().client.clock24h), nativeStyle);
                case "combo" -> {
                    int combo = state.combat().combo(nowMs);
                    if (combo > 0) {
                        drawSingleLine(context, widget, formatCombo(combo), nativeStyle);
                    }
                }
                case "reach" -> {
                    if (state.combat().hasRecentReach(nowMs)) {
                        drawSingleLine(context, widget, formatReach(state.combat().lastReachBlocks()), nativeStyle);
                    }
                }
                case "keystrokes" -> drawKeystrokes(context, widget, client, state);
                case "armor" -> drawArmor(context, widget, client, state.config().client.armorNumericDurability);
                case "effects" -> drawEffects(context, widget, client, nativeStyle);
                case "cooldowns" -> drawCooldowns(context, widget, client, nativeStyle);
                case "pvp_items" -> drawPvpItems(context, widget, client, state.config().client);
                case "target_hud" -> drawTargetHud(context, widget, client, state, nowMs);
                default -> {
                }
            }
        }

        drawStatusBadges(context, client, state, width, nativeStyle);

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
            cachedFpsText = showLow ? fps + " FPS  \u00b7  1% " + low : fps + " FPS";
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

    private String formatFrameTime(TelemetrySnapshot snapshot) {
        int tenths = (int) Math.round(snapshot.frameTimeMs() * 10.0);
        if (tenths != cachedFrameTenths) {
            cachedFrameTenths = tenths;
            cachedFrameText = (tenths / 10) + "." + Math.abs(tenths % 10) + " ms";
        }
        return cachedFrameText;
    }

    private String formatPing(ServerInfo server) {
        boolean local = server == null;
        int ping = local ? 0 : (int) server.ping;
        if (local != cachedLocalPing || ping != cachedPing) {
            cachedLocalPing = local;
            cachedPing = ping;
            cachedPingText = local ? "Local" : ping + " ms";
        }
        return cachedPingText;
    }

    private String formatCps(JayverClientState state) {
        int l = state.clicks().leftCps();
        int r = state.clicks().rightCps();
        if (l != cachedLmb || r != cachedRmb) {
            cachedLmb = l;
            cachedRmb = r;
            cachedCpsText = l + " | " + r;
        }
        return cachedCpsText;
    }

    private String formatCombo(int combo) {
        if (combo != cachedCombo) {
            cachedCombo = combo;
            cachedComboText = combo + " Combo";
        }
        return cachedComboText;
    }

    private String formatReach(double blocks) {
        int centi = (int) Math.round(blocks * 100.0);
        if (centi != cachedReachCenti) {
            cachedReachCenti = centi;
            cachedReachText = String.format(Locale.ROOT, "%.2f blocks", centi / 100.0);
        }
        return cachedReachText;
    }

    private String formatClock(boolean clock24h) {
        LocalTime now = LocalTime.now();
        int minKey = now.getHour() * 60 + now.getMinute();
        if (minKey != cachedClockMinute || clock24h != cachedClock24h) {
            cachedClockMinute = minKey;
            cachedClock24h = clock24h;
            cachedClockText = now.format(clock24h ? CLOCK_24 : CLOCK_12);
        }
        return cachedClockText;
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

    private void drawKeystrokes(DrawContext context, HudWidget widget, MinecraftClient client, JayverClientState state) {
        boolean w = client.options.forwardKey.isPressed();
        boolean a = client.options.leftKey.isPressed();
        boolean s = client.options.backKey.isPressed();
        boolean d = client.options.rightKey.isPressed();
        boolean lmb = client.options.attackKey.isPressed();
        boolean rmb = client.options.useKey.isPressed();
        boolean space = client.options.jumpKey.isPressed();
        boolean showCps = state.config().client.keystrokesShowCps;

        float scale = (float) widget.scale();
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(widget.pixelX(windowWidth()), widget.pixelY(windowHeight()));
        matrices.scale(scale, scale);

        int col2 = KEY_PAD + KEY_W + KEY_GAP;
        int col3 = KEY_PAD + 2 * (KEY_W + KEY_GAP);
        wideKey(context, col2, KEY_PAD, KEY_W, KEY_H, "W", null, w);
        wideKey(context, KEY_PAD, KEY_PAD + KEY_H + KEY_GAP, KEY_W, KEY_H, "A", null, a);
        wideKey(context, col2, KEY_PAD + KEY_H + KEY_GAP, KEY_W, KEY_H, "S", null, s);
        wideKey(context, col3, KEY_PAD + KEY_H + KEY_GAP, KEY_W, KEY_H, "D", null, d);

        int row3 = KEY_PAD + 2 * (KEY_H + KEY_GAP);
        int mbH = showCps ? 18 : 14;
        String lSub = showCps ? state.clicks().leftCps() + " CPS" : null;
        String rSub = showCps ? state.clicks().rightCps() + " CPS" : null;
        wideKey(context, KEY_PAD, row3, 31, mbH, "LMB", lSub, lmb);
        wideKey(context, KEY_PAD + 33, row3, 31, mbH, "RMB", rSub, rmb);

        int row4 = row3 + mbH + KEY_GAP;
        wideKey(context, KEY_PAD, row4, 64, 10, "", null, space);
        context.fill(KEY_PAD + 18, row4 + 4, KEY_PAD + 46, row4 + 5, space ? 0xFF0B0C10 : 0xFFA8B0BF);

        matrices.popMatrix();
    }

    private void wideKey(DrawContext context, int x, int y, int w, int h, String label, String sub, boolean down) {
        context.fill(x, y, x + w, y + h, 0xCC0B0C10);
        context.fill(x + 1, y + 1, x + w - 1, y + h - 1, down ? 0xE6FFFFFF : 0xA6171A21);
        int fg = down ? 0xFF0B0C10 : 0xFFFFFFFF;
        TextRenderer font = Theme.textRenderer();
        if (!label.isEmpty()) {
            if (sub != null) {
                context.drawText(font, label, x + (w - font.getWidth(label)) / 2, y + 2, fg, !down);
                int sw = font.getWidth(sub);
                smallText(context, font, sub, x + w / 2, y + 11, down ? 0xFF333333 : 0xFFA8B0BF, sw);
            } else {
                context.drawText(font, label, x + (w - font.getWidth(label)) / 2, y + (h - 7) / 2, fg, !down);
            }
        }
    }

    private void smallText(DrawContext context, TextRenderer font, String text, int centerX, int y, int color, int tw) {
        var m = context.getMatrices();
        m.pushMatrix();
        m.translate(centerX, y);
        m.scale(0.62f, 0.62f);
        context.drawText(font, text, -tw / 2, 0, color, false);
        m.popMatrix();
    }

    private void drawArmor(DrawContext context, HudWidget widget, MinecraftClient client, boolean numericDur) {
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
            if (stack != null && !stack.isEmpty()) present++;
        }
        if (present == 0) {
            return;
        }

        float scale = (float) widget.scale();
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(widget.pixelX(windowWidth()), widget.pixelY(windowHeight()));
        matrices.scale(scale, scale);

        TextRenderer fonts = Theme.textRenderer();
        int slot = 0;
        for (ItemStack stack : slots) {
            if (stack == null || stack.isEmpty()) continue;
            int x = slot * 22;
            context.drawItem(stack, x, 0);
            if (stack.isDamaged() && stack.getMaxDamage() > 0) {
                int remain = stack.getMaxDamage() - stack.getDamage();
                float ratio = (float) remain / stack.getMaxDamage();
                int barColor = ratio > 0.5f ? 0xFF4ADE80 : (ratio > 0.2f ? 0xFFFBBF24 : 0xFFF87171);
                if (numericDur) {
                    String num = Integer.toString(remain);
                    context.drawText(fonts, num, x + 8 - fonts.getWidth(num) / 2, 16, barColor, true);
                } else {
                    int fillW = Math.max(1, Math.round(16 * ratio));
                    context.fill(x, 16, x + 16, 18, 0xCC0B0C10);
                    context.fill(x, 16, x + fillW, 18, barColor);
                }
            }
            slot++;
        }
        matrices.popMatrix();
    }

    private void drawEffects(DrawContext context, HudWidget widget, MinecraftClient client, boolean nativeStyle) {
        var active = client.player.getStatusEffects();
        if (active.isEmpty()) {
            return;
        }
        List<StatusEffectInstance> effects = new ArrayList<>(active);
        effects.sort(Comparator.comparingInt(StatusEffectInstance::getDuration));
        float scale = (float) widget.scale();
        var m = context.getMatrices();
        TextRenderer font = Theme.textRenderer();
        m.pushMatrix();
        m.translate(widget.pixelX(windowWidth()), widget.pixelY(windowHeight()));
        m.scale(scale, scale);

        int y = 0;
        int shown = 0;
        for (var effect : effects) {
            if (shown >= 6) break;
            String name = effect.getEffectType().value().getName().getString();
            int amp = effect.getAmplifier();
            int dur = effect.getDuration();
            boolean low = dur >= 0 && dur < 200;
            String timer = dur < 0 ? "\u221e" : formatTime(dur);
            String line = name + (amp > 0 ? " " + roman(amp + 1) : "") + "  " + timer;
            int color = low ? (dur < 100 ? 0xFFF87171 : 0xFFFBBF24) : 0xFFFFFFFF;
            if (nativeStyle) {
                context.drawText(font, line, 0, y, color, true);
            } else {
                Theme.hudPill(context, 0, y, font.getWidth(line) + 10, 12);
                context.drawText(font, line, 5, y + 2, color, true);
            }
            y += nativeStyle ? 10 : 14;
            shown++;
        }
        m.popMatrix();
    }

    private void drawCooldowns(DrawContext context, HudWidget widget, MinecraftClient client, boolean nativeStyle) {
        var cooldowns = client.player.getItemCooldownManager();
        TextRenderer font = Theme.textRenderer();
        float scale = (float) widget.scale();
        var m = context.getMatrices();
        int y = 0;
        boolean started = false;
        for (int i = 0; i < COOLDOWN_ITEMS.length; i++) {
            ItemStack probe = new ItemStack(COOLDOWN_ITEMS[i]);
            float pct = cooldowns.getCooldownProgress(probe, 0.0f);
            if (pct <= 0.0f) continue;
            if (!started) {
                m.pushMatrix();
                m.translate(widget.pixelX(windowWidth()), widget.pixelY(windowHeight()));
                m.scale(scale, scale);
                started = true;
            }
            String text = COOLDOWN_LABELS[i] + "  " + Math.round(pct * 100) + "%";
            if (!nativeStyle) {
                Theme.hudPill(context, 0, y, 88, 12);
                context.drawText(font, text, 5, y + 2, 0xFFFBBF24, true);
            } else {
                context.drawText(font, text, 0, y, 0xFFFBBF24, true);
            }
            y += 11;
        }
        if (started) {
            m.popMatrix();
        }
    }

    private void drawPvpItems(DrawContext context, HudWidget widget, MinecraftClient client,
                              JayverConfig.ClientSettings cfg) {
        var inv = client.player.getInventory();
        int totems = 0, gapples = 0, pearls = 0, arrows = 0, crystals = 0;
        for (int i = 0; i < inv.size(); i++) {
            ItemStack stack = inv.getStack(i);
            if (stack.isEmpty()) continue;
            int count = stack.getCount();
            if (stack.isOf(Items.TOTEM_OF_UNDYING)) totems += count;
            else if (stack.isOf(Items.GOLDEN_APPLE) || stack.isOf(Items.ENCHANTED_GOLDEN_APPLE)) gapples += count;
            else if (stack.isOf(Items.ENDER_PEARL)) pearls += count;
            else if (stack.isOf(Items.ARROW) || stack.isOf(Items.SPECTRAL_ARROW) || stack.isOf(Items.TIPPED_ARROW)) arrows += count;
            else if (stack.isOf(Items.END_CRYSTAL)) crystals += count;
        }

        float scale = (float) widget.scale();
        var m = context.getMatrices();
        m.pushMatrix();
        m.translate(widget.pixelX(windowWidth()), widget.pixelY(windowHeight()));
        m.scale(scale, scale);

        int x = 0;
        x = drawItemCount(context, cfg.pvpItemsTotems, Items.TOTEM_OF_UNDYING, totems, x);
        x = drawItemCount(context, cfg.pvpItemsGapples, Items.GOLDEN_APPLE, gapples, x);
        x = drawItemCount(context, cfg.pvpItemsPearls, Items.ENDER_PEARL, pearls, x);
        x = drawItemCount(context, cfg.pvpItemsArrows, Items.ARROW, arrows, x);
        drawItemCount(context, cfg.pvpItemsCrystals, Items.END_CRYSTAL, crystals, x);

        m.popMatrix();
    }

    private int drawItemCount(DrawContext context, boolean enabled, Item item, int count, int x) {
        if (!enabled) return x;
        context.drawItem(new ItemStack(item), x, 0);
        String txt = Integer.toString(count);
        TextRenderer font = Theme.textRenderer();
        context.drawText(font, txt, x + 17 - font.getWidth(txt), 9, count == 0 ? 0xFFF87171 : 0xFFFFFFFF, true);
        return x + 20;
    }

    private void drawTargetHud(DrawContext context, HudWidget widget, MinecraftClient client,
                               JayverClientState state, long nowMs) {
        int id = state.combat().activeTargetId(nowMs);
        if (id < 0 || client.world == null) return;
        Entity target = client.world.getEntityById(id);
        if (!(target instanceof AbstractClientPlayerEntity player) || player.isInvisible()) return;

        int w = 128;
        int h = 36;
        float scale = (float) widget.scale();
        var m = context.getMatrices();
        m.pushMatrix();
        m.translate(widget.pixelX(windowWidth()), widget.pixelY(windowHeight()));
        m.scale(scale, scale);

        Theme.bevelPanel(context, 0, 0, w, h, 0xD9171A21);
        PlayerSkinDrawer.draw(context, player.getSkin(), 5, 5, 24);

        TextRenderer font = Theme.textRenderer();
        String name = font.trimToWidth(player.getName().getString(), 88);
        context.drawText(font, name, 34, 5, 0xFFFFFFFF, true);

        float hp = player.getHealth();
        float maxHp = Math.max(1.0f, player.getMaxHealth());
        float abs = player.getAbsorptionAmount();
        String hpText = String.format(Locale.ROOT, "%.1f HP", hp + abs);
        context.drawText(font, hpText, 34, 15, abs > 0 ? 0xFFFBBF24 : 0xFFA8B0BF, true);

        int barX = 34;
        int barY = 26;
        int barW = 88;
        float ratio = Math.max(0.0f, Math.min(1.0f, hp / maxHp));
        context.fill(barX, barY, barX + barW, barY + 5, 0xFF0B0C10);
        int fillColor = ratio > 0.5f ? 0xFF4ADE80 : (ratio > 0.25f ? 0xFFFBBF24 : 0xFFF87171);
        context.fill(barX + 1, barY + 1, barX + 1 + Math.round((barW - 2) * ratio), barY + 4, fillColor);

        m.popMatrix();
    }

    private void drawStatusBadges(DrawContext context, MinecraftClient client, JayverClientState state,
                                  int width, boolean nativeStyle) {
        TextRenderer fonts = Theme.textRenderer();
        int y = 26;
        if (state.toggleSprintModule().isEnabled() && client.player.isSprinting()) {
            y = drawBadge(context, fonts, "[Sprinting (Toggled)]", width, y, nativeStyle);
        }
        if (state.toggleSneakModule().isLatched()) {
            drawBadge(context, fonts, "[Sneaking (Toggled)]", width, y, nativeStyle);
        }
    }

    private int drawBadge(DrawContext context, TextRenderer fonts, String badge, int width, int y, boolean nativeStyle) {
        if (nativeStyle) {
            int x = (width - fonts.getWidth(badge)) / 2;
            context.drawText(fonts, badge, x, y, 0xFFFFFFFF, true);
            return y + 11;
        }
        int pillWidth = Theme.uiWidth(badge) + 12;
        int x = (width - pillWidth) / 2;
        Theme.hudPill(context, x, y, pillWidth, 14);
        Theme.ui(context, badge, x + 6, y + 3, Theme.TEXT_PRIMARY);
        return y + 17;
    }

    private void drawNotice(DrawContext context, String notice, int width, boolean nativeStyle) {
        if (nativeStyle) {
            TextRenderer fonts = Theme.textRenderer();
            context.drawText(fonts, notice, (width - fonts.getWidth(notice)) / 2, 8, 0xFFFBBF24, true);
        } else {
            int pillWidth = Theme.uiWidth(notice) + 16;
            int x = (width - pillWidth) / 2;
            Theme.hudPill(context, x, 6, pillWidth, 16);
            Theme.ui(context, notice, x + 8, 10, Theme.TEXT_PRIMARY);
        }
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

    private static int windowWidth() {
        return MinecraftClient.getInstance().getWindow().getScaledWidth();
    }

    private static int windowHeight() {
        return MinecraftClient.getInstance().getWindow().getScaledHeight();
    }

    private static String biomeName(MinecraftClient client) {
        if (client.world == null) return null;
        return client.world.getBiome(client.player.getBlockPos())
                .getKey()
                .map(key -> key.getValue().toString())
                .map(HudRenderer::titleCaseBiomePath)
                .orElse(null);
    }

    private static String titleCaseBiomePath(String id) {
        int colon = id.indexOf(':');
        String path = colon >= 0 ? id.substring(colon + 1) : id;
        StringBuilder pretty = new StringBuilder(path.length() + 4);
        for (String word : path.split("_")) {
            if (word.isEmpty()) continue;
            if (pretty.length() > 0) pretty.append(' ');
            pretty.append(Character.toUpperCase(word.charAt(0))).append(word, 1, word.length());
        }
        return pretty.length() > 0 ? pretty.toString() : path;
    }
}
