package dev.jayver.client.fabric26.screen;

import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleSettings;
import com.mojang.blaze3d.platform.InputConstants;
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
import java.util.Set;
import java.util.function.Consumer;

/**
 * Right Shift overlay — a centered smoked-glass modal with search, module
 * toggle cards, inline settings (boolean pills and value sliders) plus the
 * Edit HUD / Done footer.
 */
public final class JayverOverlayScreen extends Screen {

    private static final int MAX_PANEL_W = 560;
    private static final int MAX_PANEL_H = 400;
    private static final int CARD_H = 44;
    private static final int SETTING_H = 26;
    private static final int FOOTER_H = 24;

    private EditBox search;
    private final Set<String> expanded = new HashSet<>();
    private final List<Hit> hits = new ArrayList<>();

    private int panelX;
    private int panelY;
    private int panelW;
    private int panelH;
    private int listX;
    private int listY;
    private int listW;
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
        panelW = Math.min(MAX_PANEL_W, width - 40);
        panelH = Math.min(MAX_PANEL_H, height - 40);
        panelX = (width - panelW) / 2;
        panelY = (height - panelH) / 2;

        listX = panelX + 16;
        listY = panelY + 58;
        listW = panelW - 32;
        listH = panelH - 58 - FOOTER_H - 14;

