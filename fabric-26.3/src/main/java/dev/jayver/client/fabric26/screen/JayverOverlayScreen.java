package dev.jayver.client.fabric26.screen;

import dev.jayver.client.core.hud.HudWidget;
import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleSettings;
import com.mojang.blaze3d.platform.InputConstants;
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
 * Right Shift overlay — a thin top-level shell with a left nav rail
 * (Modules / HUD / Settings), searchable module cards, and atomic
 * smoked-glass controls (Switch, Slider, ChoicePill) animated with
 * Material 3 cubic-bezier easing. Discrete setting changes rebuild the
 * screen cleanly (context preserved) so state is never stale.
 */
public final class JayverOverlayScreen extends Screen {

    private static final int MAX_PANEL_W = 760;
    private static final int MAX_PANEL_H = 470;
    private static final int RAIL_W = 104;
    private static final int CARD_H = 44;
    private static final int SETTING_H = 26;
    private static final int ROW_H = 30;
    private static final int FOOTER_H = 24;

    private enum Section { MODULES, HUD, SETTINGS }

    private Section section = Section.MODULES;
    private final Set<String> expanded = new HashSet<>();
    private String pendingQuery = "";
    private double pendingScroll;

    private EditBox search;
    private final List<Hit> hits = new ArrayList<>();
    private final HoverEase ease = new HoverEase(Ease.STANDARD);

    // Content geometry (resolved in init()).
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
        panelW = Math.min(MAX_PANEL_W, width - 32);
        panelH = Math.min(MAX_PANEL_H, height - 32);
        panelX = (width - panelW) / 2;
        panelY = (height - panelH) / 2;

        contentX = panelX + RAIL_W + 14;
        contentY = panelY + 14;
        contentW = panelW - RAIL_W - 28;
        contentH = panelH - 28;

        listY = contentY + 44;
        listH = contentH - 44 - FOOTER_H - 14;

