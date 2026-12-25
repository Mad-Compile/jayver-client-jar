package dev.jayver.client.fabric26.screen;

import com.mojang.blaze3d.platform.InputConstants;
import dev.jayver.client.core.config.JayverConfig;
import dev.jayver.client.core.hud.HudWidget;
import dev.jayver.client.core.keybinds.BindMode;
import dev.jayver.client.core.keybinds.Keybind;
import dev.jayver.client.core.keybinds.KeybindManager;
import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleCategory;
import dev.jayver.client.core.modules.ModuleSettings;
import dev.jayver.client.fabric26.InputCodeMapper;
import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import dev.jayver.client.fabric26.JayverKeybinds;
import dev.jayver.client.fabric26.Theme;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Authentic Dark Minecraft-Native Jayver overlay (MC 26.3).
 * Features beveled slate frames, recessed scissored list well, native
 * borderless {@link EditBox} search bar (full SDL3 text input, cursor,
 * selection, Ctrl+A/C/X/V, Backspace, Delete, and IME), zero-overlap layout,
 * full word-wrapped descriptions, clear [Options] drawers, inline/tab keybind
 * capture (keyboard + mouse incl. M4/M5), conflict badges, color swatches,
 * and pooled hit regions.
 */
public final class JayverOverlayScreen extends Screen {

    private static final int MAX_PANEL_W = 780;
    private static final int MAX_PANEL_H = 470;
    private static final int RAIL_W = 116;
    private static final int FOOTER_H = 22;
    private static final int SETTING_H = 22;
    private static final int CARD_GAP = 6;

    private static final Component SEARCH_TITLE = Component.literal("Search modules");
    private static final Component SEARCH_HINT =
            Component.literal("Search modules...").withStyle(Style.EMPTY.withColor(Theme.MC_TEXT_SUBTLE));

    private static final int[] COLOR_SWATCHES = {
            0xFFFFFFFF, 0xFF4ADE80, 0xFF38BDF8, 0xFFFBBF24,
            0xFFF87171, 0xFFFF5555, 0xFFA78BFA, 0xFFFB923C
    };

    private enum Section { MODULES, HUD, KEYBINDS, SETTINGS }

    private Section section = Section.MODULES;
    private ModuleCategory filterCategory; // null = All
    private final Set<String> expanded = new HashSet<>();
    private EditBox searchBox;
    private String searchQuery = "";
    private String capturingBindId;
    private boolean resetConfirmArmed;
    private long resetArmUntilMs;

    // Pooled mutable hit slots to avoid per-frame Hit record allocations.
    private final List<HitSlot> hitPool = new ArrayList<>(64);
    private int hitCount;
    private String hoverTooltip;

    // Geometry.
    private int panelX, panelY, panelW, panelH;
    private int contentX, contentY, contentW;
    private int searchX, searchY, searchW, searchH;
    private int wellX, wellY, wellW, wellH;
    private int footerY;
    private double scrollY, maxScroll;
    private SliderDrag sliderDrag;

    public JayverOverlayScreen() {
        super(Component.literal("Jayver Client"));
    }

    private static final class HitSlot {
        int x, y, w, h;
        boolean inWell;
        Consumer<MouseButtonEvent> action;

        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private void addHit(int x, int y, int w, int h, boolean inWell, Consumer<MouseButtonEvent> action) {
        HitSlot slot;
        if (hitCount < hitPool.size()) {
            slot = hitPool.get(hitCount);
        } else {
            slot = new HitSlot();
            hitPool.add(slot);
        }
        slot.x = x;
        slot.y = y;
        slot.w = w;
        slot.h = h;
        slot.inWell = inWell;
        slot.action = action;
        hitCount++;
    }

    private record SliderDrag(ClientModule module, String key, int trackX, int trackW, double min, double max) {
    }

    private boolean isSearchFocused() {
        return searchBox != null && searchBox.isFocused();
    }

    private void setSearchFocused(boolean focused) {
        if (searchBox == null) {
            return;
        }
        boolean want = focused && section == Section.MODULES;
        if (searchBox.isFocused() != want) {
            searchBox.setFocused(want);
        }
        if (want) {
            setFocused(searchBox);
            capturingBindId = null;
        } else if (getFocused() == searchBox) {
            setFocused(null);
        }
    }

    @Override
    protected void init() {
        panelW = Math.min(MAX_PANEL_W, Math.max(260, width - 16));
        panelH = Math.min(MAX_PANEL_H, Math.max(150, height - 16));
        panelX = (width - panelW) / 2;
        panelY = (height - panelH) / 2;

        contentX = panelX + RAIL_W + 10;
        contentY = panelY + 10;
        contentW = panelW - RAIL_W - 20;

        footerY = panelY + panelH - FOOTER_H - 9;

        computeHeaderAndWell();
        String previousQuery = searchBox != null ? searchBox.getValue() : searchQuery;
        boolean wasFocused = searchBox != null && searchBox.isFocused() && section == Section.MODULES;

        searchBox = new EditBox(font, searchX + 6, searchY + 5,
                Math.max(20, searchW - (previousQuery.isEmpty() ? 12 : 24)), 10, SEARCH_TITLE);
        searchBox.setBordered(false);
        searchBox.setMaxLength(64);
        searchBox.setTextColor(Theme.MC_TEXT);
        searchBox.setTextColorUneditable(Theme.MC_TEXT_SUBTLE);
        searchBox.setTextShadow(true);
        searchBox.setHint(SEARCH_HINT);
        searchBox.setValue(previousQuery);
        searchBox.setResponder(q -> {
            searchQuery = q;
            scrollY = 0;
        });
        searchBox.setVisible(section == Section.MODULES);
        addWidget(searchBox);
        if (wasFocused) {
            setSearchFocused(true);
        }
    }

    private void computeHeaderAndWell() {
        searchX = contentX;
        searchY = contentY + 16;
        searchW = contentW;
        searchH = 18;
        if (section == Section.MODULES) {
            int catRows = countCategoryRows();
            wellX = contentX;
            wellY = searchY + searchH + 5 + catRows * 20 + 3;
            wellW = contentW;
            wellH = Math.max(40, footerY - 8 - wellY);
        } else if (section == Section.KEYBINDS) {
            // Two-line header: title + muted hint sub-line beneath it so zero overlap at any width.
            wellX = contentX;
            wellY = contentY + 26;
            wellW = contentW;
            wellH = Math.max(40, footerY - 8 - wellY);
        } else {
            wellX = contentX;
            wellY = contentY + 18;
            wellW = contentW;
            wellH = Math.max(40, footerY - 8 - wellY);
        }
    }

