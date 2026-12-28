package com.goodcontent.crossmodfixes.compat.epicfight;

import com.goodcontent.hudnotifications.BetterUiTheme;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.registries.ForgeRegistries;
import static com.goodcontent.crossmodfixes.compat.epicfight.StyleScreenLayout.*;

/** Inventory sub-screen for one global basic-combo selection. */
public final class StyleScreen extends Screen {
    private static int BG = 0xFFA48657;
    private static int PANEL = 0xFFEFE3C4;
    private static int RED = 0xFF496951;
    private static int WHITE = 0xFF254637;
    private static int MUTED = 0xFF58654B;

    private EditBox search;
    private Button equip;
    private Button useDefault;
    private String focused = "";
    private int scroll;
    private int attackScroll;
    private int left;
    private int top;
    private int panelWidth;
    private int panelHeight;
    private int listWidth;
    private final Screen returnTo;

    public StyleScreen() {
        this(null);
    }

    public StyleScreen(Screen returnTo) {
        super(Component.translatable("screen.cross_mod_fixes.fighting_styles"));
        this.returnTo = returnTo;
    }

    @Override
    protected void init() {
        panelWidth = Math.min(390, width - 16);
        panelHeight = Math.min(244, height - 16);
        left = (width - panelWidth) / 2;
        top = (height - panelHeight) / 2;
        listWidth = Math.max(40, Math.min(176, (panelWidth - 26) / 2));
        refresh();
        String previousQuery = search == null ? "" : search.getValue();

        search = new EditBox(font, left + 10, top + 30, listWidth - 4, 18,
                Component.translatable("screen.cross_mod_fixes.search"));
        search.setHint(Component.translatable("screen.cross_mod_fixes.search"));
        search.setBordered(false);
        search.setTextColor(0xFF254637);
        search.setTextColorUneditable(0xFF58654B);
        search.setMaxLength(60);
        search.setValue(previousQuery);
        search.setResponder(text -> scroll = 0);
        addRenderableWidget(search);

        equip = addRenderableWidget(Button.builder(Component.translatable("screen.cross_mod_fixes.equip"),
                button -> {
                    if (!focused.isEmpty()) StyleNetwork.select(focused);
                }).bounds(left + listWidth + 17, top + footer(panelHeight),
                panelWidth - listWidth - 29, 20).build());
        useDefault = addRenderableWidget(Button.builder(Component.translatable("screen.cross_mod_fixes.default"),
                button -> StyleNetwork.select(""))
                .bounds(left + 10, top + footer(panelHeight), listWidth - 4, 20).build());
        addRenderableWidget(Button.builder(Component.literal("×"), button -> onClose())
                .bounds(left + panelWidth - 27, top + 7, 17, 17).build());
        StyleNetwork.request();
    }

    void refresh() {
        var snapshot = StyleClientState.snapshot();
        String next = focus(focused, snapshot.selected(), id -> snapshot.rows().stream().anyMatch(row -> row.id().equals(id)));
        if (!next.equals(focused)) {
            focused = next;
            attackScroll = 0;
        }
    }

