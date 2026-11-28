package com.ashley.ceconomy.screen;

import com.ashley.ceconomy.api.currency.CurrencyHelper;
import com.ashley.ceconomy.api.screen.ImageButtonWidget;
import com.ashley.ceconomy.api.screen.ScreenErrorSystem;
import com.ashley.ceconomy.api.screen.handler.BaseScreen;
import com.ashley.ceconomy.api.screen.handler.DrawSystemHelper;
import com.ashley.ceconomy.api.screen.handler.ScrollableLongField;
import com.ashley.ceconomy.block.entity.TradingPostBlockEntity;
import com.ashley.ceconomy.main.CEconomyMain;
import com.ashley.ceconomy.main.CEconomyRef;
import com.ashley.ceconomy.packet.TradingPostBulkTradePacket;
import com.ashley.ceconomy.packet.MatchingQuotePacket;
import com.ashley.ceconomy.packet.TradingPostOpenEditTrade;
import com.ashley.ceconomy.screen.handler.BulkTradeScreenHandler;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import com.ashley.ceconomy.api.trade.InventorySellService;
import com.ashley.ceconomy.packet.InventorySellPacket;
import com.ashley.ceconomy.packet.InventorySellSyncPacket;

public class BulkTradeScreen extends BaseScreen<BulkTradeScreenHandler> {

    private final TradingPostBlockEntity tradingPost;

    private ImageButtonWidget btnEditTrade;

    private ScrollableLongField sets;
    private ImageButtonWidget btnResetSets;
    private ScreenErrorSystem errorSystem;
    private ImageButtonWidget btnToggleBuyMode; // Declare btnToggleBuyMode here
    private ImageButtonWidget tradeButton; // Declare btnToggleBuyMode here
    private int inventoryRefreshTicks, nextSaleAction, pendingSaleAction;
    private long pendingSaleSince;
    private boolean renderingContents;
    private final java.util.List<SaleSpark> saleSparks = new java.util.ArrayList<>();
    private record SaleSpark(int slot,float dx,float dy,long born) {}

    private static final ResourceLocation GUI_TEXTURE = ResourceLocation.fromNamespaceAndPath("ceconomy", "textures/gui/gui_textures.png");

    public BulkTradeScreen(BulkTradeScreenHandler handler, Inventory inventory, Component title) {
        super(handler, inventory, title);

        this.imageHeight = 197;
        this.inventoryLabelY = 104;

        this.tradingPost = handler.getTradingPost();
    }

    public ScreenErrorSystem getErrorSystem() {
        return this.errorSystem;
    }

    @Override
    protected void containerTick() {
        super.containerTick(); // Call the parent class's tick logic
        if (CEconomyMain.isDebugMode()) {
            System.out.println("containerTick called");
        }
        if (errorSystem != null) {
            errorSystem.tick(); // Call tick on the error system
        }
        if (isInventoryBuyer() && ++inventoryRefreshTicks >= 10) {
            inventoryRefreshTicks=0; InventorySellPacket.refresh(tradingPost.getBlockPos(),menu.containerId);
        }
        if(pendingSaleAction!=0 && net.minecraft.Util.getMillis()-pendingSaleSince>5000)pendingSaleAction=0;
    }