    private int countCategoryRows() {
        int rows = 1;
        int cx = contentX + Theme.mcWidth("All") + 16;
        for (ModuleCategory cat : ModuleCategory.values()) {
            int pw = Theme.mcWidth(cat.label()) + 12;
            if (cx > contentX && cx + pw > contentX + contentW) {
                cx = contentX;
                rows++;
            }
            cx += pw + 4;
        }
        return rows;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
        hitCount = 0;
        hoverTooltip = null;
        if (resetConfirmArmed && System.currentTimeMillis() > resetArmUntilMs) {
            resetConfirmArmed = false;
        }
        computeHeaderAndWell();

        // Subtle dark scrim behind beveled panel.
        ctx.fill(0, 0, width, height, 0xAA07080B);
        Theme.bevelPanel(ctx, panelX, panelY, panelW, panelH, Theme.MC_BODY);

        drawRail(ctx, mouseX, mouseY);

        switch (section) {
            case MODULES -> drawModules(ctx, mouseX, mouseY, delta);
            case HUD -> drawHudPane(ctx, mouseX, mouseY);
            case KEYBINDS -> drawKeybindsPane(ctx, mouseX, mouseY);
            case SETTINGS -> drawSettingsPane(ctx, mouseX, mouseY);
        }

        drawFooter(ctx, mouseX, mouseY);

        if (hoverTooltip != null && !hoverTooltip.isEmpty()) {
            drawTooltip(ctx, hoverTooltip, mouseX, mouseY);
        }
    }

    // ------------------------------------------------------------------
    // Left navigation rail
    // ------------------------------------------------------------------

    private void drawRail(GuiGraphicsExtractor ctx, int mouseX, int mouseY) {
        int rx = panelX + 2;
        int ry = panelY + 2;
        int rw = RAIL_W - 2;
        ctx.fill(rx, ry, rx + rw, panelY + panelH - 2, Theme.MC_WELL);
        ctx.fill(rx + rw, ry, rx + rw + 1, panelY + panelH - 2, Theme.MC_OUTER_BORDER);

        Theme.mcText(ctx, "JAYVER CLIENT", rx + 8, ry + 10, Theme.MC_TEXT);
        int dotX = Math.min(rx + rw - 8, rx + 8 + Theme.mcWidth("JAYVER CLIENT") + 4);
        ctx.fill(dotX, ry + 12, dotX + 3, ry + 15, Theme.MC_ACCENT);

        String[] labels = {"Modules", "HUD", "Keybinds", "Settings"};
        Section[] sections = {Section.MODULES, Section.HUD, Section.KEYBINDS, Section.SETTINGS};
        int y = ry + 32;
        for (int i = 0; i < labels.length; i++) {
            int bx = rx + 6;
            int bw = rw - 12;
            int bh = 22;
            boolean active = section == sections[i];
            boolean hover = inside(mouseX, mouseY, bx, y, bw, bh);
            Theme.bevelSlot(ctx, bx, y, bw, bh, hover, active);
            Theme.mcText(ctx, labels[i], bx + 9, y + 7,
                    active ? Theme.MC_TEXT : (hover ? Theme.MC_TEXT : Theme.MC_TEXT_LORE));

            final Section target = sections[i];
            addHit(bx, y, bw, bh, false, c -> {
                if (section != target) {
                    section = target;
                    scrollY = 0;
                    capturingBindId = null;
                    setSearchFocused(false);
                    if (searchBox != null) {
                        searchBox.setVisible(target == Section.MODULES);
                    }
                }
            });
            y += bh + 4;
        }

        // Current menu keybind indicator at rail bottom.
        JayverClientState state = JayverClient26Mod.state();
        String bindLabel = state == null ? "R-Shift" : state.keybinds().get(KeybindManager.GLOBAL_MENU).displayName();
        Theme.mcText(ctx, "Menu:", rx + 10, panelY + panelH - 26, Theme.MC_TEXT_SUBTLE);
        Theme.mcText(ctx, bindLabel, rx + 10, panelY + panelH - 15, Theme.MC_ACCENT);
    }

    // ------------------------------------------------------------------
    // Modules section
    // ------------------------------------------------------------------

    private void drawModules(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
        List<ClientModule> modules = filteredModules();
        Theme.mcText(ctx, "MODULES", contentX, contentY + 2, Theme.MC_TEXT);
        String countText = modules.size() + " shown";
        Theme.mcText(ctx, countText, contentX + contentW - Theme.mcWidth(countText), contentY + 2, Theme.MC_TEXT_SUBTLE);

        // Unified dark-MC search box (strictly above wellY).
        drawSearchBar(ctx, mouseX, mouseY, delta);

        // Category filter bar (wraps cleanly on narrow widths / high GUI scales).
        int catY = searchY + searchH + 5;
        int cx = contentX;
        int allW = Theme.mcWidth("All") + 12;
        cx = drawCategoryPill(ctx, "All", null, cx, catY, mouseX, mouseY);
        for (ModuleCategory cat : ModuleCategory.values()) {
            int pw = Theme.mcWidth(cat.label()) + 12;
            if (cx > contentX && cx + pw > contentX + contentW) {
                cx = contentX;
                catY += 20;
            }
            cx = drawCategoryPill(ctx, cat.label(), cat, cx, catY, mouseX, mouseY);
        }

        // Recessed scissored list well.
        Theme.bevelWell(ctx, wellX, wellY, wellW, wellH, false);
        ctx.enableScissor(wellX + 2, wellY + 2, wellX + wellW - 2, wellY + wellH - 2);

        if (filterCategory == ModuleCategory.HUD) {
            drawHudCardsInWell(ctx, mouseX, mouseY);
        } else {
            int pad = 6;
            int innerW = wellW - pad * 2 - 4;
            int cols = innerW >= 420 ? 2 : 1;
            int cardW = cols == 2 ? (innerW - CARD_GAP) / 2 : innerW;

            int y = wellY + pad - (int) scrollY;
            int totalH = pad;

            for (int i = 0; i < modules.size(); i += cols) {
                ClientModule left = modules.get(i);
                ClientModule right = (cols == 2 && i + 1 < modules.size()) ? modules.get(i + 1) : null;
                int lh = measureCardHeight(left, cardW);
                int rh = right == null ? 0 : measureCardHeight(right, cardW);
                int rowH = Math.max(lh, rh);

                if (y + rowH >= wellY - 20 && y <= wellY + wellH + 20) {
                    renderModuleCard(ctx, left, wellX + pad, y, cardW, mouseX, mouseY);
                    if (right != null) {
                        renderModuleCard(ctx, right, wellX + pad + cardW + CARD_GAP, y, cardW, mouseX, mouseY);
                    }
                }
                y += rowH + CARD_GAP;
                totalH += rowH + CARD_GAP;
            }
            if (modules.isEmpty()) {
                String msg = "No modules match your filter.";
                Theme.mcText(ctx, msg, wellX + (wellW - Theme.mcWidth(msg)) / 2, wellY + 18, Theme.MC_TEXT_SUBTLE);
            }
            maxScroll = Math.max(0, totalH + pad - wellH);
            scrollY = Math.max(0, Math.min(scrollY, maxScroll));
        }

        ctx.disableScissor();
        drawScrollbar(ctx);
    }

