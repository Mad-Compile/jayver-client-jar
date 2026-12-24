package dev.jayver.client.fabric26.screen;

import com.mojang.blaze3d.platform.InputConstants;
import dev.jayver.client.core.config.JayverConfig;
import dev.jayver.client.core.hud.HudWidget;
import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleSettings;
import dev.jayver.client.core.ui.Ease;
import dev.jayver.client.core.ui.HoverEase;
import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import dev.jayver.client.fabric26.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Right Shift overlay (MC 26.3) — left nav rail (Modules / HUD / Settings),
 * searchable module cards, clipped & scrollable panes, and smooth cubic-bezier
 * controls rendered on matte obsidian surfaces with zero overlap or flicker.
 */
public final class JayverOverlayScreen extends Screen {

    private static final int MAX_PANEL_W = 720;
    private static final int MAX_PANEL_H = 440;
    private static final int RAIL_W = 106;
    private static final int CARD_H = 42;
    private static final int SETTING_H = 26;
    private static final int ROW_H = 26;
    private static final int FOOTER_H = 22;

    private enum Section { MODULES, HUD, SETTINGS }

    private Section section = Section.MODULES;
    private final Set<String> expanded = new HashSet<>();

    private EditBox search;
    private final List<Hit> hits = new ArrayList<>();
    private final HoverEase ease = new HoverEase(Ease.STANDARD);

    // Geometry resolved in init().
    private int panelX;
    private int panelY;
    private int panelW;
    private int panelH;
    private int contentX;
    private int contentY;
    private int contentW;
    private int contentH;
    private int listY;
    private int listH;
    private int paneListY;
    private int paneListH;
    private double scrollY;
    private double maxScroll;

    private SliderDrag sliderDrag;

    public JayverOverlayScreen() {
        super(Component.literal("Jayver"));
    }

    private record Hit(int x, int y, int w, int h, boolean inList, Consumer<MouseButtonEvent> action) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private record SliderDrag(ClientModule module, String key, int trackX, int trackW, double min, double max) {
    }

    // ------------------------------------------------------------------
    // Layout
    // ------------------------------------------------------------------

    @Override
    protected void init() {
        panelW = Math.min(MAX_PANEL_W, Math.max(300, width - 32));
        panelH = Math.min(MAX_PANEL_H, Math.max(220, height - 32));
        panelX = (width - panelW) / 2;
        panelY = (height - panelH) / 2;

        contentX = panelX + RAIL_W + 14;
        contentY = panelY + 14;
        contentW = panelW - RAIL_W - 28;
        contentH = panelH - 28;

        listY = contentY + 42;
        listH = Math.max(40, contentH - 42 - FOOTER_H - 10);

        paneListY = contentY + 20;
        paneListH = Math.max(40, contentH - 20 - FOOTER_H - 10);

        String keep = search == null ? "" : search.getValue();
        search = new EditBox(Theme.textRenderer(), contentX, contentY + 18, contentW, 18, Component.literal(""));
        search.setValue(keep);
    }

    // ------------------------------------------------------------------
    // Rendering
    // ------------------------------------------------------------------

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        Theme.canvas(context, width, height, 0xA8);
        Theme.card(context, panelX, panelY, panelW, panelH, false);

        // Subtle rail divider.
        context.fill(panelX + RAIL_W, panelY + 10, panelX + RAIL_W + 1, panelY + panelH - 10, 0x14FFFFFF);

        hits.clear();
        long now = System.currentTimeMillis();

        drawRail(context, mouseX, mouseY, now);