    @Override
    protected void init() {
        super.init();

        errorSystem = new ScreenErrorSystem(leftPos + imageWidth / 2, topPos + 10);

        // Add Edit Trade button if the player can access edit
        if (getMenu().canAccessEdit()) {
            btnEditTrade = addRenderableWidget(new ImageButtonWidget(
                    (button) -> {
                        if (tradingPost != null) {
                            TradingPostOpenEditTrade.send(tradingPost.getBlockPos());
                        }
                    }, // OnPress action
                    leftPos + 151, topPos + 6,        // Position
                    19, 19,                           // Width and height
                    57, 53,                           // Default state: (u, v) coordinates
                    57, 72,                           // Hovered state: (u, v) coordinates
                    76, 53,                           // Clicked state: (u, v) coordinates
                    76, 72,                           // Hovered Clicked state: (u, v) coordinates
                    GUI_TEXTURE                        // Texture resource
            ));
        }

        // Initialize ScrollableLongField for sets
        sets = new ScrollableLongField(
                1, // Initial value
                1, // Minimum value
                1000, // Maximum value
                1000, // Max amount for dynamic step calculation
                leftPos + (imageWidth / 2) - 30, // X position
                topPos + 64, // Y position
                60, // Width
                11, // Height
                () -> {
                    if (isMatching()) {
                        menu.updateMatchingDisplay(null, "text.ceconomy.quote_pending", (int) sets.getValue());
                        requestMatchingQuote((int) sets.getValue());
                    }
                    // Action to perform when the value changes
                    if (CEconomyMain.isDebugMode()) {
                        System.out.println("Value changed to: " + sets.getValue());
                    }
                    },
                false
        );
        sets.setShowCurrentValue(false);

        // Add Reset Sets button
        btnResetSets = addRenderableWidget(new ImageButtonWidget(
                (button) -> sets.setValue(1),      // OnPress action
                leftPos + 123, topPos + 60,        // Position
                19, 19,                           // Width and height
                0, 53,                            // Default state: (u, v) coordinates
                0, 72,                            // Hovered state: (u, v) coordinates
                19, 53,                           // Clicked state: (u, v) coordinates
                19, 72,                           // Hovered Clicked state: (u, v) coordinates
                GUI_TEXTURE                       // Texture resource
        ));

        btnToggleBuyMode = addRenderableWidget(new ImageButtonWidget(
                (button) -> {
                    // OnPress logic
                    if (tradingPost == null) {
                        return; // Null trading post (menu auto-closing); no bulk trade to send.
                    }
                    int setsValue = (int) sets.getValue();
                    if (isMatching()) {
                        var offer = menu.getMatchingDisplay();
                        if (offer != null && menu.getMatchingSets() == setsValue) {
                            confirmMatchingQuote(offer.id());
                            menu.updateMatchingDisplay(null, "text.ceconomy.quote_confirming", 0);
                        } else requestMatchingQuote(setsValue);
                        return;
                    }
                    int tradeMultiplier = tradingPost.isBuyMode() ? 1 : 1; // Buy/Sell multiplier
                    if (CEconomyMain.isDebugMode()) {
                        System.out.println("[DEBUG] Buy button clicked.");
                        System.out.println("[DEBUG] SetsValue: " + setsValue + ", TradeMultiplier: " + tradeMultiplier);
                    }
                    TradingPostBulkTradePacket.send(tradingPost, setsValue * tradeMultiplier);
                },
                leftPos + 56, topPos + 82,             // Position
                64, 18,                                 // Size
                tradingPost != null && tradingPost.isBuyMode() ? 66 : 1,      // Default U (Sell/Buy)
                91,                                     // Default V
                tradingPost != null && tradingPost.isBuyMode() ? 66 : 1,      // Hover U
                109,                                    // Hover V
                tradingPost != null && tradingPost.isBuyMode() ? 66 : 1,      // Clicked U
                91,                                     // Clicked V
                tradingPost != null && tradingPost.isBuyMode() ? 66 : 1,      // Hovered Clicked U
                109,                                    // Hovered Clicked V
                GUI_TEXTURE                             // Texture resource
        ));
        if(isInventoryBuyer())InventorySellPacket.refresh(tradingPost.getBlockPos(),menu.containerId);
        btnResetSets.visible=!isMatching();btnToggleBuyMode.visible=!isMatching();
    }

    protected void requestMatchingQuote(int requestedSets) {
        MatchingQuotePacket.request(tradingPost.getBlockPos(), menu.containerId, requestedSets);
    }