    private void drawSearchBar(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
        boolean focused = isSearchFocused();
        Theme.bevelWell(ctx, searchX, searchY, searchW, searchH, focused);
        if (searchBox != null) {
            searchBox.setX(searchX + 6);
            searchBox.setY(searchY + 5);
            searchBox.setWidth(Math.max(20, searchW - (searchQuery.isEmpty() ? 12 : 24)));
            searchBox.setVisible(true);
            searchBox.extractWidgetRenderState(ctx, mouseX, mouseY, delta);
        }
        if (!searchQuery.isEmpty()) {
            int clearX = searchX + searchW - 16;
            boolean ch = inside(mouseX, mouseY, clearX, searchY, 15, searchH);
            Theme.mcText(ctx, "\u00d7", clearX + 4, searchY + 5, ch ? Theme.MC_TEXT : Theme.MC_TEXT_LORE);
        }
    }

    private int drawCategoryPill(GuiGraphicsExtractor ctx, String label, ModuleCategory cat,
                                 int x, int y, int mouseX, int mouseY) {
        int w = Theme.mcWidth(label) + 12;
        int h = 17;
        boolean active = filterCategory == cat;
        boolean hover = inside(mouseX, mouseY, x, y, w, h);
        Theme.bevelSlot(ctx, x, y, w, h, hover, active);
        Theme.mcText(ctx, label, x + 6, y + 5, active ? Theme.MC_TEXT : (hover ? Theme.MC_TEXT : Theme.MC_TEXT_LORE));
        addHit(x, y, w, h, false, c -> {
            filterCategory = cat;
            scrollY = 0;
        });
        return x + w + 4;
    }

    private int measureCardHeight(ClientModule module, int cardW) {
        List<String> lines = wrapText(module.description(), Math.max(40, cardW - 16), 2);
        int headerH = 22 + lines.size() * 10 + 18; // title + wrapped lore + action bar
        if (!expanded.contains(module.id())) {
            return headerH;
        }
        int settingsCount = module.settings().descriptors().size() + 1; // +1 for inline Keybind row
        return headerH + 4 + settingsCount * SETTING_H + 4;
    }

    private void renderModuleCard(GuiGraphicsExtractor ctx, ClientModule module, int x, int y, int w,
                                  int mouseX, int mouseY) {
        JayverClientState state = JayverClient26Mod.state();
        boolean locked = state != null && state.fairPlay().isLocked(module.id());
        boolean open = expanded.contains(module.id());
        List<String> descLines = wrapText(module.description(), Math.max(40, w - 16), 2);
        boolean overflowed = isOverflowing(module.description(), Math.max(40, w - 16), 2);
        int headerH = 22 + descLines.size() * 10 + 18;
        int totalH = measureCardHeight(module, w);

        boolean hoverHeader = inside(mouseX, mouseY, x, y, w, headerH);
        Theme.bevelSlot(ctx, x, y, w, totalH, hoverHeader, module.isEnabled() && !locked);

        // Title + toggle switch.
        Theme.mcText(ctx, module.name(), x + 8, y + 7, locked ? Theme.MC_TEXT_SUBTLE : Theme.MC_TEXT);

        int toggleW = 30;
        int toggleH = 13;
        int toggleX = x + w - toggleW - 8;
        int toggleY = y + 5;
        if (locked) {
            String badge = "Disabled by Server";
            int bw = Theme.mcWidth(badge);
            Theme.mcText(ctx, badge, x + w - bw - 8, y + 7, Theme.MC_WARN);
        } else {
            drawSwitch(ctx, toggleX, toggleY, toggleW, toggleH, module.isEnabled());
            addHit(toggleX - 2, toggleY - 2, toggleW + 4, toggleH + 4, true, c -> {
                JayverClientState s = JayverClient26Mod.state();
                if (s != null) {
                    module.toggle();
                    s.save();
                }
            });
        }

        // Wrapped lore (up to 2 full lines).
        int ly = y + 20;
        for (String line : descLines) {
            Theme.mcText(ctx, line, x + 8, ly, Theme.MC_TEXT_LORE);
            ly += 10;
        }
        if (overflowed && hoverHeader) {
            hoverTooltip = module.description();
        }

        // Bottom control row: [Options ▾] + quick keybind badge.
        int barY = y + headerH - 18;
        String optLabel = open ? "Options \u25be" : "Options \u25b8";
        int optW = Theme.mcWidth(optLabel) + 10;
        boolean optHover = inside(mouseX, mouseY, x + 8, barY, optW, 13);
        Theme.bevelSlot(ctx, x + 8, barY, optW, 13, optHover, open);
        Theme.mcText(ctx, optLabel, x + 13, barY + 3, optHover || open ? Theme.MC_TEXT : Theme.MC_TEXT_LORE);
        addHit(x + 8, barY, optW, 13, true, c -> {
            if (!expanded.add(module.id())) {
                expanded.remove(module.id());
            }
        });

        if (state != null) {
            String bindId = KeybindManager.moduleBindId(module.id());
            boolean capturing = bindId.equals(capturingBindId);
            Keybind bind = state.keybinds().get(bindId);
            String bindTxt = capturing ? "> Press Key <" : bind.displayName();
            boolean conflict = !capturing && !state.keybinds().conflictsFor(bindId).isEmpty();
            int bw = Theme.mcWidth(bindTxt) + 10;
            int bx = x + w - bw - 8;
            boolean bh = inside(mouseX, mouseY, bx, barY, bw, 13);
            Theme.bevelPanel(ctx, bx, barY, bw, 13,
                    capturing ? 0xFF4A3A12 : (bh ? Theme.MC_SLOT_HOVER : Theme.MC_WELL));
            Theme.mcText(ctx, bindTxt, bx + 5, barY + 3,
                    capturing ? Theme.MC_WARN : (conflict ? Theme.MC_WARN : Theme.MC_TEXT_SUBTLE));
            addHit(bx, barY, bw, 13, true, c -> {
                setSearchFocused(false);
                capturingBindId = capturing ? null : bindId;
            });
        }

        // Inline expandable settings drawer.
        if (open) {
            int sy = y + headerH + 2;
            ctx.fill(x + 6, sy - 2, x + w - 6, sy - 1, Theme.MC_OUTER_BORDER);
            for (ModuleSettings.Descriptor desc : module.settings().descriptors().values()) {
                renderSettingRow(ctx, module, desc, x + 6, sy, w - 12, mouseX, mouseY);
                sy += SETTING_H;
            }
            if (state != null) {
                renderInlineKeybindRow(ctx, state, KeybindManager.moduleBindId(module.id()), x + 6, sy, w - 12, mouseX, mouseY);
            }
        }
    }

