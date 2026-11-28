package com.ashley.ceconomy.packet;

import com.ashley.ceconomy.api.item.ValuableItem;
import com.ashley.ceconomy.main.CEconomyMain;
import com.ashley.ceconomy.main.CEconomyRef;
import com.ashley.ceconomy.registry.ValuableItemReloadListener;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

public class ValuableItemsPacket implements CustomPacketPayload {

    // Define the packet type using ResourceLocation
    public static final Type<ValuableItemsPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(CEconomyRef.MOD_ID, "valuable_items"));

    // Define the StreamCodec for serialization and deserialization
    public static final StreamCodec<FriendlyByteBuf, ValuableItemsPacket> STREAM_CODEC =
            StreamCodec.of(ValuableItemsPacket::encode, ValuableItemsPacket::new);

    private final List<ValuableItem> valuableItems;

    // Constructor for sending the packet
    public ValuableItemsPacket(List<ValuableItem> valuableItems) {
        this.valuableItems = List.copyOf(valuableItems);
    }

    // Constructor for decoding the packet when received
    public ValuableItemsPacket(FriendlyByteBuf buf) {
        int size = buf.readInt();
        if (size < 0 || size > ValuableItemReloadListener.MAX_ITEMS)
            throw new IllegalArgumentException("Invalid valuable item catalog size");
        this.valuableItems = new ArrayList<>();

        if (CEconomyMain.isDebugMode()) {
            System.out.println("ValuableItemsPacket: Decoding " + size + " items.");
        }

        for (int i = 0; i < size; i++) {
            String itemKey = buf.readUtf(100);
            long value = buf.readLong();
            boolean canWalletDeposit = buf.readBoolean();
            this.valuableItems.add(new ValuableItem(itemKey, value, canWalletDeposit));

            if (CEconomyMain.isDebugMode()) {
                System.out.println("ValuableItemsPacket: Decoded itemKey = " + itemKey + ", value = " + value + ", canWalletDeposit = " + canWalletDeposit);
            }
        }
    }

    // Serialization
    public static void encode(FriendlyByteBuf buf, ValuableItemsPacket packet) {
        buf.writeInt(packet.valuableItems.size());

        if (CEconomyMain.isDebugMode()) {
            System.out.println("ValuableItemsPacket: Encoding " + packet.valuableItems.size() + " items.");
        }

        for (ValuableItem item : packet.valuableItems) {
            buf.writeUtf(item.getItemKey(), 100);
            buf.writeLong(item.getValue());
            buf.writeBoolean(item.canWalletDeposit());

            if (CEconomyMain.isDebugMode()) {
                System.out.println("ValuableItemsPacket: Encoded itemKey = " + item.getItemKey() + ", value = " + item.getValue() + ", canWalletDeposit = " + item.canWalletDeposit());
            }
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    // Handle the packet on the client side
    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> {
            if (CEconomyMain.isDebugMode()) {
                System.out.println("ValuableItemsPacket: Handling packet with " + valuableItems.size() + " items.");
            }

            ValuableItemReloadListener.setValuableItems(valuableItems);

            if (CEconomyMain.isDebugMode()) {
                System.out.println("ValuableItemsPacket: Valuable items updated on the client.");
            }
        });
    }

    public static void sendToPlayer(ServerPlayer player, List<ValuableItem> items) {
        PacketDistributor.sendToPlayer(player, new ValuableItemsPacket(items));
    }
}
