package com.ashley.ceconomy.packet;

import com.ashley.ceconomy.api.trade.InventorySellService;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import java.util.*;

public record InventorySellSyncPacket(BlockPos pos,int menuId,int actionId,InventorySellService.Display display,
                                      List<Integer> soldSlots,String status) implements CustomPacketPayload {
    public static final Type<InventorySellSyncPacket> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("ceconomy","inventory_sell_sync"));
    public InventorySellSyncPacket {soldSlots=List.copyOf(soldSlots);if(soldSlots.size()>41)throw new IllegalArgumentException("Too many slots");}
    public static final StreamCodec<RegistryFriendlyByteBuf,InventorySellSyncPacket> STREAM_CODEC=StreamCodec.of((b,p)->{
        b.writeBlockPos(p.pos);b.writeInt(p.menuId);b.writeInt(p.actionId);b.writeBoolean(p.display!=null);
        if(p.display!=null){b.writeUUID(p.display.token());b.writeInt(p.display.lifetimeTicks());b.writeVarInt(p.display.rows().size());
            for(var row:p.display.rows()){b.writeInt(row.slot());ItemStack.OPTIONAL_STREAM_CODEC.encode(b,row.stack());b.writeLong(row.each());b.writeLong(row.total());b.writeUtf(row.name(),256);}
            b.writeLong(p.display.total());}
        b.writeVarInt(p.soldSlots.size());for(int slot:p.soldSlots)b.writeInt(slot);b.writeUtf(p.status,128);
    },b->{
        var pos=b.readBlockPos();int menu=b.readInt(),action=b.readInt();InventorySellService.Display display=null;
        if(b.readBoolean()){var token=b.readUUID();int lifetime=b.readInt(),size=bounded(b.readVarInt());
            if(lifetime<0 || lifetime>100)throw new IllegalArgumentException("Invalid valuation lifetime");
            List<InventorySellService.Row> rows=new ArrayList<>();Set<Integer> seen=new HashSet<>();
            for(int i=0;i<size;i++){int slot=b.readInt();var stack=ItemStack.OPTIONAL_STREAM_CODEC.decode(b);long each=b.readLong(),total=b.readLong();
                if(slot<0 || slot>=41 || !seen.add(slot) || stack.isEmpty() || each<=0 || total<=0)throw new IllegalArgumentException("Invalid valuation");
                rows.add(new InventorySellService.Row(slot,stack,each,total,b.readUtf(256)));}
            display=new InventorySellService.Display(token,rows,lifetime,b.readLong());}
        int size=bounded(b.readVarInt());List<Integer> sold=new ArrayList<>();for(int i=0;i<size;i++){int slot=b.readInt();if(slot<0 || slot>=41)throw new IllegalArgumentException("Invalid sold slot");sold.add(slot);}
        return new InventorySellSyncPacket(pos,menu,action,display,sold,b.readUtf(128));
    });
    private static int bounded(int size){if(size<0 || size>41)throw new IllegalArgumentException("Too many slots");return size;}
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
    public void handle(IPayloadContext context){context.enqueueWork(()->ClientPacketHandlers.inventorySale(this));}
    public static void send(ServerPlayer player,InventorySellSyncPacket packet){PacketDistributor.sendToPlayer(player,packet);}
}