    private void renderSettingRow(GuiGraphicsExtractor ctx, ClientModule module, ModuleSettings.Descriptor desc,
                                  int x, int y, int w, int mouseX, int mouseY) {
        String label = prettyKey(desc.key());
        Theme.mcText(ctx, label, x + 4, y + 6, Theme.MC_TEXT_LORE);

        switch (desc.kind()) {
            case BOOLEAN -> {
                boolean val = module.settings().getBoolean(desc.key());
                int tx = x + w - 34;
                drawSwitch(ctx, tx, y + 4, 30, 13, val);
                addHit(x, y, w, SETTING_H, true, c -> {
                    module.settings().set(desc.key(), !module.settings().getBoolean(desc.key()));
                    JayverClient26Mod.state().save();
                });
            }
            case INT, DOUBLE -> {
                double min = desc.min();
                double max = desc.max();
                double val = desc.kind() == ModuleSettings.Kind.INT
                        ? module.settings().getInt(desc.key())
                        : module.settings().getDouble(desc.key());
                String shown = desc.kind() == ModuleSettings.Kind.INT
                        ? Integer.toString((int) Math.round(val))
                        : String.format(Locale.ROOT, "%.2f", val);
                int valW = Theme.mcWidth(shown);
                int labelEnd = x + 6 + Theme.mcWidth(label) + 6;
                int trackW = Math.max(40, Math.min(110, x + w - valW - 10 - labelEnd));
                int trackX = x + w - valW - 10 - trackW;
                int trackY = y + 9;
                drawSlider(ctx, trackX, trackY, trackW, val, min, max);
                Theme.mcText(ctx, shown, x + w - valW - 4, y + 6, Theme.MC_TEXT);

                SliderDrag drag = new SliderDrag(module, desc.key(), trackX, trackW, min, max);
                addHit(trackX - 4, y + 2, trackW + 8, SETTING_H - 4, true, c -> {
                    sliderDrag = drag;
                    applySliderAt(drag, c.x());
                });
            }
            case COLOR -> {
                int current = module.settings().getColor(desc.key());
                int sw = 11;
                int sx = x + w - (COLOR_SWATCHES.length * (sw + 2)) - 2;
                for (int swatch : COLOR_SWATCHES) {
                    boolean active = (swatch & 0xFFFFFF) == (current & 0xFFFFFF);
                    ctx.fill(sx - 1, y + 4, sx + sw + 1, y + 17, active ? Theme.MC_TEXT : Theme.MC_OUTER_BORDER);
                    ctx.fill(sx, y + 5, sx + sw, y + 16, swatch);
                    final int pick = swatch;
                    addHit(sx - 1, y + 4, sw + 2, 13, true, c -> {
                        module.settings().set(desc.key(), pick);
                        JayverClient26Mod.state().save();
                    });
                    sx += sw + 2;
                }
            }
            case STRING -> {
                List<String> choices = desc.choices();
                String val = module.settings().getString(desc.key());
                if (choices.isEmpty()) {
                    Theme.mcText(ctx, val, x + w - Theme.mcWidth(val) - 4, y + 6, Theme.MC_TEXT);
                } else {
                    String txt = val + " \u25b8";
                    int bw = Theme.mcWidth(txt) + 10;
                    int bx = x + w - bw - 4;
                    boolean bh = inside(mouseX, mouseY, bx, y + 3, bw, 15);
                    Theme.bevelSlot(ctx, bx, y + 3, bw, 15, bh, false);
                    Theme.mcText(ctx, txt, bx + 5, y + 7, Theme.MC_TEXT);
                    addHit(bx, y + 3, bw, 15, true, c -> {
                        int idx = choices.indexOf(module.settings().getString(desc.key()));
                        module.settings().set(desc.key(), choices.get((idx + 1) % choices.size()));
                        JayverClient26Mod.state().save();
                    });
                }
            }
        }
    }

    private void renderInlineKeybindRow(GuiGraphicsExtractor ctx, JayverClientState state, String bindId,
                                        int x, int y, int w, int mouseX, int mouseY) {
        Theme.mcText(ctx, "Keybind", x + 4, y + 6, Theme.MC_TEXT_LORE);
        Keybind bind = state.keybinds().get(bindId);
        boolean capturing = bindId.equals(capturingBindId);
        String modeTxt = bind.mode().name();
        int modeW = Theme.mcWidth(modeTxt) + 8;
        String keyTxt = capturing ? "> Press Key <" : bind.displayName();
        int keyW = Math.max(54, Theme.mcWidth(keyTxt) + 10);

        int keyX = x + w - keyW - 4;
        int modeX = keyX - modeW - 4;

        boolean mh = inside(mouseX, mouseY, modeX, y + 3, modeW, 15);
        Theme.bevelSlot(ctx, modeX, y + 3, modeW, 15, mh, bind.mode() == BindMode.HOLD);
        Theme.mcText(ctx, modeTxt, modeX + 4, y + 7, Theme.MC_TEXT);
        addHit(modeX, y + 3, modeW, 15, true, c -> {
            BindMode next = bind.mode() == BindMode.TOGGLE ? BindMode.HOLD : BindMode.TOGGLE;
            state.keybinds().setMode(bindId, next);
            JayverKeybinds.syncFromManager(state.keybinds());
            state.save();
        });

        boolean kh = inside(mouseX, mouseY, keyX, y + 3, keyW, 15);
        Theme.bevelPanel(ctx, keyX, y + 3, keyW, 15,
                capturing ? 0xFF4A3A12 : (kh ? Theme.MC_SLOT_HOVER : Theme.MC_SLOT));
        Theme.mcText(ctx, keyTxt, keyX + (keyW - Theme.mcWidth(keyTxt)) / 2, y + 7,
                capturing ? Theme.MC_WARN : Theme.MC_TEXT);
        addHit(keyX, y + 3, keyW, 15, true, c -> {
            setSearchFocused(false);
            capturingBindId = capturing ? null : bindId;
        });
    }

    // ------------------------------------------------------------------
    // HUD pane
    // ------------------------------------------------------------------