    private List<StyleNetwork.Row> filtered() {
        String query = search == null ? "" : search.getValue().toLowerCase(java.util.Locale.ROOT);
        var rows = new ArrayList<>(StyleClientState.snapshot().rows());
        rows.sort(Comparator.comparing((StyleNetwork.Row row) -> !row.learned())
                .thenComparing(row -> row.progress().isEmpty())
                .thenComparing(StyleNetwork.Row::name));
        if (!query.isEmpty()) rows.removeIf(row -> !row.name().toLowerCase(java.util.Locale.ROOT).contains(query)
                && row.sources().stream().noneMatch(source -> source.toString().contains(query)));
        return rows;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        BG = BetterUiTheme.color(0xFFA48657, 0xFF987750);
        PANEL = BetterUiTheme.color(0xFFEFE3C4, 0xFF182B26);
        RED = BetterUiTheme.color(0xFF496951, 0xFF547B61);
        WHITE = BetterUiTheme.color(0xFF254637, 0xFFF4E6C7);
        MUTED = BetterUiTheme.color(0xFF58654B, 0xFFC4B99E);
        search.setTextColor(WHITE);
        search.setTextColorUneditable(MUTED);
        graphics.fill(0, 0, width, height, BetterUiTheme.color(0x66364838, 0x9907110B));
        graphics.fill(left, top, left + panelWidth, top + panelHeight, BG);
        graphics.fill(left + 3, top + 3, left + panelWidth - 3, top + panelHeight - 3, PANEL);
        graphics.fill(left + 8, top + 7, left + 11, top + panelHeight - 7, RED);
        graphics.drawString(font, title, left + 18, top + 12, WHITE, false);
        graphics.fill(left + 10, top + 30, left + listWidth + 6, top + 48, BetterUiTheme.color(0xFFF9EFD7, 0xFF263A30));
        graphics.fill(left + 10, top + 30, left + listWidth + 6, top + 31, BG);
        String discovered = Component.translatable("screen.cross_mod_fixes.progress",
                StyleClientState.snapshot().rows().stream().filter(StyleNetwork.Row::learned).count(),
                StyleClientState.snapshot().rows().size()).getString();
        graphics.drawString(font, font.plainSubstrByWidth(discovered, listWidth - 4), left + 10, top + 54, MUTED, false);

        var rows = filtered();
        int visibleRows = visibleRows(panelHeight);
        scroll = Math.max(0, Math.min(scroll, Math.max(0, rows.size() - visibleRows)));
        int listY = top + LIST_Y;
        int listX = left + 10;
        if (visibleRows > 0 && rows.size() > visibleRows) {
            String range = (scroll + 1) + "-" + Math.min(rows.size(), scroll + visibleRows)
                    + "/" + rows.size() + (scroll == 0 ? " ↓" : scroll + visibleRows >= rows.size() ? " ↑" : " ↕");
            range = font.plainSubstrByWidth(range, listWidth - 4);
            graphics.drawString(font, range, listX + listWidth - 4 - font.width(range), top + 66, MUTED, false);
        }
        if (visibleRows > 0 && rows.isEmpty()) graphics.drawString(font,
                Component.translatable("screen.cross_mod_fixes.no_matches"),
                listX + 7, listY + 6, MUTED, false);
        for (int index = scroll; index < Math.min(rows.size(), scroll + visibleRows); index++) {
            var row = rows.get(index);
            int y = listY + (index - scroll) * ROW_HEIGHT;
            boolean selected = row.id().equals(focused);
            graphics.fill(listX, y, listX + listWidth - 4, y + ROW_HEIGHT - 2,
                    selected ? BetterUiTheme.color(0xFFD9C79F, 0xFF405E4A) : BetterUiTheme.color(0xFFF9EFD7, 0xFF263A30));
            graphics.fill(listX, y, listX + 2, y + ROW_HEIGHT - 2, selected ? RED : BG);
            String label = row.learned() ? row.name() : row.progress().isEmpty() ? "◇  Undiscovered"
                    : row.progress().stream().filter(StyleProgress::landed).count() + "/" + row.progress().size()
                    + "  " + row.name();
            graphics.drawString(font, font.plainSubstrByWidth(label, listWidth - 17),
                    listX + 7, y + 6, row.learned() ? WHITE : MUTED, false);
        }
        int detailX = detailX();
        int detailW = detailWidth();
        graphics.fill(detailX, top + 30, detailX + detailW, top + panelHeight - 38, BetterUiTheme.color(0xFFF9EFD7, 0xFF263A30));
        var selected = StyleClientState.snapshot().rows().stream()
                .filter(row -> row.id().equals(focused)).findFirst().orElse(null);
        useDefault.active = !StyleClientState.snapshot().selected().isEmpty();
        equip.active = selected != null && selected.learned()
                && !focused.equals(StyleClientState.snapshot().selected());
        if (selected == null) {
            graphics.drawString(font, Component.translatable("screen.cross_mod_fixes.choose"),
                    detailX + 8, top + 45, MUTED, false);
        } else if (!selected.progress().isEmpty()) {
            renderProgress(graphics, selected, detailX + 8, detailW - 16);
        } else if (!selected.learned()) {
            graphics.drawString(font, Component.translatable("screen.cross_mod_fixes.locked"),
                    detailX + 8, top + 45, MUTED, false);
        } else {
            graphics.drawString(font, font.plainSubstrByWidth(selected.name(), detailW - 16),
                    detailX + 8, top + 45, WHITE, false);
            if (focused.equals(StyleClientState.snapshot().selected())) graphics.drawString(font,
                    Component.translatable("screen.cross_mod_fixes.active"),
                    detailX + 8, top + 60, RED, false);
            graphics.drawString(font, Component.translatable("screen.cross_mod_fixes.learned_from"),
                    detailX + 8, top + 82, MUTED, false);
            int sourceY = top + 97;
            int sourceSlots = Math.max(1, (panelHeight - 150) / 13 + 1);
            for (int index = 0; index < Math.min(selected.sources().size(), sourceSlots); index++) {
                if (index == sourceSlots - 1 && selected.sources().size() > sourceSlots) {
                    graphics.drawString(font, Component.translatable("screen.cross_mod_fixes.more_weapons",
                            selected.sources().size() - index), detailX + 8, sourceY, MUTED, false);
                    break;
                }
                var source = selected.sources().get(index);
                var item = ForgeRegistries.ITEMS.getValue(source);
                if (item != null) graphics.drawString(font,
                        font.plainSubstrByWidth(item.getDescription().getString(), detailW - 16),
                        detailX + 8, sourceY, WHITE, false);
                sourceY += 13;
            }
        }
        super.render(graphics, mouseX, mouseY, partialTick);
        for (var child : children()) if (child instanceof Button button && button.visible) {
            int x = button.getX(), y = button.getY(), w = button.getWidth(), h = button.getHeight();
            graphics.fill(x, y, x + w, y + h, !button.active ? BetterUiTheme.color(0xFF849382, 0xFF4B5E50)
                    : button.isHoveredOrFocused() ? BetterUiTheme.color(0xFF59755C, 0xFF547B61)
                    : BetterUiTheme.color(0xFF405D49, 0xFF314F3E));
            graphics.fill(x, y, x + w, y + 2, BG);
            graphics.drawString(font, button.getMessage(), x + (w - font.width(button.getMessage())) / 2,
                y + (h - font.lineHeight) / 2, 0xFFF9EFD7, false);
        }
    }

