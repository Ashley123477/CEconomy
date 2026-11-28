package com.ashley.ceconomy.screen;

import com.ashley.ceconomy.api.currency.CurrencyHelper;
import com.ashley.ceconomy.packet.*;
import com.ashley.ceconomy.trades.TradeDirectory;
import com.ashley.ceconomy.trades.TradeGroups;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.List;

/** Scaled market browser with a dark panel, teal accents and paged cards. */
public final class TradeFindScreen extends Screen {
    private static final int W = 560, H = 370;
    private static final int TEXT = 0xfff1f1f4, MUTED = 0xff929cad, ACCENT = 0xff00b88c;
    private TradeFindSnapshot state;
    private EditBox search;
    private float scale, left, top;
    private int mode, desiredPage, refreshTicks;
    private long due;
    private boolean pending;
    private String feedback = "";
    private List<TradeGroups.Group> groups;
    private TradeGroups.Group expanded;
    private int locationPage, requestedLocationPage, requestedLocationGroup = -1;
    private boolean locationPending;
    private static final int LOCATIONS_PER_PAGE = TradeFindSnapshot.LOCATIONS_PER_PAGE;

    public TradeFindScreen(TradeFindSnapshot state) {
        super(Component.translatable("screen.ceconomy.trade_find"));
        this.state = state;
        groups = TradeGroups.group(state.entries());
        mode = state.mode();
        desiredPage = state.page();
    }

    public static void receive(TradeFindSnapshot payload) {
        var mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (payload.open()) {
            // Close a container on the server before replacing its client screen.
            if (mc.player.containerMenu != mc.player.inventoryMenu) mc.player.closeContainer();
            mc.setScreen(new TradeFindScreen(payload));
        } else if (mc.screen instanceof TradeFindScreen screen && payload.answers(new TradeFindRequest(
                screen.state.session(), screen.search.getValue(), screen.mode, screen.desiredPage,
                screen.requestedLocationGroup, screen.requestedLocationPage))) {
            var selected = screen.expanded == null ? ItemStack.EMPTY : screen.expanded.stack();
            screen.state = payload;
            screen.groups = TradeGroups.group(payload.entries());
            screen.locationPending = false;
            if (!selected.isEmpty()) {
                screen.expanded = payload.locationGroup() >= 0 ? screen.groups.get(payload.locationGroup()) : null;
                if (screen.expanded != null && ItemStack.isSameItemSameComponents(screen.expanded.stack(), selected)) {
                    screen.locationPage = payload.locationPage();
                    screen.requestedLocationPage = payload.locationPage();
                } else {
                    screen.expanded = null; screen.requestedLocationGroup = -1; screen.requestedLocationPage = 0;
                }
            }
            screen.desiredPage = payload.page();
            screen.rebuildCards();
        }
    }

    @Override protected void init() {
        String query = search == null ? state.query() : search.getValue();
        scale = Math.max(0.1F, Math.min(1.25F, Math.min((width - 20F) / W, (height - 20F) / H)));
        left = (width - W * scale) / 2F;
        top = (height - H * scale) / 2F;
        search = new EditBox(font, 36, 73, W - 104, 16, Component.translatable("screen.ceconomy.trade_find_search"));
        search.setMaxLength(80); search.setBordered(false); search.setTextColor(TEXT);
        search.setHint(Component.translatable("screen.ceconomy.trade_find_search"));
        search.setValue(query);
        search.setResponder(value -> queue(0));
        addRenderableWidget(search);
        addRenderableWidget(new PanelButton(W - 54, 20, 30, 24, Component.literal("x"), this::onClose));
        addRenderableWidget(new PanelButton(W - 54, 66, 30, 27, Component.literal("x"), () -> search.setValue("")));
        for (int i = 0; i < 3; i++) {
            int filter = i;
            addRenderableWidget(new PanelButton(24 + i * 90, 100, 82, 20,
                    Component.translatable("screen.ceconomy.trade_find_mode_" + i), () -> { mode = filter; queue(0); }) {
                @Override protected void renderWidget(GuiGraphics g, int x, int y, float delta) {
                    super.renderWidget(g, x, y, delta);
                    if (mode == filter) g.fill(getX(), getY() + getHeight() - 1, getX() + getWidth(), getY() + getHeight(), ACCENT);
                }
            });
        }
        rebuildCards();
    }