    private void drawHudPane(GuiGraphicsExtractor ctx, int mouseX, int mouseY) {
        Theme.mcText(ctx, "HUD WIDGETS", contentX, contentY + 2, Theme.MC_TEXT);
        if (contentW >= Theme.mcWidth("HUD WIDGETS") + Theme.mcWidth("drag positions in HUD Editor") + 16) {
            Theme.mcText(ctx, "drag positions in HUD Editor", contentX + contentW - Theme.mcWidth("drag positions in HUD Editor"), contentY + 2, Theme.MC_TEXT_SUBTLE);
        }

        Theme.bevelWell(ctx, wellX, wellY, wellW, wellH, false);
        ctx.enableScissor(wellX + 2, wellY + 2, wellX + wellW - 2, wellY + wellH - 2);
        drawHudCardsInWell(ctx, mouseX, mouseY);
        ctx.disableScissor();
        drawScrollbar(ctx);
    }

    private void drawHudCardsInWell(GuiGraphicsExtractor ctx, int mouseX, int mouseY) {
        JayverClientState state = JayverClient26Mod.state();
        if (state == null) {
            return;
        }
        int pad = 6;
        int rowH = 24;
        int y = wellY + pad - (int) scrollY;
        int totalH = pad;
        for (HudWidget widget : state.hud().all()) {
            if (y + rowH >= wellY - 20 && y <= wellY + wellH + 20) {
                boolean hover = inside(mouseX, mouseY, wellX + pad, y, wellW - pad * 2 - 4, rowH);
                Theme.bevelSlot(ctx, wellX + pad, y, wellW - pad * 2 - 4, rowH, hover, widget.isVisible());
                Theme.mcText(ctx, widget.label(), wellX + pad + 10, y + 8,
                        widget.isVisible() ? Theme.MC_TEXT : Theme.MC_TEXT_LORE);
                String scaleTxt = Math.round(widget.scale() * 100) + "%";
                Theme.mcText(ctx, scaleTxt, wellX + wellW - 76, y + 8, Theme.MC_TEXT_SUBTLE);
                drawSwitch(ctx, wellX + wellW - pad - 42, y + 5, 30, 13, widget.isVisible());
                addHit(wellX + pad, y, wellW - pad * 2 - 4, rowH, true, c -> {
                    widget.setVisible(!widget.isVisible());
                    state.save();
                });
            }
            y += rowH + 4;
            totalH += rowH + 4;
        }
        maxScroll = Math.max(0, totalH + pad - wellH);
        scrollY = Math.max(0, Math.min(scrollY, maxScroll));
    }

    // ------------------------------------------------------------------
    // Keybinds pane
    // ------------------------------------------------------------------

    private void drawKeybindsPane(GuiGraphicsExtractor ctx, int mouseX, int mouseY) {
        Theme.mcText(ctx, "KEYBINDS", contentX, contentY + 1, Theme.MC_TEXT);
        String hint = Theme.textRenderer().plainSubstrByWidth("ESC cancels \u00b7 Backspace/Del unbinds \u00b7 M4/M5 supported", Math.max(40, contentW));
        Theme.mcText(ctx, hint, contentX, contentY + 13, Theme.MC_TEXT_SUBTLE);

        JayverClientState state = JayverClient26Mod.state();
        if (state == null) {
            return;
        }

        Theme.bevelWell(ctx, wellX, wellY, wellW, wellH, false);
        ctx.enableScissor(wellX + 2, wellY + 2, wellX + wellW - 2, wellY + wellH - 2);

        int pad = 6;
        int rowH = 22;
        int w = wellW - pad * 2 - 4;
        int y = wellY + pad - (int) scrollY;
        int totalH = pad;

        Set<String> conflicts = state.keybinds().conflicts();

        String[][] globals = {
                {KeybindManager.GLOBAL_MENU, "Open Jayver Client Menu"},
                {KeybindManager.GLOBAL_HUD_EDITOR, "Open HUD Editor"},
                {KeybindManager.GLOBAL_ZOOM, "Smooth Zoom"},
                {KeybindManager.GLOBAL_FREELOOK, "Freelook"},
                {KeybindManager.GLOBAL_SNAPLOOK, "Snaplook (Rear View)"}
        };
        Theme.mcText(ctx, "GLOBAL", wellX + pad + 4, y + 2, Theme.MC_ACCENT);
        y += 14;
        totalH += 14;
        for (String[] row : globals) {
            if (y + rowH >= wellY - 20 && y <= wellY + wellH + 20) {
                renderBindRow(ctx, state, row[0], row[1], wellX + pad, y, w, rowH,
                        conflicts.contains(row[0]), mouseX, mouseY);
            }
            y += rowH + 3;
            totalH += rowH + 3;
        }

        y += 6;
        totalH += 6;
        Theme.mcText(ctx, "MODULES", wellX + pad + 4, y + 2, Theme.MC_ACCENT);
        y += 14;
        totalH += 14;
        List<ClientModule> modules = new ArrayList<>(state.registry().all());
        modules.sort(Comparator.comparing(ClientModule::name));
        for (ClientModule mod : modules) {
            if (KeybindManager.isGlobalBackedModule(mod.id())) {
                continue;
            }
            String id = KeybindManager.moduleBindId(mod.id());
            if (y + rowH >= wellY - 20 && y <= wellY + wellH + 20) {
                renderBindRow(ctx, state, id, mod.name(), wellX + pad, y, w, rowH,
                        conflicts.contains(id), mouseX, mouseY);
            }
            y += rowH + 3;
            totalH += rowH + 3;
        }

        maxScroll = Math.max(0, totalH + pad - wellH);
        scrollY = Math.max(0, Math.min(scrollY, maxScroll));
        ctx.disableScissor();
        drawScrollbar(ctx);
    }