        String keep = search == null ? "" : search.getValue();
        search = new EditBox(Theme.textRenderer(), listX, panelY + 34, listW, 18, Component.literal(""));
        search.setValue(keep);
    }

    // ------------------------------------------------------------------
    // Rendering
    // ------------------------------------------------------------------

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        Theme.canvas(context, width, height, 0xA0); // translucent so the game stays visible
        Theme.pill(context, panelX, panelY, panelW, panelH, false);

        // Header: wordmark + live dot + subtitle.
        Theme.text(context, "JAYVER", panelX + 16, panelY + 13, Theme.TEXT_PRIMARY);
        int dotX = panelX + 16 + Theme.textRenderer().width("JAYVER") + 7;
        context.fill(dotX, panelY + 15, dotX + 5, panelY + 20, Theme.ACCENT_LIVE);
        Theme.text(context, "CLIENT", dotX + 10, panelY + 13, Theme.TEXT_MUTED);
        String count = filtered().size() + " modules";
        Theme.text(context, count, panelX + panelW - 16 - Theme.textRenderer().width(count),
                panelY + 13, Theme.TEXT_MUTED);

        // Search field.
        search.extractRenderState(context, mouseX, mouseY, delta);

        // Module list (clipped + scrollable).
        hits.clear();
        context.enableScissor(listX, listY, listX + listW, listY + listH);
        int y = listY - (int) scrollY;
        int contentHeight = 0;
        for (ClientModule module : filtered()) {
            boolean isOpen = expanded.contains(module.id());
            int cardHeight = CARD_H + (isOpen ? settingsOf(module).size() * SETTING_H : 0);
            if (y + cardHeight >= listY - 40 && y <= listY + listH + 40) {
                renderCard(context, module, listX, y, listW, cardHeight, isOpen, mouseX, mouseY);
            }
            y += cardHeight + 6;
            contentHeight += cardHeight + 6;
        }
        maxScroll = Math.max(0, contentHeight - listH);
        scrollY = Math.max(0, Math.min(scrollY, maxScroll));
        context.disableScissor();

        if (filtered().isEmpty()) {
            String empty = "No modules match";
            Theme.text(context, empty, listX + (listW - Theme.textRenderer().width(empty)) / 2,
                    listY + 12, Theme.TEXT_MUTED);
        }

        // Footer buttons.
        int footerY = panelY + panelH - FOOTER_H - 10;
        int half = (listW - 8) / 2;
        button(context, "Edit HUD", listX, footerY, half, FOOTER_H, false, mouseX, mouseY,
                click -> minecraft.gui.setScreen(new JayverHudEditorScreen(this)));
        button(context, "Done", listX + half + 8, footerY, half, FOOTER_H, false, mouseX, mouseY,
                click -> onClose());

        Theme.text(context, "Right Shift toggles this panel", panelX + 16, panelY + panelH - 11, Theme.TEXT_MUTED);
    }

    private void renderCard(GuiGraphicsExtractor context, ClientModule module, int x, int y, int w, int cardTotal,
                            boolean isOpen, int mouseX, int mouseY) {
        boolean hover = inside(mouseX, mouseY, x, y, w, CARD_H);
        JayverClientState state = JayverClient26Mod.state();
        boolean locked = state != null && state.fairPlay().isLocked(module.id());
        Theme.pill(context, x, y, w, CARD_H, hover);

        Theme.text(context, module.name(), x + 10, y + 9, Theme.TEXT_PRIMARY);
        String desc = module.description();
        int maxWidth = w - 90;
        while (desc.length() > 4 && Theme.textRenderer().width(desc) > maxWidth) {
            desc = desc.substring(0, desc.length() - 1);
        }
        if (!desc.equals(module.description())) {
            desc = desc + "\u2026";
        }
        Theme.text(context, desc, x + 10, y + 24, Theme.TEXT_MUTED);

        // Toggle.
        int toggleX = x + w - 54;
        int toggleY = y + 14;
        if (locked) {
            Theme.text(context, "Locked", toggleX - 4, y + 18, Theme.TEXT_MUTED);
        } else {
            drawToggle(context, toggleX, toggleY, module.isEnabled());
        }

        // Chevron.
        Theme.text(context, isOpen ? "\u25be" : "\u25b8", x + w - 18, y + 18,
                hover ? Theme.TEXT_PRIMARY : Theme.TEXT_MUTED);

        // Click targets — chevron and toggle are recorded after the card so
        // reverse iteration hits them first.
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
            hits.add(new Hit(toggleX - 4, toggleY - 6, 44, 26, true, cardAction));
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
                renderSetting(context, module, descriptor, x, sy, w, mouseX, mouseY);
                sy += SETTING_H;
            }
        }
    }

    private void renderSetting(GuiGraphicsExtractor context, ClientModule module, ModuleSettings.Descriptor descriptor,
                               int x, int y, int w, int mouseX, int mouseY) {
        context.fill(x + 8, y, x + w - 8, y + SETTING_H - 4, 0x66121418);
        Theme.text(context, descriptor.key(), x + 14, y + 6, Theme.TEXT_MUTED);

        switch (descriptor.kind()) {
            case BOOLEAN -> {
                boolean value = module.settings().getBoolean(descriptor.key());
                int toggleX = x + w - 54;
                drawToggle(context, toggleX, y + 3, value);
                hits.add(new Hit(x + 8, y, w - 16, SETTING_H - 4, true, click -> {
                    module.settings().set(descriptor.key(),
                            !module.settings().getBoolean(descriptor.key()));
                    JayverClient26Mod.state().save();
                }));
            }
            case INT, DOUBLE -> {
                double min = descriptor.min();
                double max = descriptor.max();
                double value = currentOf(module, descriptor.key());
                int trackX = x + 14 + Theme.textRenderer().width(descriptor.key()) + 8;
                int trackW = Math.max(30, x + w - 70 - trackX);
                int trackY = y + 15;
                context.fill(trackX, trackY, trackX + trackW, trackY + 3, Theme.PILL_TRACK);
                double frac = max > min ? (value - min) / (max - min) : 0;
                int fillW = (int) Math.round(trackW * Math.max(0, Math.min(1, frac)));
                context.fill(trackX, trackY, trackX + fillW, trackY + 3, Theme.TEXT_PRIMARY);
                context.fill(trackX + Math.max(0, fillW - 1), trackY - 2, trackX + Math.max(0, fillW) + 1,
                        trackY + 5, Theme.ACCENT_LIVE);

                String shown = descriptor.kind() == ModuleSettings.Kind.INT
                        ? Integer.toString((int) Math.round(value))
                        : String.format(java.util.Locale.ROOT, "%.2f", value);
                Theme.text(context, shown, x + w - 62, y + 6, Theme.TEXT_PRIMARY);

                SliderDrag drag = new SliderDrag(module, descriptor.key(), trackX, trackW, min, max);
                hits.add(new Hit(trackX - 4, y, trackW + 8, SETTING_H - 4, true, click -> {
                    sliderDrag = drag;
                    applySliderAt(drag, click.x());
                }));
            }
            case STRING -> {
                String value = module.settings().getString(descriptor.key());
                List<String> choices = descriptor.choices();
                if (choices.isEmpty()) {
                    Theme.text(context, value, x + w - 120, y + 6, Theme.TEXT_PRIMARY);
                } else {
                    // Choice setting (e.g. time-changer mode): click cycles.
                    int tw = Theme.textRenderer().width(value);
                    Theme.text(context, value, x + w - 26 - tw, y + 6, Theme.TEXT_PRIMARY);
                    Theme.text(context, "\u25b8", x + w - 16, y + 6, Theme.TEXT_MUTED);
                    hits.add(new Hit(x + 8, y, w - 16, SETTING_H - 4, true, click -> {
                        int index = choices.indexOf(module.settings().getString(descriptor.key()));
                        module.settings().set(descriptor.key(), choices.get((index + 1) % choices.size()));
                        JayverClient26Mod.state().save();
                    }));
                }
            }
        }
    }

    private void button(GuiGraphicsExtractor context, String label, int x, int y, int w, int h, boolean inList,
                        int mouseX, int mouseY, Consumer<MouseButtonEvent> action) {
        boolean hover = inside(mouseX, mouseY, x, y, w, h);
        Theme.pill(context, x, y, w, h, hover);
        int tw = Theme.textRenderer().width(label);
        Theme.text(context, label, x + (w - tw) / 2, y + (h - 8) / 2,
                hover ? Theme.TEXT_PRIMARY : Theme.TEXT_MUTED);
        hits.add(new Hit(x, y, w, h, inList, action));
    }

    private static void drawToggle(GuiGraphicsExtractor context, int x, int y, boolean on) {
        int w = 34;
        int h = 14;
        context.fill(x, y, x + w, y + h, on ? 0x3334D399 : Theme.PILL_TRACK);
        context.fill(x, y, x + w, y + 1, Theme.GLASS_BORDER);
        context.fill(x, y + h - 1, x + w, y + h, Theme.GLASS_BORDER);
        context.fill(x, y, x + 1, y + h, Theme.GLASS_BORDER);
        context.fill(x + w - 1, y, x + w, y + h, Theme.GLASS_BORDER);
        int knobX = on ? x + w - 12 : x + 2;
        context.fill(knobX, y + 2, knobX + 10, y + h - 2, on ? Theme.ACCENT_LIVE : Theme.TEXT_MUTED);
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
        boolean overList = inside(event.x(), event.y(), listX, listY, listW, listH);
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
        sliderDrag = null;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double amountX, double amountY) {
        if (inside(mouseX, mouseY, listX, listY, listW, listH)) {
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
        String query = search == null ? "" : search.getValue().trim().toLowerCase(java.util.Locale.ROOT);
        List<ClientModule> modules = new ArrayList<>(state.registry().all());
        modules.removeIf(module -> !query.isEmpty()
                && !module.name().toLowerCase(java.util.Locale.ROOT).contains(query)
                && !module.id().toLowerCase(java.util.Locale.ROOT).contains(query));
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