    private void queue(int page) {
        desiredPage = page; pending = true; due = System.currentTimeMillis() + 250;
        feedback = "";
        expanded = null; requestedLocationGroup = -1; requestedLocationPage = 0; locationPending = false;
        rebuildCards();
    }

    private void navigate(int page) {
        desiredPage = page;
        feedback = "";
        expanded = null; requestedLocationGroup = -1; requestedLocationPage = 0; locationPending = false;
        if (pending) due = 0;
        else { send(mode); refreshTicks = 0; }
        rebuildCards();
    }

    private void rebuildCards() {
        for (var child : List.copyOf(children())) if (child instanceof ResultButton) {
            if (getFocused() == child) setFocused(null);
            removeWidget(child);
        }
        if (expanded == null) {
            for (int i = 0; i < groups.size(); i++)
                addRenderableWidget(new CardButton(24 + (i % 2) * 262, 130 + (i / 2) * 64, groups.get(i)));
        } else {
            addRenderableWidget(new ResultButton(24, 130, W - 48, 24,
                    Component.literal("^ ").append(Component.literal(fit(expanded.stack().getHoverName().getString(), 330)))
                            .append(" | ").append(Component.translatable("screen.ceconomy.trade_find_locations", locationCount(expanded))),
                    this::collapse));
            if (!locationPending) for (int i = 0; i < expanded.locations().size(); i++)
                addRenderableWidget(new LocationButton(24, 160 + i * 44, expanded.locations().get(i)));
            var previousLocation = new ResultButton(24, 296, 28, 20, Component.literal("<"), () -> locations(-1));
            previousLocation.active = requestedLocationPage > 0;
            addRenderableWidget(previousLocation);
            var nextLocation = new ResultButton(58, 296, 28, 20, Component.literal(">"), () -> locations(1));
            nextLocation.active = (requestedLocationPage + 1L) * LOCATIONS_PER_PAGE < locationCount(expanded);
            addRenderableWidget(nextLocation);
        }
        var previous = new ResultButton(24, 342, 28, 20, Component.literal("<"), () -> navigate(desiredPage - 1));
        previous.active = desiredPage > 0;
        addRenderableWidget(previous);
        var next = new ResultButton(58, 342, 28, 20, Component.literal(">"), () -> navigate(desiredPage + 1));
        next.active = (desiredPage + 1L) * TradeFindSnapshot.PAGE_SIZE < state.total();
        addRenderableWidget(next);
    }

    private int locationCount(TradeGroups.Group group) {
        int index = groups.indexOf(group);
        return index < 0 ? 0 : state.locationTotals().get(index);
    }

    private void locations(int change) {
        int next = Math.clamp(requestedLocationPage + change, 0, (locationCount(expanded) - 1) / LOCATIONS_PER_PAGE);
        if (next == requestedLocationPage) return;
        requestedLocationPage = next; locationPending = true;
        send(mode); refreshTicks = 0; rebuildCards();
    }

    private void collapse() {
        expanded = null; requestedLocationGroup = -1; requestedLocationPage = 0; locationPending = false;
        send(mode); refreshTicks = 0; rebuildCards();
    }

    private void select(TradeGroups.Group group) {
        if (locationCount(group) == 1) copyLocation(group.locations().getFirst());
        else {
            expanded = group; locationPage = 0; requestedLocationPage = 0;
            requestedLocationGroup = groups.indexOf(group); locationPending = true; feedback = "";
            send(mode); refreshTicks = 0; rebuildCards();
        }
    }

    private void copyLocation(TradeDirectory.Entry entry) {
        if (minecraft != null) {
            minecraft.keyboardHandler.setClipboard(entry.dimension() + " " + entry.pos().getX() + " " + entry.pos().getY() + " " + entry.pos().getZ());
            feedback = Component.translatable("screen.ceconomy.trade_find_copied").getString();
        }
    }

    private void send(int selectedMode) {
        if (minecraft != null && minecraft.getConnection() != null)
            PacketDistributor.sendToServer(new TradeFindRequest(state.session(), search.getValue(), selectedMode, desiredPage, requestedLocationGroup, requestedLocationPage));
    }