    private void renderBindRow(GuiGraphicsExtractor ctx, JayverClientState state, String bindId, String label,
                               int x, int y, int w, int h, boolean conflict, int mouseX, int mouseY) {
        boolean capturing = bindId.equals(capturingBindId);
        boolean hover = inside(mouseX, mouseY, x, y, w, h);
        Theme.bevelSlot(ctx, x, y, w, h, hover, capturing);
        int maxLabelW = Math.max(40, w - 156);
        if (conflict && !capturing) {
            String warn = w >= 330 ? "\u26a0 Conflict" : "\u26a0";
            int ww = Theme.mcWidth(warn);
            Theme.mcText(ctx, warn, x + w - 152 - ww, y + 7, Theme.MC_WARN);
            maxLabelW = Math.max(36, w - 160 - ww);
            if (hover) {
                hoverTooltip = "Shares this key/button with another active bind.";
            }
        }
        Theme.mcText(ctx, Theme.textRenderer().plainSubstrByWidth(label, maxLabelW), x + 8, y + 7, Theme.MC_TEXT);

        Keybind bind = state.keybinds().get(bindId);
        String modeTxt = bind.mode().name();
        int modeW = 48;
        int keyW = 90;
        int keyX = x + w - keyW - 4;
        int modeX = keyX - modeW - 4;

        Theme.bevelSlot(ctx, modeX, y + 3, modeW, h - 6, inside(mouseX, mouseY, modeX, y + 3, modeW, h - 6),
                bind.mode() == BindMode.HOLD);
        Theme.mcText(ctx, modeTxt, modeX + (modeW - Theme.mcWidth(modeTxt)) / 2, y + 7, Theme.MC_TEXT);
        addHit(modeX, y + 3, modeW, h - 6, true, c -> {
            BindMode next = bind.mode() == BindMode.TOGGLE ? BindMode.HOLD : BindMode.TOGGLE;
            state.keybinds().setMode(bindId, next);
            JayverKeybinds.syncFromManager(state.keybinds());
            state.save();
        });

        String keyTxt = capturing ? "> Press Key <" : bind.displayName();
        Theme.bevelPanel(ctx, keyX, y + 3, keyW, h - 6,
                capturing ? 0xFF4A3A12 : (conflict ? 0xFF3A2B10 : Theme.MC_WELL));
        Theme.mcText(ctx, keyTxt, keyX + (keyW - Theme.mcWidth(keyTxt)) / 2, y + 7,
                capturing ? Theme.MC_WARN : (conflict ? Theme.MC_WARN : Theme.MC_TEXT));
        addHit(keyX, y + 3, keyW, h - 6, true, c -> {
            setSearchFocused(false);
            capturingBindId = capturing ? null : bindId;
        });
    }

    // ------------------------------------------------------------------
    // Settings pane
    // ------------------------------------------------------------------

    private void drawSettingsPane(GuiGraphicsExtractor ctx, int mouseX, int mouseY) {
        Theme.mcText(ctx, "SETTINGS", contentX, contentY + 2, Theme.MC_TEXT);
        if (contentW >= Theme.mcWidth("SETTINGS") + Theme.mcWidth("changes save instantly") + 16) {
            Theme.mcText(ctx, "changes save instantly", contentX + contentW - Theme.mcWidth("changes save instantly"), contentY + 2, Theme.MC_TEXT_SUBTLE);
        }

        JayverClientState state = JayverClient26Mod.state();
        if (state == null) {
            return;
        }
        var c = state.config().client;

        String[] labels = {
                "Custom Title Screen", "Title Background Blur", "Obsidian Splash Screen",
                "HUD Glass Pills", "Show 1% Low FPS", "Show Biome in Coords",
                "24-hour Clock", "Keybind Toggle Feedback", "Keystrokes Embedded CPS",
                "Armor Numeric Durability", "Dynamic FPS Limiter", "Disable Terrain Fog",
                "Reduce Rain Particles", "Disable Entity Shadows",
                "PvP Items: Totems", "PvP Items: Golden Apples", "PvP Items: Ender Pearls",
                "PvP Items: Arrows", "PvP Items: End Crystals"
        };
        boolean[] values = {
                c.customTitleScreen, c.titleBackgroundBlur, c.customSplashScreen,
                c.hudStyle == JayverConfig.HudStyle.PILL, c.showFpsLow, c.showCoordsBiome,
                c.clock24h, c.bindFeedback, c.keystrokesShowCps,
                c.armorNumericDurability, c.dynamicFpsLimiter, c.disableTerrainFog,
                c.reduceRainParticles, c.disableEntityShadows,
                c.pvpItemsTotems, c.pvpItemsGapples, c.pvpItemsPearls,
                c.pvpItemsArrows, c.pvpItemsCrystals
        };

        Theme.bevelWell(ctx, wellX, wellY, wellW, wellH, false);
        ctx.enableScissor(wellX + 2, wellY + 2, wellX + wellW - 2, wellY + wellH - 2);
        int pad = 6;
        int rowH = 22;
        int y = wellY + pad - (int) scrollY;
        int totalH = pad;
        if (y + rowH >= wellY - 20 && y <= wellY + wellH + 20) {
            int w = wellW - pad * 2 - 4;
            boolean hover = inside(mouseX, mouseY, wellX + pad, y, w, rowH);
            Theme.bevelSlot(ctx, wellX + pad, y, w, rowH, hover, false);
            Theme.mcText(ctx, "Menu & Loading Background", wellX + pad + 8, y + 7, Theme.MC_TEXT);
            String bgVal = dev.jayver.client.core.ui.BackgroundPool.displayName(c.backgroundMode) + " \u25b8";
            Theme.mcText(ctx, bgVal, wellX + pad + w - Theme.mcWidth(bgVal) - 8, y + 7, Theme.MC_ACCENT);
            addHit(wellX + pad, y, w, rowH, true, click -> JayverBackgrounds.cycleMode(minecraft));
        }
        y += rowH + 3;
        totalH += rowH + 3;
        for (int i = 0; i < labels.length; i++) {
            if (y + rowH >= wellY - 20 && y <= wellY + wellH + 20) {
                int w = wellW - pad * 2 - 4;
                boolean hover = inside(mouseX, mouseY, wellX + pad, y, w, rowH);
                Theme.bevelSlot(ctx, wellX + pad, y, w, rowH, hover, false);
                Theme.mcText(ctx, labels[i], wellX + pad + 8, y + 7, Theme.MC_TEXT);
                drawSwitch(ctx, wellX + pad + w - 38, y + 4, 30, 13, values[i]);
                final int idx = i;
                addHit(wellX + pad, y, w, rowH, true, click -> {
                    switch (idx) {
                        case 0 -> c.customTitleScreen = !c.customTitleScreen;
                        case 1 -> c.titleBackgroundBlur = !c.titleBackgroundBlur;
                        case 2 -> c.customSplashScreen = !c.customSplashScreen;
                        case 3 -> c.hudStyle = c.hudStyle == JayverConfig.HudStyle.PILL
                                ? JayverConfig.HudStyle.NATIVE : JayverConfig.HudStyle.PILL;
                        case 4 -> c.showFpsLow = !c.showFpsLow;
                        case 5 -> c.showCoordsBiome = !c.showCoordsBiome;
                        case 6 -> c.clock24h = !c.clock24h;
                        case 7 -> c.bindFeedback = !c.bindFeedback;
                        case 8 -> c.keystrokesShowCps = !c.keystrokesShowCps;
                        case 9 -> c.armorNumericDurability = !c.armorNumericDurability;
                        case 10 -> c.dynamicFpsLimiter = !c.dynamicFpsLimiter;
                        case 11 -> c.disableTerrainFog = !c.disableTerrainFog;
                        case 12 -> c.reduceRainParticles = !c.reduceRainParticles;
                        case 13 -> c.disableEntityShadows = !c.disableEntityShadows;
                        case 14 -> c.pvpItemsTotems = !c.pvpItemsTotems;
                        case 15 -> c.pvpItemsGapples = !c.pvpItemsGapples;
                        case 16 -> c.pvpItemsPearls = !c.pvpItemsPearls;
                        case 17 -> c.pvpItemsArrows = !c.pvpItemsArrows;
                        case 18 -> c.pvpItemsCrystals = !c.pvpItemsCrystals;
                    }
                    state.save();
                });
            }
            y += rowH + 3;
            totalH += rowH + 3;
        }
        maxScroll = Math.max(0, totalH + pad - wellH);
        scrollY = Math.max(0, Math.min(scrollY, maxScroll));
        ctx.disableScissor();
        drawScrollbar(ctx);
    }