    protected void confirmMatchingQuote(java.util.UUID quoteId) {
        MatchingQuotePacket.confirm(tradingPost.getBlockPos(), menu.containerId, quoteId);
    }

    private boolean isMatching() { return tradingPost != null && tradingPost.getMatchBinding() != null; }
    private boolean isInventoryBuyer() { return tradingPost!=null && tradingPost.isBuyMode(); }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTicks, int mouseX, int mouseY) {
        super.renderBg(graphics, partialTicks, mouseX, mouseY);
        if (isMatching()) {
            // The legacy texture includes recesses for the quantity, reset and Sell controls.
            // Copy a clear strip of the same panel so resource-pack colours are preserved.
            graphics.blit(getTexture(), leftPos + 55, topPos + 60, 88, 41,
                    55, 78, 88, 1, 256, 256);
        }
    }

    private InventorySellService.Row saleRow(Slot slot) {
        var display=menu.getInventoryDisplay();
        if(display==null || slot==null || minecraft==null || minecraft.player==null || slot.container!=minecraft.player.getInventory())return null;
        return display.rows().stream().filter(row->row.slot()==slot.getContainerSlot()
                && ItemStack.matches(row.stack(),slot.getItem())).findFirst().orElse(null);
    }

    @Override protected void slotClicked(Slot slot,int slotId,int mouseButton,ClickType type) {
        // Vanilla double-click collection must not grab items from this selling gesture.
        if(isInventoryBuyer() && mouseButton==0 && type==ClickType.PICKUP_ALL && saleRow(slot)!=null)return;
        if(isInventoryBuyer() && slot!=null && mouseButton==0 && menu.getCarried().isEmpty()
                && (type==ClickType.PICKUP || type==ClickType.QUICK_MOVE)) {
            var row=saleRow(slot);
            if(row!=null) {
                if(pendingSaleAction!=0)return;
                int mode=Screen.hasShiftDown()?Screen.hasControlDown()?InventorySellService.ALL:InventorySellService.STACK:InventorySellService.ONE;
                var display=menu.getInventoryDisplay();
                if(display!=null) {
                    pendingSaleAction=++nextSaleAction;pendingSaleSince=net.minecraft.Util.getMillis();
                    InventorySellPacket.sell(tradingPost.getBlockPos(),menu.containerId,pendingSaleAction,row.slot(),mode,display.token());
                }
                return;
            }
            // Do not pick up an eligible stack while its authoritative valuation is refreshing.
            if(slot.container==minecraft.player.getInventory() && !slot.getItem().isEmpty()
                    && slot.getItem().is(tradingPost.getTradeStack().getItem()) && menu.getInventoryDisplay()==null) {
                InventorySellPacket.refresh(tradingPost.getBlockPos(),menu.containerId);return;
            }
        }
        super.slotClicked(slot,slotId,mouseButton,type);
    }

    public void inventorySaleResult(InventorySellSyncPacket packet) {
        if(packet.actionId()==0 || packet.actionId()!=pendingSaleAction)return;
        pendingSaleAction=0;
        if(!packet.soldSlots().isEmpty()) {
            long now=net.minecraft.Util.getMillis();var random=new java.util.Random();
            for(int slot:packet.soldSlots())for(int i=0;i<7;i++)saleSparks.add(new SaleSpark(slot,random.nextFloat()*18-9,random.nextFloat()*10-5,now));
            minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                    com.ashley.ceconomy.registry.SoundEventRegistry.COIN.get(),1f,0.25f));
            menu.updateMatchingDisplay(null,"text.ceconomy.quote_completed",0);
        } else if(!packet.status().isEmpty())errorSystem.showError(Component.translatable(packet.status()));
    }

    @Override protected void renderTooltip(GuiGraphics graphics,int mouseX,int mouseY) {
        if (renderingContents) return;
        if (errorSystem != null && errorSystem.hasError()) {
            ScreenTooltips.render(graphics, font, java.util.List.of(errorSystem.getCurrentError().copy()
                    .withStyle(net.minecraft.ChatFormatting.RED)), leftPos + imageWidth / 2, topPos + 10);
            return;
        }
        var row=isInventoryBuyer()?saleRow(hoveredSlot):null;
        if(row==null || !menu.getCarried().isEmpty()) {super.renderTooltip(graphics,mouseX,mouseY);return;}
        var lines=new java.util.ArrayList<Component>();
        lines.add(Component.literal(row.name()));
        lines.add(Component.translatable("text.ceconomy.inventory_each",CurrencyHelper.formatCurrency(row.each(),true)).withStyle(net.minecraft.ChatFormatting.GREEN));
        lines.add(Component.translatable("text.ceconomy.inventory_stack",row.stack().getCount(),CurrencyHelper.formatCurrency(row.total(),true)).withStyle(net.minecraft.ChatFormatting.GREEN));
        if(Screen.hasShiftDown() && Screen.hasControlDown()) {
            var display=menu.getInventoryDisplay();
            if (display.totalAvailable())
                lines.add(Component.translatable("text.ceconomy.inventory_all",display.quantity(),CurrencyHelper.formatCurrency(display.total(),true)).withStyle(net.minecraft.ChatFormatting.GOLD));
            else lines.add(Component.translatable("text.ceconomy.inventory_total_unavailable"));
        }
        if(Screen.hasAltDown()) {
            lines.add(Component.translatable("text.ceconomy.inventory_click").withStyle(net.minecraft.ChatFormatting.GRAY));
            lines.add(Component.translatable("text.ceconomy.inventory_shift").withStyle(net.minecraft.ChatFormatting.GRAY));
            lines.add(Component.translatable("text.ceconomy.inventory_control_shift").withStyle(net.minecraft.ChatFormatting.GRAY));
        } else lines.add(Component.translatable("text.ceconomy.inventory_info").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
        ScreenTooltips.render(graphics,font,lines,mouseX,mouseY);
    }

    private void renderSaleSparks(GuiGraphics graphics) {
        long now=net.minecraft.Util.getMillis();saleSparks.removeIf(s->now-s.born()>550);
        for(var spark:saleSparks) {
            var slot=menu.slots.stream().filter(s->minecraft.player!=null && s.container==minecraft.player.getInventory()
                    && s.getContainerSlot()==spark.slot()).findFirst().orElse(null);
            if(slot==null)continue;
            float t=(now-spark.born())/550f;int alpha=(int)((1-t)*220);
            int x=(int)(leftPos+slot.x+8+spark.dx()*(0.3f+t));int y=(int)(topPos+slot.y+8+spark.dy()-t*19);
            graphics.fill(x-1,y,x+2,y+1,(alpha<<24)|0x63E781);
            graphics.fill(x,y-1,x+1,y+2,(alpha<<24)|0xB2F7B8);
        }
    }

    private Component getTradeButtonLabel() {
        return tradingPost != null && tradingPost.isBuyMode()
                ? Component.translatable("text.ceconomy.buy")
                : Component.translatable("text.ceconomy.sell");
    }


    public void updateTradeButtonState() {
        if (tradeButton != null) {
            tradeButton.setMessage(getTradeButtonLabel());
        }
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTicks) {
        btnResetSets.visible=!isMatching();btnToggleBuyMode.visible=!isMatching();
        this.renderBackground(guiGraphics, mouseX, mouseY, partialTicks);
        // Render the background
        renderingContents = true;
        try { super.render(guiGraphics, mouseX, mouseY, partialTicks); }
        finally { renderingContents = false; }



        // Additional rendering for buttons, tooltips, etc.
        if (btnEditTrade != null) {
            btnEditTrade.setTooltip(Tooltip.create(Component.translatable("text.ceconomy.edit_trade")));
        }

        if (tradingPost != null) {
            drawSystem.drawItemWithTooltip(tradingPost.getTradeStack(), leftPos + 80, topPos + 19, mouseX, mouseY, guiGraphics);
        }

        btnResetSets.setTooltip(Tooltip.create(Component.translatable("text.ceconomy.reset_sets")));

        Component amountText = Component.translatable("text.ceconomy.amount");
        guiGraphics.drawString(
                this.font,
                amountText,
                leftPos + 52 - this.font.width(amountText.getString()),
                topPos + 40,
                4210752,
                false
        );

        Component priceText = Component.translatable(isMatching()?"text.ceconomy.inventory_value":"text.ceconomy.price");
        guiGraphics.drawString(
                this.font,
                priceText,
                leftPos + 52 - this.font.width(priceText.getString()),
                topPos + 50,
                4210752,
                false
        );

        if (tradingPost != null && !isMatching()) {
            drawSystem.drawCenteredText(
                    Component.literal("x" + (tradingPost.getTradeAmount() * sets.getValue())),
                    false,
                    leftPos + imageWidth / 2,
                    topPos + 40,
                    guiGraphics
            );
        }

        if (tradingPost != null && !isMatching()) {
            DrawSystemHelper.drawCenteredCurrencyText(
                    tradingPost.getBulkTradePrice((int) sets.getValue()),
                    0,
                    leftPos + imageWidth / 2,
                    topPos + 50,
                    mouseX,
                    mouseY,
                    drawSystem,
                    guiGraphics
            );
        }
        if (isMatching()) {
            var inventory=menu.getInventoryDisplay();
            drawSystem.drawCenteredText(Component.literal(inventory==null?"—":"x"+inventory.quantity()),false,leftPos+imageWidth/2,topPos+40,guiGraphics);
            if(inventory!=null && inventory.totalAvailable())DrawSystemHelper.drawCenteredCurrencyText(inventory.total(),0,leftPos+imageWidth/2,topPos+50,mouseX,mouseY,drawSystem,guiGraphics);
            else drawSystem.drawCenteredText(Component.translatable(inventory==null?"text.ceconomy.inventory_checking":"text.ceconomy.inventory_value_unavailable"),false,leftPos+imageWidth/2,topPos+50,guiGraphics);
            drawSystem.drawCenteredText(Component.translatable("text.ceconomy.inventory_direct"),false,leftPos+imageWidth/2,topPos+82,guiGraphics);
        }
        btnResetSets.visible=!isMatching();btnToggleBuyMode.visible=!isMatching();

        Component amountDelta = Component.translatable("screen.scroll.change")
                .append(": ")
                .append(CurrencyHelper.insertCommasLong(sets.getDelta(), false))
                .append(" ")
                .append(Component.translatable("screen.scroll.shift"));

        sets.setText(Component.literal("" + sets.getValue()));
        sets.setTooltip(amountDelta);
        if(!isMatching())sets.render(guiGraphics, mouseX, mouseY);

        if(isInventoryBuyer() && menu.getInventoryDisplay() != null && !menu.getInventoryDisplay().rows().isEmpty()) {
            var hint=Component.translatable("text.ceconomy.inventory_hint");
            guiGraphics.drawString(font,hint,leftPos+imageWidth-8-font.width(hint),topPos+104,0x376943,false);
        }
        renderSaleSparks(guiGraphics);

        // Render tooltips and additional overlays
        this.renderTooltip(guiGraphics, mouseX, mouseY);
    }



    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        // Check if the mouse is hovering over 'sets'
        if (!isMatching() && sets != null && sets.isHovered((int) mouseX, (int) mouseY)) {
            return sets.mouseScrolled(scrollY, Screen.hasShiftDown());
        }

        // Fallback to the superclass method
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }



    @Override
    public ResourceLocation getTexture() {
        return ResourceLocation.fromNamespaceAndPath(CEconomyRef.MOD_ID, "textures/gui/bulk_trade.png");
    }
}