    @Override public void tick() {
        if (pending && System.currentTimeMillis() >= due) {
            send(mode); pending = false; refreshTicks = 0;
        } else if (!pending && ++refreshTicks >= 40) {
            send(mode); refreshTicks = 0;
        }
    }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, 0xb80a0d14);
        var pose = g.pose(); pose.pushPose(); pose.translate(left, top, 0); pose.scale(scale, scale, 1);
        int x = (int)((mouseX - left) / scale), y = (int)((mouseY - top) / scale);
        g.fill(3, 4, W + 3, H + 4, 0x70000000);
        g.fill(0, 0, W, H, 0xff101b1e); g.fill(0, 0, W, 3, ACCENT);
        g.drawString(font, Component.translatable("screen.ceconomy.trade_find_kicker"), 24, 18, ACCENT, false);
        pose.pushPose(); pose.translate(24, 33, 0); pose.scale(1.7F, 1.7F, 1);
        g.drawString(font, title, 0, 0, TEXT, false); pose.popPose();
        g.fill(24, 66, W - 24, 93, 0xff1c2330);
        g.fill(24, 92, W - 24, 93, search.isFocused() ? ACCENT : 0xff374153);
        if (state.entries().isEmpty()) {
            g.drawCenteredString(font, Component.translatable("screen.ceconomy.trade_find_empty"), W / 2, 187, TEXT);
            g.drawCenteredString(font, Component.translatable("screen.ceconomy.trade_find_empty_hint"), W / 2, 207, MUTED);
        }
        if (expanded != null && locationPending) {
            g.drawCenteredString(font, Component.translatable("text.ceconomy.inventory_checking"), W / 2, 202, MUTED);
        } else if (expanded != null) {
            int count = locationCount(expanded);
            int from = locationPage * LOCATIONS_PER_PAGE + 1;
            g.drawString(font, Component.translatable("screen.ceconomy.trade_find_location_page", from,
                    Math.min(from + LOCATIONS_PER_PAGE - 1, count), count), 96, 302, MUTED, false);
        }
        g.drawString(font, fit(Component.translatable("screen.ceconomy.trade_find_hint").getString(), W - 48), 24, 326, MUTED, false);
        int pages = Math.max(1, (state.total() + TradeFindSnapshot.PAGE_SIZE - 1) / TradeFindSnapshot.PAGE_SIZE);
        g.drawString(font, Component.translatable("screen.ceconomy.trade_find_page", state.page() + 1, pages, state.total()), 96, 348, MUTED, false);
        if (!feedback.isEmpty()) g.drawString(font, fit(feedback, 180), 352, 348, ACCENT, false);
        super.render(g, x, y, partialTick);
        pose.popPose();
    }

    @Override public void renderBackground(GuiGraphics g, int x, int y, float tick) {}
    private String fit(String text, int width) {
        return font.width(text) <= width ? text : font.plainSubstrByWidth(text, width - font.width("...")) + "...";
    }
    @Override public boolean mouseClicked(double x, double y, int button) { return super.mouseClicked((x - left) / scale, (y - top) / scale, button); }
    @Override public boolean mouseReleased(double x, double y, int button) { return super.mouseReleased((x - left) / scale, (y - top) / scale, button); }
    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) { return super.mouseDragged((x - left) / scale, (y - top) / scale, button, dx / scale, dy / scale); }
    @Override public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (dy == 0) return false;
        if (expanded != null) { locations(dy < 0 ? 1 : -1); return true; }
        int page = desiredPage + (dy < 0 ? 1 : -1);
        if (page >= 0 && page * (long)TradeFindSnapshot.PAGE_SIZE < state.total()) navigate(page);
        return true;
    }
    @Override public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (key == 256 && expanded != null) { collapse(); return true; }
        return super.keyPressed(key, scanCode, modifiers);
    }
    @Override public void removed() { if (search != null) send(-1); }
    @Override public boolean isPauseScreen() { return false; }

    private class PanelButton extends AbstractButton {
        private final Runnable action;
        PanelButton(int x, int y, int width, int height, Component label, Runnable action) {
            super(x, y, width, height, label); this.action = action;
        }
        @Override public void onPress() { action.run(); }
        @Override protected void renderWidget(GuiGraphics g, int x, int y, float delta) {
            g.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), isHoveredOrFocused() && active ? 0xff394153 : 0xff232b38);
            g.drawString(font, getMessage(), getX() + (getWidth() - font.width(getMessage())) / 2,
                    getY() + (getHeight() - 8) / 2, active ? TEXT : 0xff5d687a, false);
        }
        @Override protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
    }
    private class ResultButton extends PanelButton {
        ResultButton(int x, int y, int width, int height, Component label, Runnable action) { super(x, y, width, height, label, action); }
    }
    private final class CardButton extends ResultButton {
        private final TradeDirectory.Entry entry;
        private final TradeGroups.Group group;
        CardButton(int x, int y, TradeGroups.Group group) {
            super(x, y, 250, 56, group.stack().getHoverName().copy().append("\n")
                    .append(Component.translatable("screen.ceconomy.trade_find_locations", locationCount(group))), () -> select(group));
            this.group = group;
            this.entry = group.locations().getFirst();
            if (locationCount(group) > 1) {
                setTooltip(Tooltip.create(group.stack().getHoverName().copy().append("\n")
                        .append(Component.translatable("screen.ceconomy.trade_find_expand"))));
                return;
            }
            setTooltip(Tooltip.create(entry.stack().getHoverName().copy()
                    .append("\n").append(stockLabel(entry))
                    .append("\n" + entry.dimension() + " " + entry.pos().toShortString())
                    .append("\n").append(Component.translatable("screen.ceconomy.trade_find_copy"))));
        }
        @Override protected void renderWidget(GuiGraphics g, int x, int y, float delta) {
            g.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), isHoveredOrFocused() ? 0xff173039 : 0xff1b2330);
            g.fill(getX(), getY(), getX() + 2, getY() + getHeight(), ACCENT);
            g.renderItem(entry.stack(), getX() + 10, getY() + 9);
            g.drawString(font, fit(entry.stack().getHoverName().getString(), 208), getX() + 34, getY() + 7, TEXT, false);
            if (locationCount(group) > 1) {
                g.drawString(font, Component.translatable("screen.ceconomy.trade_find_locations", locationCount(group)), getX() + 34, getY() + 23, ACCENT, false);
                g.drawString(font, fit(Component.translatable("screen.ceconomy.trade_find_expand").getString(), 230), getX() + 10, getY() + 43, MUTED, false);
                return;
            }
            String price = priceLabel(entry).getString();
            g.drawString(font, fit(price, 208), getX() + 34, getY() + 21, ACCENT, false);
            g.drawString(font, fit(stockLabel(entry).getString(), 208), getX() + 34, getY() + 33, TEXT, false);
            g.drawString(font, fit(entry.dimension() + " | " + entry.pos().toShortString(), 230), getX() + 10, getY() + 45, MUTED, false);
        }
    }

    private final class LocationButton extends ResultButton {
        private final TradeDirectory.Entry entry;
        LocationButton(int x, int y, TradeDirectory.Entry entry) {
            super(x, y, W - 48, 40, Component.literal(entry.dimension() + " | " + entry.pos().toShortString())
                    .append("\n").append(priceLabel(entry)).append("\n").append(stockLabel(entry)), () -> copyLocation(entry));
            this.entry = entry;
            setTooltip(Tooltip.create(getMessage().copy().append("\n")
                    .append(Component.translatable("screen.ceconomy.trade_find_copy"))));
        }
        @Override protected void renderWidget(GuiGraphics g, int x, int y, float delta) {
            g.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), isHoveredOrFocused() ? 0xff173039 : 0xff1b2330);
            g.fill(getX(), getY(), getX() + 2, getY() + getHeight(), ACCENT);
            g.drawString(font, fit(entry.dimension() + " | " + entry.pos().toShortString(), 490), getX() + 10, getY() + 5, TEXT, false);
            g.drawString(font, fit(priceLabel(entry).getString(), 490), getX() + 10, getY() + 17, ACCENT, false);
            g.drawString(font, fit(stockLabel(entry).getString(), 490), getX() + 10, getY() + 29, MUTED, false);
        }
    }

    private static Component priceLabel(TradeDirectory.Entry entry) {
        return entry.quoted() ? Component.translatable("text.ceconomy.request_quote")
                : Component.translatable(entry.buying() ? "screen.ceconomy.trade_find_buying" : "screen.ceconomy.trade_find_selling",
                        entry.amount(), CurrencyHelper.formatCurrency(entry.price(), false));
    }
    private static Component stockLabel(TradeDirectory.Entry entry) {
        if (entry.stock() == TradeDirectory.UNLIMITED_STOCK)
            return Component.translatable("screen.ceconomy.trade_find_stock_unlimited");
        if (entry.stock() < 0) return Component.translatable("screen.ceconomy.trade_find_stock_unknown");
        return Component.translatable(entry.loaded() ? "screen.ceconomy.trade_find_stock"
                : "screen.ceconomy.trade_find_stock_last_known", entry.stock());
    }
}