    // ------------------------------------------------------------------
    // Shared controls & footer
    // ------------------------------------------------------------------

    private void drawFooter(GuiGraphicsExtractor ctx, int mouseX, int mouseY) {
        int gap = 6;
        int btnW = Math.max(70, (contentW - gap * 2) / 3);
        String resetLabel = resetConfirmArmed ? "Confirm Reset?" : "Reset Defaults";
        drawFooterButton(ctx, resetLabel, contentX, footerY, btnW, FOOTER_H, resetConfirmArmed, mouseX, mouseY, c -> {
            if (!resetConfirmArmed) {
                resetConfirmArmed = true;
                resetArmUntilMs = System.currentTimeMillis() + 3_500L;
                return;
            }
            resetConfirmArmed = false;
            JayverClientState state = JayverClient26Mod.state();
            if (state != null) {
                for (ClientModule mod : state.registry().all()) {
                    mod.setEnabled(false);
                    mod.settings().loadFrom(mod.settings().defaults());
                }
                state.keybinds().resetDefaults();
                JayverKeybinds.syncFromManager(state.keybinds());
                state.hud().resetToDefaults();
                state.hud().clampAll(width, height);
                state.save();
            }
        });
        drawFooterButton(ctx, "HUD Editor", contentX + btnW + gap, footerY, btnW, FOOTER_H, false, mouseX, mouseY,
                c -> minecraft.gui.setScreen(new JayverHudEditorScreen(this)));
        int doneW = contentW - (btnW + gap) * 2;
        drawFooterButton(ctx, "Done", contentX + (btnW + gap) * 2, footerY, doneW, FOOTER_H, false, mouseX, mouseY,
                c -> onClose());
    }

    private void drawFooterButton(GuiGraphicsExtractor ctx, String label, int x, int y, int w, int h,
                                  boolean warn, int mouseX, int mouseY, Consumer<MouseButtonEvent> action) {
        boolean hover = inside(mouseX, mouseY, x, y, w, h);
        Theme.bevelPanel(ctx, x, y, w, h, warn ? 0xFF5A2020 : (hover ? Theme.MC_SLOT_HOVER : Theme.MC_SLOT));
        String shown = Theme.textRenderer().plainSubstrByWidth(label, Math.max(12, w - 6));
        Theme.mcText(ctx, shown, x + (w - Theme.mcWidth(shown)) / 2, y + (h - 8) / 2,
                warn ? Theme.MC_TEXT : (hover ? Theme.MC_TEXT : Theme.MC_TEXT_LORE));
        addHit(x, y, w, h, false, action);
    }

    private void drawSwitch(GuiGraphicsExtractor ctx, int x, int y, int w, int h, boolean on) {
        ctx.fill(x, y, x + w, y + h, Theme.MC_OUTER_BORDER);
        ctx.fill(x + 1, y + 1, x + w - 1, y + h - 1, on ? 0xFF1F4E35 : Theme.MC_WELL);
        int kw = 11;
        int kx = on ? x + w - kw - 2 : x + 2;
        ctx.fill(kx, y + 2, kx + kw, y + h - 2, on ? Theme.MC_ACCENT : Theme.MC_TEXT_SUBTLE);
    }

    private void drawSlider(GuiGraphicsExtractor ctx, int x, int y, int w, double value, double min, double max) {
        double frac = max > min ? (value - min) / (max - min) : 0.0;
        frac = Math.max(0.0, Math.min(1.0, frac));
        ctx.fill(x, y, x + w, y + 4, Theme.MC_OUTER_BORDER);
        ctx.fill(x + 1, y + 1, x + w - 1, y + 3, Theme.MC_WELL);
        int fill = (int) Math.round((w - 2) * frac);
        if (fill > 0) {
            ctx.fill(x + 1, y + 1, x + 1 + fill, y + 3, Theme.MC_ACCENT);
        }
        int knobX = x + fill;
        ctx.fill(knobX - 1, y - 2, knobX + 3, y + 6, Theme.MC_OUTER_BORDER);
        ctx.fill(knobX, y - 1, knobX + 2, y + 5, Theme.MC_TEXT);
    }

    private void drawScrollbar(GuiGraphicsExtractor ctx) {
        if (maxScroll <= 0) {
            return;
        }
        int sx = wellX + wellW - 4;
        int sy = wellY + 2;
        int sh = wellH - 4;
        ctx.fill(sx, sy, sx + 2, sy + sh, 0xFF1B1F28);
        int thumbH = Math.max(18, (int) Math.round((double) sh * sh / (sh + maxScroll)));
        int thumbY = sy + (int) Math.round((sh - thumbH) * (scrollY / maxScroll));
        ctx.fill(sx, thumbY, sx + 2, thumbY + thumbH, Theme.MC_HIGHLIGHT);
    }

    private void drawTooltip(GuiGraphicsExtractor ctx, String text, int mx, int my) {
        List<String> lines = wrapText(text, 220, 4);
        int tw = 0;
        for (String line : lines) {
            tw = Math.max(tw, Theme.mcWidth(line));
        }
        int bw = tw + 12;
        int bh = lines.size() * 10 + 8;
        int bx = Math.min(width - bw - 4, mx + 10);
        int by = Math.min(height - bh - 4, my + 10);
        Theme.bevelPanel(ctx, bx, by, bw, bh, 0xF0101217);
        int ly = by + 5;
        for (String line : lines) {
            Theme.mcText(ctx, line, bx + 6, ly, Theme.MC_TEXT_LORE);
            ly += 10;
        }
    }

    // ------------------------------------------------------------------
    // Input handling (including keyboard & mouse button bind capture)
    // ------------------------------------------------------------------

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (capturingBindId != null) {
            int canonicalMouse = InputCodeMapper.sdlToCanonicalMouse(event.button());
            if (canonicalMouse >= 0) {
                JayverClientState state = JayverClient26Mod.state();
                if (state != null) {
                    BindMode mode = state.keybinds().get(capturingBindId).mode();
                    state.keybinds().set(capturingBindId, Keybind.mouse(canonicalMouse, mode));
                    JayverKeybinds.syncFromManager(state.keybinds());
                    state.save();
                }
            }
            capturingBindId = null;
            return true;
        }

        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return super.mouseClicked(event, doubleClick);
        }