    private void renderProgress(GuiGraphics graphics, StyleNetwork.Row row, int x, int width) {
        graphics.drawString(font, font.plainSubstrByWidth(row.name(), width), x, top + 39, WHITE, false);
        var practice = practiceHint();
        int start = attackStart(font.wordWrapHeight(practice, width));
        int bottom = top + detailBottom(panelHeight);
        if (bottom > top + 54) {
            graphics.enableScissor(x, top + 54, x + width, bottom);
            try { graphics.drawWordWrap(font, practice, x, top + 54, width, MUTED); }
            finally { graphics.disableScissor(); }
        }
        int visible = visibleAttacks(panelHeight, start);
        int max = Math.max(0, row.progress().size() - visible);
        attackScroll = Math.max(0, Math.min(max, attackScroll));
        for (int i = 0; i < Math.min(visible, row.progress().size()); i++) {
            var attack = row.progress().get(i + attackScroll);
            var label = switch (attack.slot()) {
                case StyleProgress.DASH -> Component.translatable("screen.cross_mod_fixes.dash");
                case StyleProgress.AIR -> Component.translatable("screen.cross_mod_fixes.aerial");
                default -> Component.translatable("screen.cross_mod_fixes.basic", attack.slot());
            };
            int y = top + start + i * ATTACK_HEIGHT;
            graphics.drawString(font, Component.literal(attack.landed() ? "[x] " : "[ ] ").append(label),
                    x, y, attack.landed() ? MUTED : WHITE, false);
            if (i == 0 && attackScroll > 0) graphics.drawString(font, "↑", x + width - 6, y, WHITE, false);
            if (i == visible - 1 && attackScroll < max) graphics.drawString(font, "↓", x + width - 6, y, WHITE, false);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int listX = left + 10;
        int listY = top + LIST_Y;
        if (button == 0 && mouseX >= listX && mouseX < listX + listWidth - 4
                && mouseY >= listY && mouseY < listY + visibleRows(panelHeight) * ROW_HEIGHT) {
            int index = scroll + ((int) mouseY - listY) / ROW_HEIGHT;
            var rows = filtered();
            if (index >= 0 && index < rows.size()) {
                focused = rows.get(index).id();
                attackScroll = 0;
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        var selected = StyleClientState.snapshot().rows().stream().filter(row -> row.id().equals(focused)).findFirst().orElse(null);
        if (selected != null && !selected.progress().isEmpty()) {
            int start = attackStart(font.wordWrapHeight(practiceHint(), detailWidth() - 16));
            int visible = visibleAttacks(panelHeight, start);
            int total = selected.progress().size();
            if (scrollAttacks(mouseX, mouseY, detailX(), top + start, detailWidth(), detailBottom(panelHeight) - start, total, visible)) {
                attackScroll = Math.max(0, Math.min(total - visible, attackScroll - (int) Math.signum(delta)));
                return true;
            }
        }
        scroll = Math.max(0, Math.min(Math.max(0, filtered().size() - visibleRows(panelHeight)),
                scroll - (int) Math.signum(delta)));
        return true;
    }

    private int detailX() { return left + listWidth + 15; }
    private int detailWidth() { return panelWidth - listWidth - 26; }
    private static Component practiceHint() { return Component.translatable("screen.cross_mod_fixes.practice"); }

    @Override
    public void onClose() {
        var minecraft = Minecraft.getInstance();
        if (returnTo != null) { minecraft.setScreen(returnTo); return; }
        if (minecraft.player != null) minecraft.setScreen(new InventoryScreen(minecraft.player));
        else minecraft.setScreen(null);
    }
}