        String keep = search == null ? pendingQuery : search.getValue();
        search = new EditBox(Theme.textRenderer(), contentX, contentY + 22, contentW, 18, Component.literal(""));
        search.setValue(keep);
        scrollY = pendingScroll;
    }

    /**
     * Rebuilds the screen cleanly after a discrete setting change, carrying
     * over the section, expanded cards, query and scroll so nothing looks
     * stale and easing simply continues toward the new targets.
     */
    private void recreate() {
        JayverOverlayScreen next = new JayverOverlayScreen();
        next.section = this.section;
        next.expanded.addAll(this.expanded);
        next.pendingQuery = search == null ? pendingQuery : search.getValue();
        next.pendingScroll = scrollY;
        minecraft.gui.setScreen(next);
    }

    // ------------------------------------------------------------------
    // Rendering
    // ------------------------------------------------------------------

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        Theme.canvas(context, width, height, 0xA0);
        Theme.card(context, panelX, panelY, panelW, panelH, false);

        hits.clear();
        long now = System.currentTimeMillis();

        drawRail(context, mouseX, mouseY, now);

        switch (section) {
            case MODULES -> drawModules(context, mouseX, mouseY, delta, now);
            case HUD -> drawHudPane(context, mouseX, mouseY, now);
            case SETTINGS -> drawSettingsPane(context, mouseX, mouseY, now);
        }
    }

    /** Left nav rail: brand mark + the three sections with eased hover. */
    private void drawRail(GuiGraphicsExtractor context, int mouseX, int mouseY, long now) {
        // Brand.
        Theme.ui(context, "JAYVER", panelX + 12, panelY + 14, Theme.TEXT_PRIMARY);
        int dotX = panelX + 12 + Theme.uiWidth("JAYVER") + 6;
        context.fill(dotX, panelY + 16, dotX + 4, panelY + 20, Theme.ACCENT_LIVE);

        String[] labels = {"Modules", "HUD", "Settings"};
        Section[] sections = {Section.MODULES, Section.HUD, Section.SETTINGS};
        int y = panelY + 44;
        for (int i = 0; i < labels.length; i++) {
            int x = panelX + 8;
            int w = RAIL_W - 16;
            int h = 26;
            boolean active = section == sections[i];
            boolean hover = inside(mouseX, mouseY, x, y, w, h);
            float t = ease.progress("nav:" + labels[i], hover, now);
            int bg = Ease.lerpColor(Theme.GLASS_PANEL, Theme.GLASS_PANEL_HOVER, t);
            if (active || hover) {
                context.fill(x, y, x + w, y + h, active && !hover ? Theme.GLASS_PANEL_HOVER : bg);
            }
            if (active) {
                context.fill(x, y, x + 2, y + h, Theme.ACCENT_LIVE);
            }
            int textColor = active ? Theme.TEXT_PRIMARY
                    : Ease.lerpColor(Theme.TEXT_MUTED, Theme.TEXT_PRIMARY, t);
            Theme.ui(context, labels[i], x + 8, y + (h - 8) / 2, textColor);

            final Section target = sections[i];
            hits.add(new Hit(x, y, w, h, false, click -> {
                if (section != target) {
                    section = target;
                    scrollY = 0;
                    pendingScroll = 0;
                }
            }));
            y += h + 6;
        }

        // Rail footer hint.
        Theme.ui(context, "Right", panelX + 12, panelY + panelH - 34, Theme.TEXT_MUTED);
        Theme.ui(context, "Shift", panelX + 12, panelY + panelH - 24, Theme.TEXT_MUTED);
    }

    // ------------------------------------------------------------------
    // Modules section
    // ------------------------------------------------------------------

    private void drawModules(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta, long now) {
        String count = filtered().size() + " modules";
        Theme.ui(context, "MODULES", contentX, contentY + 2, Theme.TEXT_PRIMARY);
        Theme.ui(context, count, contentX + contentW - Theme.uiWidth(count), contentY + 2, Theme.TEXT_MUTED);

        search.extractRenderState(context, mouseX, mouseY, delta);

        context.enableScissor(contentX, listY, contentX + contentW, listY + listH);
        int y = listY - (int) scrollY;
        int contentHeight = 0;
        for (ClientModule module : filtered()) {
            boolean isOpen = expanded.contains(module.id());
            int cardHeight = CARD_H + (isOpen ? settingsOf(module).size() * SETTING_H : 0);
            if (y + cardHeight >= listY - 40 && y <= listY + listH + 40) {
                renderCard(context, module, contentX, y, contentW, cardHeight, isOpen, mouseX, mouseY, now);
            }
            y += cardHeight + 6;
            contentHeight += cardHeight + 6;
        }
        maxScroll = Math.max(0, contentHeight - listH);
        scrollY = Math.max(0, Math.min(scrollY, maxScroll));
        context.disableScissor();

        if (filtered().isEmpty()) {
            String empty = "No modules match";
            Theme.ui(context, empty, contentX + (contentW - Theme.uiWidth(empty)) / 2,
                    listY + 12, Theme.TEXT_MUTED);
        }

        drawFooter(context, mouseX, mouseY, now, "Right Shift toggles this panel");
    }

    private void renderCard(GuiGraphicsExtractor context, ClientModule module, int x, int y, int w, int cardTotal,
                            boolean isOpen, int mouseX, int mouseY, long now) {
        boolean hover = inside(mouseX, mouseY, x, y, w, CARD_H);
        JayverClientState state = JayverClient26Mod.state();
        boolean locked = state != null && state.fairPlay().isLocked(module.id());
        Theme.card(context, x, y, w, CARD_H, hover);

        Theme.ui(context, module.name(), x + 10, y + 9, Theme.TEXT_PRIMARY);
        String desc = module.description();
        int maxWidth = w - 100;
        while (desc.length() > 4 && Theme.uiWidth(desc) > maxWidth) {
            desc = desc.substring(0, desc.length() - 1);
        }
        if (!desc.equals(module.description())) {
            desc = desc + "…";
        }
        Theme.ui(context, desc, x + 10, y + 24, Theme.TEXT_MUTED);

        // Atomic Switch control.
        int toggleX = x + w - 56;
        int toggleY = y + 14;
        if (locked) {
            Theme.ui(context, "Locked", toggleX - 4, y + 18, Theme.TEXT_MUTED);
        } else {
            switchControl(context, "mod:" + module.id(), module.isEnabled(),
                    toggleX, toggleY, 36, 16, now);
        }

        // Chevron.
        Theme.ui(context, isOpen ? "▾" : "▸", x + w - 18, y + 18,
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
            hits.add(new Hit(toggleX - 4, toggleY - 6, 44, 28, true, cardAction));
        }
        hits.add(new Hit(x + w - 24, y + 4, 22, CARD_H - 8, true, click -> {
            if (!expanded.add(module.id())) {
                expanded.remove(module.id());
            }
        }));

        // Inline settings.
        int sy = y + CARD_H;
        if (isOpen) {
            for (ModuleSettings.Descriptor descriptor : settingsOf(module)) {
                renderSetting(context, module, descriptor, x, sy, w, mouseX, mouseY, now);
                sy += SETTING_H;
            }
        }
    }

    private void renderSetting(GuiGraphicsExtractor context, ClientModule module, ModuleSettings.Descriptor descriptor,
                               int x, int y, int w, int mouseX, int mouseY, long now) {
        Theme.card(context, x + 8, y, w - 16, SETTING_H - 4, false);
        Theme.ui(context, descriptor.key(), x + 14, y + 6, Theme.TEXT_MUTED);

        switch (descriptor.kind()) {
            case BOOLEAN -> {
                boolean value = module.settings().getBoolean(descriptor.key());
                int toggleX = x + w - 54;
                switchControl(context, "set:" + module.id() + ":" + descriptor.key(), value,
                        toggleX, y + 3, 36, 16, now);
                hits.add(new Hit(x + 8, y, w - 16, SETTING_H - 4, true, click -> {
                    module.settings().set(descriptor.key(),
                            !module.settings().getBoolean(descriptor.key()));
                    JayverClient26Mod.state().save();
                    recreate();
                }));
            }
            case INT, DOUBLE -> {
                double min = descriptor.min();
                double max = descriptor.max();
                double value = currentOf(module, descriptor.key());
                int trackX = x + 14 + Theme.uiWidth(descriptor.key()) + 8;
                int trackW = Math.max(30, x + w - 70 - trackX);
                int trackY = y + 15;
                sliderControl(context, "sld:" + module.id() + ":" + descriptor.key(),
                        value, min, max, trackX, trackY, trackW, now);

                String shown = descriptor.kind() == ModuleSettings.Kind.INT
                        ? Integer.toString((int) Math.round(value))
                        : String.format(Locale.ROOT, "%.2f", value);
                Theme.ui(context, shown, x + w - 62, y + 6, Theme.TEXT_PRIMARY);

                SliderDrag drag = new SliderDrag(module, descriptor.key(), trackX, trackW, min, max);
                hits.add(new Hit(trackX - 4, y, trackW + 8, SETTING_H - 4, true, click -> {
                    sliderDrag = drag;
                    applySliderAt(drag, click.x());
                }));
            }
            case STRING -> {
                List<String> choices = descriptor.choices();
                String value = module.settings().getString(descriptor.key());
                if (choices.isEmpty()) {
                    Theme.ui(context, value, x + w - 120, y + 6, Theme.TEXT_PRIMARY);
                } else if (choices.size() <= 4 && Theme.uiWidth(String.join(" ", choices)) + 30 <= w - 90) {
                    // Atomic ChoicePill: segmented options with eased selection.
                    choicePills(context, "cp:" + module.id() + ":" + descriptor.key(),
                            choices, value, x + w - 12, y + 3, mouseX, mouseY, now,
                            picked -> {
                                module.settings().set(descriptor.key(), picked);
                                JayverClient26Mod.state().save();
                                recreate();
                            });
                } else {
                    // Too many choices: click cycles.
                    int tw = Theme.uiWidth(value);
                    Theme.ui(context, value, x + w - 26 - tw, y + 6, Theme.TEXT_PRIMARY);
                    Theme.ui(context, "▸", x + w - 16, y + 6, Theme.TEXT_MUTED);
                    hits.add(new Hit(x + 8, y, w - 16, SETTING_H - 4, true, click -> {
                        int index = choices.indexOf(module.settings().getString(descriptor.key()));
                        module.settings().set(descriptor.key(), choices.get((index + 1) % choices.size()));
                        JayverClient26Mod.state().save();
                        recreate();
                    }));
                }
            }
        }
    }

    // ------------------------------------------------------------------
    // HUD section
    // ------------------------------------------------------------------

    private void drawHudPane(GuiGraphicsExtractor context, int mouseX, int mouseY, long now) {
        JayverClientState state = JayverClient26Mod.state();
        Theme.ui(context, "HUD", contentX, contentY + 2, Theme.TEXT_PRIMARY);
        String hint = "widget visibility";
        Theme.ui(context, hint, contentX + contentW - Theme.uiWidth(hint), contentY + 2, Theme.TEXT_MUTED);

        if (state == null) {
            drawFooter(context, mouseX, mouseY, now, "");
            return;
        }

        context.enableScissor(contentX, listY, contentX + contentW, listY + listH);
        int y = listY - (int) scrollY;
        int contentHeight = 0;
        for (HudWidget widget : state.hud().all()) {
            if (y + ROW_H >= listY - 40 && y <= listY + listH + 40) {
                boolean hover = inside(mouseX, mouseY, contentX, y, contentW, ROW_H - 4);
                Theme.pill(context, contentX, y, contentW, ROW_H - 4, hover);
                Theme.ui(context, widget.label(), contentX + 10, y + 6, Theme.TEXT_PRIMARY);
                String pct = Math.round(widget.scale() * 100) + "%";
                Theme.ui(context, pct, contentX + 150, y + 6, Theme.TEXT_MUTED);

                int toggleX = contentX + contentW - 48;
                switchControl(context, "hud:" + widget.id(), widget.isVisible(),
                        toggleX, y + 5, 36, 16, now);
                final HudWidget target = widget;
                hits.add(new Hit(contentX, y, contentW, ROW_H - 4, true, click -> {
                    target.setVisible(!target.isVisible());
                    JayverClient26Mod.state().save();
                }));
            }
            y += ROW_H;
            contentHeight += ROW_H;
        }
        maxScroll = Math.max(0, contentHeight - listH);
        scrollY = Math.max(0, Math.min(scrollY, maxScroll));
        context.disableScissor();

        drawFooter(context, mouseX, mouseY, now, "layout edits open in the HUD Editor");
        // Open Editor sits left of Done.
        int footerY = panelY + panelH - FOOTER_H - 10;
        int half = (contentW - 8) / 2;
        button(context, "Open Editor", contentX, footerY, half, FOOTER_H, false, mouseX, mouseY,
                click -> minecraft.gui.setScreen(new JayverHudEditorScreen(this)));
    }

    // ------------------------------------------------------------------
    // Settings section
    // ------------------------------------------------------------------

    private void drawSettingsPane(GuiGraphicsExtractor context, int mouseX, int mouseY, long now) {
        JayverClientState state = JayverClient26Mod.state();
        Theme.ui(context, "SETTINGS", contentX, contentY + 2, Theme.TEXT_PRIMARY);
        String hint = "client preferences";
        Theme.ui(context, hint, contentX + contentW - Theme.uiWidth(hint), contentY + 2, Theme.TEXT_MUTED);

        if (state == null) {
            drawFooter(context, mouseX, mouseY, now, "");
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
                cfg.hudStyle == dev.jayver.client.core.config.JayverConfig.HudStyle.PILL,
                cfg.showFpsLow,
                cfg.showCoordsBiome,
                cfg.clock24h,
                cfg.dynamicFpsLimiter,
                cfg.disableTerrainFog,
                cfg.reduceRainParticles,
                cfg.disableEntityShadows
        };
        int rowStep = 24;
        for (int i = 0; i < labels.length; i++) {
            int x = contentX;
            int y = contentY + 26 + i * rowStep;
            int rowH = rowStep - 3;
            boolean hover = inside(mouseX, mouseY, x, y, contentW, rowH);
            Theme.pill(context, x, y, contentW, rowH, hover);
            Theme.ui(context, labels[i], x + 10, y + (rowH - 8) / 2, Theme.TEXT_PRIMARY);
            int toggleX = x + contentW - 46;
            switchControl(context, "pref:" + i, values[i], toggleX, y + (rowH - 14) / 2, 34, 14, now);
            final int idx = i;
            hits.add(new Hit(x, y, contentW, rowH, false, click -> {
                JayverClientState s = JayverClient26Mod.state();
                if (s == null) {
                    return;
                }
                var c = s.config().client;
                switch (idx) {
                    case 0 -> c.customTitleScreen = !c.customTitleScreen;
                    case 1 -> c.titleBackgroundBlur = !c.titleBackgroundBlur;
                    case 2 -> c.customSplashScreen = !c.customSplashScreen;
                    case 3 -> c.hudStyle = c.hudStyle == dev.jayver.client.core.config.JayverConfig.HudStyle.PILL
                            ? dev.jayver.client.core.config.JayverConfig.HudStyle.NATIVE
                            : dev.jayver.client.core.config.JayverConfig.HudStyle.PILL;
                    case 4 -> c.showFpsLow = !c.showFpsLow;
                    case 5 -> c.showCoordsBiome = !c.showCoordsBiome;
                    case 6 -> c.clock24h = !c.clock24h;
                    case 7 -> c.dynamicFpsLimiter = !c.dynamicFpsLimiter;
                    case 8 -> c.disableTerrainFog = !c.disableTerrainFog;
                    case 9 -> c.reduceRainParticles = !c.reduceRainParticles;
                    case 10 -> c.disableEntityShadows = !c.disableEntityShadows;
                }
                s.save();
                recreate();
            }));
        }

        drawFooter(context, mouseX, mouseY, now, "changes save instantly");
    }

    // ------------------------------------------------------------------
    // Atomic controls (smoked glass + cubic-bezier easing)
    // ------------------------------------------------------------------

    /** Switch: track + knob, both easing toward the on/off state. */
    private void switchControl(GuiGraphicsExtractor context, String key, boolean on,
                               int x, int y, int w, int h, long now) {
        float t = ease.progress(key, on, now);
        int track = Ease.lerpColor(Theme.PILL_TRACK, 0x5934D399, t);
        context.fill(x, y, x + w, y + h, track);
        context.fill(x, y, x + w, y + 1, Theme.GLASS_BORDER);
        context.fill(x, y + h - 1, x + w, y + h, Theme.GLASS_BORDER);
        context.fill(x, y, x + 1, y + h, Theme.GLASS_BORDER);
        context.fill(x + w - 1, y, x + w, y + h, Theme.GLASS_BORDER);
        int travel = w - 12 - 2;
        int knobX = x + 2 + Math.round(travel * t);
        int knob = Ease.lerpColor(Theme.TEXT_MUTED, Theme.ACCENT_LIVE, t);
        context.fill(knobX, y + 2, knobX + 10, y + h - 2, knob);
    }

    /** Slider: track + fill + accent knob, following the value directly. */
    private void sliderControl(GuiGraphicsExtractor context, String key, double value,
                               double min, double max, int trackX, int trackY, int trackW, long now) {
        double frac = max > min ? (value - min) / (max - min) : 0;
        frac = Math.max(0, Math.min(1, frac));
        context.fill(trackX, trackY, trackX + trackW, trackY + 3, Theme.PILL_TRACK);
        int fillW = (int) Math.round(trackW * frac);
        context.fill(trackX, trackY, trackX + fillW, trackY + 3, Theme.TEXT_PRIMARY);
        context.fill(trackX + Math.max(0, fillW - 1), trackY - 2, trackX + Math.max(0, fillW) + 1,
                trackY + 5, Theme.ACCENT_LIVE);
    }

    /** ChoicePill: segmented options, selected segment eased in. */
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
            int bg = Ease.lerpColor(hover ? Theme.GLASS_PANEL_HOVER : Theme.GLASS_PANEL,
                    0x5934D399, t);
            context.fill(x, y, x + segW, y + 16, bg);
            context.fill(x, y, x + segW, y + 1, Theme.GLASS_BORDER);
            context.fill(x, y + 15, x + segW, y + 16, Theme.GLASS_BORDER);
            context.fill(x, y, x + 1, y + 16, Theme.GLASS_BORDER);
            context.fill(x + segW - 1, y, x + segW, y + 16, Theme.GLASS_BORDER);
            String label = choice;
            int lw = Theme.uiWidth(label);
            if (lw > segW - 8) {
                label = Theme.textRenderer().plainSubstrByWidth(label, segW - 8);
                lw = Theme.uiWidth(label);
            }
            int textColor = Ease.lerpColor(Theme.TEXT_MUTED, Theme.TEXT_PRIMARY, Math.max(t, hover ? 1f : 0f));
            Theme.ui(context, label, x + (segW - lw) / 2, y + 4, textColor);
            final String pick = choice;
            hits.add(new Hit(x, y, segW, 16, true, click -> onPick.accept(pick)));
            x += segW + gap;
        }
    }

    // ------------------------------------------------------------------
    // Shared chrome
    // ------------------------------------------------------------------

    private void drawFooter(GuiGraphicsExtractor context, int mouseX, int mouseY, long now, String hint) {
        int footerY = panelY + panelH - FOOTER_H - 10;
        int half = (contentW - 8) / 2;
        int doneX = section == Section.HUD ? contentX + half + 8 : contentX;
        int doneW = section == Section.HUD ? half : contentW;
        button(context, "Done", doneX, footerY, doneW, FOOTER_H, false, mouseX, mouseY,
                click -> onClose());
        if (!hint.isEmpty()) {
            int hx = contentX;
            int hy = panelY + panelH - 11;
            Theme.ui(context, hint, hx, hy, Theme.TEXT_MUTED);
        }
    }

    private void button(GuiGraphicsExtractor context, String label, int x, int y, int w, int h, boolean inList,
                        int mouseX, int mouseY, Consumer<MouseButtonEvent> action) {
        boolean hover = inside(mouseX, mouseY, x, y, w, h);
        Theme.pill(context, x, y, w, h, hover);
        int tw = Theme.uiWidth(label);
        Theme.ui(context, label, x + (w - tw) / 2, y + (h - 8) / 2,
                hover ? Theme.TEXT_PRIMARY : Theme.TEXT_MUTED);
        hits.add(new Hit(x, y, w, h, inList, action));
    }

    // ------------------------------------------------------------------
    // Input
    // ------------------------------------------------------------------

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (search.mouseClicked(event, doubleClick)) {
            return true;
        }
        // SDL3: cards, toggles and sliders answer to LMB only.
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return super.mouseClicked(event, doubleClick);
        }
        boolean overList = (section == Section.MODULES || section == Section.HUD)
                && inside(event.x(), event.y(), contentX, listY, contentW, listH);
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
            recreate();
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double amountX, double amountY) {
        if ((section == Section.MODULES || section == Section.HUD)
                && inside(mouseX, mouseY, contentX, listY, contentW, listH)) {
            scrollY = Math.max(0, Math.min(scrollY - amountY * 24, maxScroll));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, amountX, amountY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (search.isFocused() && search.keyPressed(event)) {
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
        if (search.isFocused() && search.charTyped(event)) {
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