        // Handle search bar and clear button before regular hit slots.
        if (section == Section.MODULES && searchBox != null) {
            if (!searchQuery.isEmpty() && inside(event.x(), event.y(), searchX + searchW - 16, searchY, 15, searchH)) {
                searchBox.setValue("");
                searchBox.moveCursorToEnd(false);
                scrollY = 0;
                setSearchFocused(true); // Keep focus cleanly after clearing.
                return true;
            }
            if (inside(event.x(), event.y(), searchX, searchY, searchW, searchH)) {
                setSearchFocused(true);
                if (inside(event.x(), event.y(), searchBox.getX(), searchBox.getY(),
                        searchBox.getWidth(), searchBox.getHeight())) {
                    searchBox.mouseClicked(event, doubleClick);
                } else {
                    searchBox.moveCursorToEnd(false);
                }
                return true;
            }
        }

        setSearchFocused(false);
        boolean overWell = inside(event.x(), event.y(), wellX, wellY, wellW, wellH);
        for (int i = hitCount - 1; i >= 0; i--) {
            HitSlot hit = hitPool.get(i);
            if (hit.inWell && !overWell) {
                continue;
            }
            if (hit.contains(event.x(), event.y())) {
                hit.action.accept(event);
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        if (sliderDrag != null) {
            applySliderAt(sliderDrag, event.x());
            return true;
        }
        if (isSearchFocused() && searchBox.mouseDragged(event, deltaX, deltaY)) {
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
        if (inside(mouseX, mouseY, wellX, wellY, wellW, wellH)) {
            scrollY = Math.max(0, Math.min(scrollY - amountY * 22, maxScroll));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, amountX, amountY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (capturingBindId != null) {
            if (event.key() == InputConstants.KEY_ESCAPE) {
                capturingBindId = null;
                return true;
            }
            JayverClientState state = JayverClient26Mod.state();
            if (state != null) {
                if (event.key() == InputConstants.KEY_BACKSPACE || event.key() == InputConstants.KEY_DELETE) {
                    state.keybinds().unbind(capturingBindId);
                } else {
                    int glfw = InputCodeMapper.sdlToGlfwKey(event.key());
                    BindMode mode = state.keybinds().get(capturingBindId).mode();
                    state.keybinds().set(capturingBindId, Keybind.key(glfw, mode));
                }
                JayverKeybinds.syncFromManager(state.keybinds());
                state.save();
            }
            capturingBindId = null;
            return true;
        }

        if (isSearchFocused()) {
            if (event.key() == InputConstants.KEY_ESCAPE || event.key() == InputConstants.KEY_RETURN) {
                // First Escape unfocuses search bar; second Escape closes the screen.
                setSearchFocused(false);
                return true;
            }
            searchBox.keyPressed(event);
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
        if (isSearchFocused() && capturingBindId == null) {
            return searchBox.charTyped(event);
        }
        return super.charTyped(event);
    }

    @Override
    public void removed() {
        setSearchFocused(false);
        super.removed();
    }

    @Override
    public void onClose() {
        setSearchFocused(false);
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

    private List<ClientModule> filteredModules() {
        JayverClientState state = JayverClient26Mod.state();
        if (state == null) {
            return List.of();
        }
        String q = searchQuery.trim().toLowerCase(Locale.ROOT);
        List<ClientModule> out = new ArrayList<>();
        for (ClientModule m : state.registry().all()) {
            if (filterCategory != null && filterCategory != ModuleCategory.HUD && m.category() != filterCategory) {
                continue;
            }
            if (!q.isEmpty()
                    && !m.name().toLowerCase(Locale.ROOT).contains(q)
                    && !m.description().toLowerCase(Locale.ROOT).contains(q)
                    && !m.id().toLowerCase(Locale.ROOT).contains(q)) {
                continue;
            }
            out.add(m);
        }
        out.sort(Comparator.comparing(ClientModule::name));
        return out;
    }

    private void applySliderAt(SliderDrag drag, double mouseX) {
        double frac = drag.trackW() <= 0 ? 0.0 : (mouseX - drag.trackX()) / drag.trackW();
        frac = Math.max(0.0, Math.min(1.0, frac));
        double val = drag.min() + frac * (drag.max() - drag.min());
        ModuleSettings.Descriptor desc = drag.module().settings().descriptors().get(drag.key());
        if (desc == null) return;
        if (desc.kind() == ModuleSettings.Kind.INT) {
            drag.module().settings().set(drag.key(), (int) Math.round(val));
        } else {
            drag.module().settings().set(drag.key(), val);
        }
    }

    private static List<String> wrapText(String text, int maxWidth, int maxLines) {
        Font font = Theme.textRenderer();
        List<String> lines = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            lines.add("");
            return lines;
        }
        String[] words = text.split(" ");
        StringBuilder current = new StringBuilder();
        for (String word : words) {
            String candidate = current.isEmpty() ? word : current + " " + word;
            if (font.width(candidate) <= maxWidth || current.isEmpty()) {
                current.setLength(0);
                current.append(candidate);
            } else {
                lines.add(current.toString());
                if (lines.size() == maxLines - 1) {
                    current.setLength(0);
                    current.append(word);
                } else if (lines.size() >= maxLines) {
                    break;
                } else {
                    current.setLength(0);
                    current.append(word);
                }
            }
        }
        if (lines.size() < maxLines && !current.isEmpty()) {
            lines.add(current.toString());
        }
        return lines;
    }

    private static boolean isOverflowing(String text, int maxWidth, int maxLines) {
        if (text == null || text.isEmpty()) return false;
        Font font = Theme.textRenderer();
        int lines = 1;
        StringBuilder current = new StringBuilder();
        for (String word : text.split(" ")) {
            String candidate = current.isEmpty() ? word : current + " " + word;
            if (font.width(candidate) <= maxWidth || current.isEmpty()) {
                current.setLength(0);
                current.append(candidate);
            } else {
                lines++;
                current.setLength(0);
                current.append(word);
                if (lines > maxLines) return true;
            }
        }
        return false;
    }

    private static String prettyKey(String key) {
        if (key == null || key.isEmpty()) return "";
        StringBuilder out = new StringBuilder(key.length() + 4);
        for (int i = 0; i < key.length(); i++) {
            char c = key.charAt(i);
            if (i == 0) {
                out.append(Character.toUpperCase(c));
            } else if (Character.isUpperCase(c)) {
                out.append(' ').append(c);
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