        switch (section) {
            case MODULES -> drawModules(context, mouseX, mouseY, delta, now);
            case HUD -> drawHudPane(context, mouseX, mouseY, now);
            case SETTINGS -> drawSettingsPane(context, mouseX, mouseY, now);
        }
    }

    /** Left nav rail: brand mark + section tabs with eased matte pills. */
    private void drawRail(GuiGraphicsExtractor context, int mouseX, int mouseY, long now) {
        Theme.uiSemi(context, "JAYVER", panelX + 12, panelY + 14, Theme.TEXT_PRIMARY);
        int dotX = panelX + 12 + Theme.uiSemiWidth("JAYVER") + 5;
        context.fill(dotX, panelY + 16, dotX + 4, panelY + 20, Theme.ACCENT_LIVE);

        String[] labels = {"Modules", "HUD", "Settings"};
        Section[] sections = {Section.MODULES, Section.HUD, Section.SETTINGS};
        int y = panelY + 40;
        for (int i = 0; i < labels.length; i++) {
            int x = panelX + 8;
            int w = RAIL_W - 16;
            int h = 24;
            boolean active = section == sections[i];
            boolean hover = inside(mouseX, mouseY, x, y, w, h);
            float t = ease.progress("nav:" + labels[i], active || hover, now);
            if (active || t > 0.01F) {
                Theme.pillEased(context, x, y, w, h, active ? 1.0F : t * 0.7F);
            }
            if (active) {
                context.fill(x + 1, y + 5, x + 3, y + h - 5, Theme.ACCENT_LIVE);
            }
            int textColor = active ? Theme.TEXT_PRIMARY
                    : Ease.lerpColor(Theme.TEXT_MUTED, Theme.TEXT_PRIMARY, t);
            Theme.ui(context, labels[i], x + 10, y + (h - 8) / 2, textColor);

            final Section target = sections[i];
            hits.add(new Hit(x, y, w, h, false, click -> {
                if (section != target) {
                    section = target;
                    scrollY = 0;
                    sliderDrag = null;
                }
            }));
            y += h + 5;
        }

        Theme.ui(context, "R-Shift", panelX + 12, panelY + panelH - 22, 0x66FFFFFF);
    }

    // ------------------------------------------------------------------
    // Modules section
    // ------------------------------------------------------------------

    private void drawModules(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta, long now) {
        List<ClientModule> modules = filtered();
        String count = modules.size() + " modules";
        Theme.uiSemi(context, "MODULES", contentX, contentY + 2, Theme.TEXT_PRIMARY);
        Theme.ui(context, count, contentX + contentW - Theme.uiWidth(count), contentY + 2, Theme.TEXT_MUTED);

        search.extractRenderState(context, mouseX, mouseY, delta);

        context.enableScissor(contentX, listY, contentX + contentW, listY + listH);
        int y = listY - (int) scrollY;
        int contentHeight = 0;
        for (ClientModule module : modules) {
            boolean isOpen = expanded.contains(module.id());
            int cardHeight = CARD_H + (isOpen ? settingsOf(module).size() * SETTING_H : 0);
            if (y + cardHeight >= listY - 40 && y <= listY + listH + 40) {
                renderCard(context, module, contentX, y, contentW, isOpen, mouseX, mouseY, now);
            }
            y += cardHeight + 6;
            contentHeight += cardHeight + 6;
        }
        maxScroll = Math.max(0, contentHeight - listH);
        scrollY = Math.max(0, Math.min(scrollY, maxScroll));
        context.disableScissor();

        if (modules.isEmpty()) {
            String empty = "No modules match";
            Theme.ui(context, empty, contentX + (contentW - Theme.uiWidth(empty)) / 2,
                    listY + 12, Theme.TEXT_MUTED);
        }

        drawFooter(context, mouseX, mouseY, now);
    }

    private void renderCard(GuiGraphicsExtractor context, ClientModule module, int x, int y, int w,
                            boolean isOpen, int mouseX, int mouseY, long now) {
        boolean hover = inside(mouseX, mouseY, x, y, w, CARD_H);
        JayverClientState state = JayverClient26Mod.state();
        boolean locked = state != null && state.fairPlay().isLocked(module.id());
        float ht = ease.progress("card:" + module.id(), hover, now);
        Theme.cardEased(context, x, y, w, CARD_H, ht);

        Theme.uiSemi(context, module.name(), x + 10, y + 8, Theme.TEXT_PRIMARY);
        String desc = module.description();
        int maxWidth = Math.max(40, w - 104);
        while (desc.length() > 4 && Theme.uiWidth(desc) > maxWidth) {
            desc = desc.substring(0, desc.length() - 1);
        }
        if (!desc.equals(module.description())) {
            desc = desc + "…";
        }
        Theme.ui(context, desc, x + 10, y + 23, Theme.TEXT_MUTED);

        int toggleX = x + w - 58;
        int toggleY = y + (CARD_H - 14) / 2;
        if (locked) {
            Theme.ui(context, "Locked", toggleX - 2, y + (CARD_H - 8) / 2, Theme.TEXT_MUTED);
        } else {
            switchControl(context, "mod:" + module.id(), module.isEnabled(),
                    toggleX, toggleY, 32, 14, now);
        }

        Theme.ui(context, isOpen ? "▾" : "▸", x + w - 18, y + (CARD_H - 8) / 2,
                hover ? Theme.TEXT_PRIMARY : Theme.TEXT_MUTED);

        Consumer<MouseButtonEvent> cardAction = click -> {
            JayverClientState s = JayverClient26Mod.state();
            if (s == null) {
                return;
            }
            if (locked) {
                s.showNotice(s.fairPlay().notice());
            } else {
                module.toggle();
                s.save();
            }
        };
        hits.add(new Hit(x, y, w, CARD_H, true, cardAction));
        if (!locked) {
            hits.add(new Hit(toggleX - 4, toggleY - 6, 40, 26, true, cardAction));
        }
        hits.add(new Hit(x + w - 24, y + 4, 22, CARD_H - 8, true, click -> {
            if (!expanded.add(module.id())) {
                expanded.remove(module.id());
            }
        }));

        int sy = y + CARD_H + 2;
        if (isOpen) {
            for (ModuleSettings.Descriptor descriptor : settingsOf(module)) {
                renderSetting(context, module, descriptor, x, sy, w, mouseX, mouseY, now);
                sy += SETTING_H;
            }
        }
    }

    private void renderSetting(GuiGraphicsExtractor context, ClientModule module, ModuleSettings.Descriptor descriptor,
                               int x, int y, int w, int mouseX, int mouseY, long now) {
        int sx = x + 8;
        int sw = w - 16;
        int sh = SETTING_H - 4;
        Theme.pill(context, sx, y, sw, sh, false);
        Theme.ui(context, descriptor.key(), sx + 8, y + (sh - 8) / 2, Theme.TEXT_MUTED);

        switch (descriptor.kind()) {
            case BOOLEAN -> {
                boolean value = module.settings().getBoolean(descriptor.key());
                int toggleX = sx + sw - 40;
                switchControl(context, "set:" + module.id() + ":" + descriptor.key(), value,
                        toggleX, y + (sh - 14) / 2, 32, 14, now);
                hits.add(new Hit(sx, y, sw, sh, true, click -> {
                    module.settings().set(descriptor.key(),
                            !module.settings().getBoolean(descriptor.key()));
                    JayverClient26Mod.state().save();
                }));
            }
            case INT, DOUBLE -> {
                double min = descriptor.min();
                double max = descriptor.max();
                double value = currentOf(module, descriptor.key());
                int trackX = sx + 8 + Theme.uiWidth(descriptor.key()) + 10;
                int trackW = Math.max(30, sx + sw - 54 - trackX);
                int trackY = y + sh / 2 - 1;
                sliderControl(context, value, min, max, trackX, trackY, trackW);

                String shown = descriptor.kind() == ModuleSettings.Kind.INT
                        ? Integer.toString((int) Math.round(value))
                        : String.format(Locale.ROOT, "%.2f", value);
                Theme.ui(context, shown, sx + sw - 8 - Theme.uiWidth(shown), y + (sh - 8) / 2, Theme.TEXT_PRIMARY);

                SliderDrag drag = new SliderDrag(module, descriptor.key(), trackX, trackW, min, max);
                hits.add(new Hit(trackX - 4, y, trackW + 8, sh, true, click -> {
                    sliderDrag = drag;
                    applySliderAt(drag, click.x());
                }));
            }
            case STRING -> {
                List<String> choices = descriptor.choices();
                String value = module.settings().getString(descriptor.key());
                if (choices.isEmpty()) {
                    Theme.ui(context, value, sx + sw - 8 - Theme.uiWidth(value), y + (sh - 8) / 2, Theme.TEXT_PRIMARY);
                } else if (choices.size() <= 4 && Theme.uiWidth(String.join(" ", choices)) + 30 <= sw - 90) {
                    choicePills(context, "cp:" + module.id() + ":" + descriptor.key(),
                            choices, value, sx + sw - 6, y + (sh - 16) / 2, mouseX, mouseY, now,
                            picked -> {
                                module.settings().set(descriptor.key(), picked);
                                JayverClient26Mod.state().save();
                            });
                } else {
                    int tw = Theme.uiWidth(value);
                    Theme.ui(context, value, sx + sw - 20 - tw, y + (sh - 8) / 2, Theme.TEXT_PRIMARY);
                    Theme.ui(context, "▸", sx + sw - 12, y + (sh - 8) / 2, Theme.TEXT_MUTED);
                    hits.add(new Hit(sx, y, sw, sh, true, click -> {
                        int index = choices.indexOf(module.settings().getString(descriptor.key()));
                        module.settings().set(descriptor.key(), choices.get((index + 1) % choices.size()));
                        JayverClient26Mod.state().save();
                    }));
                }
            }
        }
    }

    // ------------------------------------------------------------------
    // HUD section (starts cleanly at paneListY, right-aligned scale %)
    // ------------------------------------------------------------------

    private void drawHudPane(GuiGraphicsExtractor context, int mouseX, int mouseY, long now) {
        JayverClientState state = JayverClient26Mod.state();
        Theme.uiSemi(context, "HUD", contentX, contentY + 2, Theme.TEXT_PRIMARY);
        String hint = "widget visibility";
        Theme.ui(context, hint, contentX + contentW - Theme.uiWidth(hint), contentY + 2, Theme.TEXT_MUTED);

        if (state == null) {
            drawFooter(context, mouseX, mouseY, now);
            return;
        }

        context.enableScissor(contentX, paneListY, contentX + contentW, paneListY + paneListH);
        int y = paneListY - (int) scrollY;
        int contentHeight = 0;
        int rowBoxH = ROW_H - 3;
        for (HudWidget widget : state.hud().all()) {
            if (y + ROW_H >= paneListY - 30 && y <= paneListY + paneListH + 30) {
                boolean hover = inside(mouseX, mouseY, contentX, y, contentW, rowBoxH);
                float ht = ease.progress("hudrow:" + widget.id(), hover, now);
                Theme.pillEased(context, contentX, y, contentW, rowBoxH, ht);

                int textY = y + (rowBoxH - 8) / 2;
                int toggleX = contentX + contentW - 42;
                String pct = Math.round(widget.scale() * 100) + "%";
                int pctX = toggleX - 10 - Theme.uiWidth(pct);

                Theme.ui(context, widget.label(), contentX + 10, textY, Theme.TEXT_PRIMARY);
                Theme.ui(context, pct, pctX, textY, Theme.TEXT_MUTED);
                switchControl(context, "hud:" + widget.id(), widget.isVisible(),
                        toggleX, y + (rowBoxH - 14) / 2, 32, 14, now);

                final HudWidget target = widget;
                hits.add(new Hit(contentX, y, contentW, rowBoxH, true, click -> {
                    target.setVisible(!target.isVisible());
                    JayverClient26Mod.state().save();
                }));
            }
            y += ROW_H;
            contentHeight += ROW_H;
        }
        maxScroll = Math.max(0, contentHeight - paneListH);
        scrollY = Math.max(0, Math.min(scrollY, maxScroll));
        context.disableScissor();

        drawFooter(context, mouseX, mouseY, now);
    }

    // ------------------------------------------------------------------
    // Settings section (clipped & scrollable, zero overflow)
    // ------------------------------------------------------------------

    private void drawSettingsPane(GuiGraphicsExtractor context, int mouseX, int mouseY, long now) {
        JayverClientState state = JayverClient26Mod.state();
        Theme.uiSemi(context, "SETTINGS", contentX, contentY + 2, Theme.TEXT_PRIMARY);
        String hint = "client preferences";
        Theme.ui(context, hint, contentX + contentW - Theme.uiWidth(hint), contentY + 2, Theme.TEXT_MUTED);

        if (state == null) {
            drawFooter(context, mouseX, mouseY, now);
            return;
        }

        var cfg = state.config().client;
        String[] labels = {
                "Custom Title Screen",
                "Title Background Blur",
                "Obsidian Splash Screen",
                "HUD Glass Pills",
                "Show 1% Low FPS",
                "Show Biome in Coords",
                "24-hour Clock",
                "Dynamic FPS Limiter",
                "Disable Terrain Fog",
                "Reduce Rain Particles",
                "Disable Entity Shadows"
        };
        boolean[] values = {
                cfg.customTitleScreen,
                cfg.titleBackgroundBlur,
                cfg.customSplashScreen,
                cfg.hudStyle == JayverConfig.HudStyle.PILL,
                cfg.showFpsLow,
                cfg.showCoordsBiome,
                cfg.clock24h,
                cfg.dynamicFpsLimiter,
                cfg.disableTerrainFog,
                cfg.reduceRainParticles,
                cfg.disableEntityShadows
        };

        context.enableScissor(contentX, paneListY, contentX + contentW, paneListY + paneListH);
        int y = paneListY - (int) scrollY;
        int contentHeight = 0;
        int rowBoxH = ROW_H - 3;
        for (int i = 0; i < labels.length; i++) {
            if (i == 7) {
                int headerH = 16;
                if (y + headerH >= paneListY - 20 && y <= paneListY + paneListH + 20) {
                    Theme.uiSemi(context, "PERFORMANCE", contentX + 2, y + 5, Theme.TEXT_MUTED);
                }
                y += headerH;
                contentHeight += headerH;
            }
            if (y + ROW_H >= paneListY - 30 && y <= paneListY + paneListH + 30) {
                boolean hover = inside(mouseX, mouseY, contentX, y, contentW, rowBoxH);
                float ht = ease.progress("prefrow:" + i, hover, now);
                Theme.pillEased(context, contentX, y, contentW, rowBoxH, ht);
                Theme.ui(context, labels[i], contentX + 10, y + (rowBoxH - 8) / 2, Theme.TEXT_PRIMARY);
                int toggleX = contentX + contentW - 42;
                switchControl(context, "pref:" + i, values[i], toggleX, y + (rowBoxH - 14) / 2, 32, 14, now);
                final int idx = i;
                hits.add(new Hit(contentX, y, contentW, rowBoxH, true, click -> {
                    JayverClientState s = JayverClient26Mod.state();
                    if (s == null) {
                        return;
                    }
                    var c = s.config().client;
                    switch (idx) {
                        case 0 -> c.customTitleScreen = !c.customTitleScreen;
                        case 1 -> c.titleBackgroundBlur = !c.titleBackgroundBlur;
                        case 2 -> c.customSplashScreen = !c.customSplashScreen;
                        case 3 -> c.hudStyle = c.hudStyle == JayverConfig.HudStyle.PILL
                                ? JayverConfig.HudStyle.NATIVE
                                : JayverConfig.HudStyle.PILL;
                        case 4 -> c.showFpsLow = !c.showFpsLow;
                        case 5 -> c.showCoordsBiome = !c.showCoordsBiome;
                        case 6 -> c.clock24h = !c.clock24h;
                        case 7 -> c.dynamicFpsLimiter = !c.dynamicFpsLimiter;
                        case 8 -> c.disableTerrainFog = !c.disableTerrainFog;
                        case 9 -> c.reduceRainParticles = !c.reduceRainParticles;
                        case 10 -> c.disableEntityShadows = !c.disableEntityShadows;
                    }
                    s.save();
                }));
            }
            y += ROW_H;
            contentHeight += ROW_H;
        }
        maxScroll = Math.max(0, contentHeight - paneListH);
        scrollY = Math.max(0, Math.min(scrollY, maxScroll));
        context.disableScissor();

        drawFooter(context, mouseX, mouseY, now);
    }

    // ------------------------------------------------------------------
    // Atomic matte controls
    // ------------------------------------------------------------------

    private void switchControl(GuiGraphicsExtractor context, String key, boolean on,
                               int x, int y, int w, int h, long now) {
        float t = ease.progress(key, on, now);
        int track = Ease.lerpColor(0xFF20252E, 0xFF1A4A3A, t);
        int border = Ease.lerpColor(0x24FFFFFF, 0x7034D399, t);
        context.fill(x, y, x + w, y + h, track);
        context.fill(x, y, x + w, y + 1, border);
        context.fill(x, y + h - 1, x + w, y + h, border);
        context.fill(x, y, x + 1, y + h, border);
        context.fill(x + w - 1, y, x + w, y + h, border);

        int knobSize = h - 4;
        int travel = w - knobSize - 4;
        int knobX = x + 2 + Math.round(travel * t);
        int knob = Ease.lerpColor(0xFFA0A8B4, Theme.ACCENT_LIVE, t);
        context.fill(knobX, y + 2, knobX + knobSize, y + 2 + knobSize, knob);
    }

    private void sliderControl(GuiGraphicsExtractor context, double value, double min, double max,
                               int trackX, int trackY, int trackW) {
        double frac = max > min ? (value - min) / (max - min) : 0;
        frac = Math.max(0, Math.min(1, frac));
        context.fill(trackX, trackY, trackX + trackW, trackY + 2, 0xFF272D38);
        int fillW = (int) Math.round(trackW * frac);
        if (fillW > 0) {
            context.fill(trackX, trackY, trackX + fillW, trackY + 2, Theme.ACCENT_LIVE);
        }
        int knobX = trackX + Math.max(0, Math.min(trackW - 4, fillW - 2));
        context.fill(knobX, trackY - 3, knobX + 4, trackY + 5, Theme.TEXT_PRIMARY);
    }

    private void choicePills(GuiGraphicsExtractor context, String key, List<String> choices, String selected,
                             int rightEdge, int y, int mouseX, int mouseY, long now,
                             Consumer<String> onPick) {
        int segW = 46;
        int gap = 3;
        int total = choices.size() * segW + (choices.size() - 1) * gap;
        int x = rightEdge - total;
        for (int i = 0; i < choices.size(); i++) {
            String choice = choices.get(i);
            boolean isSel = choice.equals(selected);
            boolean hover = inside(mouseX, mouseY, x, y, segW, 16);
            float t = ease.progress(key + ":" + i, isSel, now);
            int bg = Ease.lerpColor(hover ? 0xFF232832 : 0xFF161920, 0xFF1A4A3A, t);
            int border = Ease.lerpColor(0x20FFFFFF, 0x7034D399, t);
            context.fill(x, y, x + segW, y + 16, bg);
            context.fill(x, y, x + segW, y + 1, border);
            context.fill(x, y + 15, x + segW, y + 16, border);
            context.fill(x, y, x + 1, y + 16, border);
            context.fill(x + segW - 1, y, x + segW, y + 16, border);

            String label = choice;
            int lw = Theme.uiWidth(label);
            if (lw > segW - 8) {
                label = Theme.textRenderer().plainSubstrByWidth(label, segW - 8);
                lw = Theme.uiWidth(label);
            }
            int textColor = Ease.lerpColor(Theme.TEXT_MUTED, Theme.TEXT_PRIMARY, Math.max(t, hover ? 1F : 0F));
            Theme.ui(context, label, x + (segW - lw) / 2, y + 4, textColor);
            final String pick = choice;
            hits.add(new Hit(x, y, segW, 16, true, click -> onPick.accept(pick)));
            x += segW + gap;
        }
    }

    // ------------------------------------------------------------------
    // Shared footer
    // ------------------------------------------------------------------

    private void drawFooter(GuiGraphicsExtractor context, int mouseX, int mouseY, long now) {
        int footerY = panelY + panelH - FOOTER_H - 12;
        if (section == Section.HUD) {
            int half = (contentW - 8) / 2;
            button(context, "ftr:editor", "Open HUD Editor", contentX, footerY, half, FOOTER_H,
                    mouseX, mouseY, now, click -> minecraft.gui.setScreen(new JayverHudEditorScreen(this)));
            button(context, "ftr:done", "Done", contentX + half + 8, footerY, half, FOOTER_H,
                    mouseX, mouseY, now, click -> onClose());
        } else {
            button(context, "ftr:done", "Done", contentX, footerY, contentW, FOOTER_H,
                    mouseX, mouseY, now, click -> onClose());
        }
    }

    private void button(GuiGraphicsExtractor context, String key, String label, int x, int y, int w, int h,
                        int mouseX, int mouseY, long now, Consumer<MouseButtonEvent> action) {
        boolean hover = inside(mouseX, mouseY, x, y, w, h);
        float t = ease.progress(key, hover, now);
        Theme.pillEased(context, x, y, w, h, t);
        int tw = Theme.uiSemiWidth(label);
        int textColor = Ease.lerpColor(Theme.TEXT_MUTED, Theme.TEXT_PRIMARY, t);
        Theme.uiSemi(context, label, x + (w - tw) / 2, y + (h - 8) / 2, textColor);
        hits.add(new Hit(x, y, w, h, false, action));
    }

    // ------------------------------------------------------------------
    // Input
    // ------------------------------------------------------------------

    private int activeListY() {
        return section == Section.MODULES ? listY : paneListY;
    }

    private int activeListH() {
        return section == Section.MODULES ? listH : paneListH;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (section == Section.MODULES && search.mouseClicked(event, doubleClick)) {
            return true;
        }
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return super.mouseClicked(event, doubleClick);
        }
        boolean overList = inside(event.x(), event.y(), contentX, activeListY(), contentW, activeListH());
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit hit = hits.get(i);
            if (hit.inList() && !overList) {
                continue;
            }
            if (hit.contains(event.x(), event.y())) {
                hit.action().accept(event);
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    private void applySliderAt(SliderDrag drag, double mouseX) {
        double frac = drag.trackW() <= 0 ? 0 : (mouseX - drag.trackX()) / drag.trackW();
        frac = Math.max(0, Math.min(1, frac));
        setOf(drag.module(), drag.key(), drag.min() + frac * (drag.max() - drag.min()));
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        if (sliderDrag != null) {
            SliderDrag drag = sliderDrag;
            double current = currentOf(drag.module(), drag.key());
            double span = drag.max() - drag.min();
            double next = current + (drag.trackW() <= 0 ? 0 : deltaX / drag.trackW() * span);
            setOf(drag.module(), drag.key(), Math.max(drag.min(), Math.min(drag.max(), next)));
            return true;
        }
        return super.mouseDragged(event, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (sliderDrag != null) {
            sliderDrag = null;
            JayverClientState state = JayverClient26Mod.state();
            if (state != null) {
                state.save();
            }
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double amountX, double amountY) {
        if (inside(mouseX, mouseY, contentX, activeListY(), contentW, activeListH())) {
            scrollY = Math.max(0, Math.min(scrollY - amountY * 22, maxScroll));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, amountX, amountY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (section == Section.MODULES && search.isFocused() && search.keyPressed(event)) {
            return true;
        }
        if (event.isEscape()) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (section == Section.MODULES && search.isFocused() && search.charTyped(event)) {
            return true;
        }
        return super.charTyped(event);
    }

    @Override
    public void onClose() {
        JayverClientState state = JayverClient26Mod.state();
        if (state != null) {
            state.save();
        }
        minecraft.gui.setScreen(null);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private List<ClientModule> filtered() {
        JayverClientState state = JayverClient26Mod.state();
        if (state == null) {
            return List.of();
        }
        String query = search == null ? "" : search.getValue().trim().toLowerCase(Locale.ROOT);
        List<ClientModule> modules = new ArrayList<>(state.registry().all());
        modules.removeIf(module -> !query.isEmpty()
                && !module.name().toLowerCase(Locale.ROOT).contains(query)
                && !module.id().toLowerCase(Locale.ROOT).contains(query));
        modules.sort(Comparator.comparing(ClientModule::name));
        return modules;
    }

    private static List<ModuleSettings.Descriptor> settingsOf(ClientModule module) {
        return new ArrayList<>(module.settings().descriptors().values());
    }

    private static double currentOf(ClientModule module, String key) {
        ModuleSettings.Descriptor descriptor = module.settings().descriptors().get(key);
        if (descriptor == null) {
            return 0;
        }
        return descriptor.kind() == ModuleSettings.Kind.INT
                ? module.settings().getInt(key)
                : module.settings().getDouble(key);
    }

    private static void setOf(ClientModule module, String key, double value) {
        ModuleSettings.Descriptor descriptor = module.settings().descriptors().get(key);
        if (descriptor == null) {
            return;
        }
        if (descriptor.kind() == ModuleSettings.Kind.INT) {
            module.settings().set(key, (int) Math.round(value));
        } else {
            module.settings().set(key, value);
        }
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
