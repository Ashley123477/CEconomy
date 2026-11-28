package com.ashley.ceconomy.packet;

import com.ashley.ceconomy.api.trade.InventorySellService;
import com.ashley.ceconomy.api.currency.CurrencyHelper;
import com.ashley.ceconomy.item.WalletItem;
import com.ashley.ceconomy.screen.handler.BulkTradeScreenHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import java.util.*;

/** Only slot/action and an opaque valuation token are accepted; no item, price or client quantity. */
public record InventorySellPacket(BlockPos pos,int menuId,int actionId,int slot,int mode,UUID token) implements CustomPacketPayload {
    public static final Type<InventorySellPacket> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("ceconomy","inventory_sell"));
    public static final StreamCodec<FriendlyByteBuf,InventorySellPacket> STREAM_CODEC=StreamCodec.of(
            (b,p)->{b.writeBlockPos(p.pos);b.writeInt(p.menuId);b.writeInt(p.actionId);b.writeInt(p.slot);b.writeInt(p.mode);b.writeUUID(p.token);},
            b->new InventorySellPacket(b.readBlockPos(),b.readInt(),b.readInt(),b.readInt(),b.readInt(),b.readUUID()));
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
    public void handle(IPayloadContext context){context.enqueueWork(()->{
        if(!(context.player() instanceof ServerPlayer player) || !(player.containerMenu instanceof BulkTradeScreenHandler menu)
                || menu.containerId!=menuId)return;
        var post=ServerPacketValidation.getOpenBulkTradingPost(player,pos);
        if(post==null || !post.isBuyMode())return;
        long tick=player.level().getGameTime();
        if(mode==-1){if(menu.allowInventoryRefresh(tick))sync(player,menu,0,List.of(),"");return;}
        if(actionId<=0 || !menu.allowInventorySale(tick))return;
        List<Integer> sold=List.of();String status="";
        if (!(CurrencyHelper.getCurrentWallet(player).getItem() instanceof WalletItem)) {
            status="error.ceconomy.trading_post.no_wallet";
            menu.setMatchingQuote(null);
        } else {
            try{sold=InventorySellService.sell(menu.getInventoryCatalog(),token,post,player,slot,mode);menu.setMatchingQuote(null);}
            catch(RuntimeException e){status="text.ceconomy.inventory_sale_unavailable";}
        }
        sync(player,menu,actionId,sold,status);
    });}
    private static void sync(ServerPlayer player,BulkTradeScreenHandler menu,int actionId,List<Integer> sold,String status){
        InventorySellService.Display display=null;
        try{var catalog=InventorySellService.catalog(menu.getTradingPost(),player,menu.getInventoryCatalog());menu.setInventoryCatalog(catalog);display=catalog.display();}
        catch(RuntimeException e){menu.setInventoryCatalog(null);if(status.isEmpty())status="text.ceconomy.quote_unavailable";}
        player.containerMenu.broadcastChanges();
        InventorySellSyncPacket.send(player,new InventorySellSyncPacket(menu.getTradingPost().getBlockPos(),menu.containerId,actionId,display,sold,status));
    }
    public static void refresh(BlockPos pos,int menuId){PacketDistributor.sendToServer(new InventorySellPacket(pos,menuId,0,-1,-1,new UUID(0,0)));}
    public static void sell(BlockPos pos,int menuId,int actionId,int slot,int mode,UUID token){PacketDistributor.sendToServer(new InventorySellPacket(pos,menuId,actionId,slot,mode,token));}
}
