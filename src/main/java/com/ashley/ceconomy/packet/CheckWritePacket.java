package com.ashley.ceconomy.packet;

import com.ashley.ceconomy.api.currency.CurrencyHelper;
import com.ashley.ceconomy.api.currency.inventory.ItemCurrencyInventory;
import com.ashley.ceconomy.item.CheckItem;
import com.ashley.ceconomy.item.WalletItem;
import com.ashley.ceconomy.main.CEconomyRef;
import com.ashley.ceconomy.screen.handler.CheckScreenHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public class CheckWritePacket implements CustomPacketPayload {

    // 1. Define the packet type using ResourceLocation
    public static final Type<CheckWritePacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(CEconomyRef.MOD_ID, "check_write"));

    // 2. Define the StreamCodec for serialization and deserialization
    public static final StreamCodec<FriendlyByteBuf, CheckWritePacket> STREAM_CODEC =
            StreamCodec.of(CheckWritePacket::encode, CheckWritePacket::new);

    private final boolean isMainHand;
    private final long currency;

    // 3. Constructor for sending the packet
    public CheckWritePacket(boolean isMainHand, long currency) {
        this.isMainHand = isMainHand;
        this.currency = currency;
    }

    // 4. Constructor for decoding the packet when received
    public CheckWritePacket(FriendlyByteBuf buf) {
        this.isMainHand = buf.readBoolean();
        this.currency = buf.readLong();
    }

    // 5. Serialize the data (write to buffer)
    public static void encode(FriendlyByteBuf buf, CheckWritePacket packet) {
        buf.writeBoolean(packet.isMainHand);
        buf.writeLong(packet.currency);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    // 6. Handle the packet on the server side
    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;

            if (currency <= 0
                    || !(player.containerMenu instanceof CheckScreenHandler handler)
                    || !handler.stillValid(player)
                    || handler.isMainHand() != isMainHand) {
                return;
            }

            // Get the wallet and check from the player's hand
            ItemStack walletStack = CurrencyHelper.getCurrentWallet(player);
            ItemStack checkStack = player.getItemInHand(isMainHand ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);

            // A written check can only be written once; reject any second write attempt
            // even though the menu is still open after a successful write.
            if (checkStack != handler.getCheckStack() || CheckItem.isWritten(checkStack)) return;

            if (walletStack.getItem() instanceof WalletItem walletItem && checkStack.getItem() instanceof CheckItem checkItem) {
                ItemCurrencyInventory walletCurrencyInv = walletItem.getCurrencyInventory(walletStack);
                ItemCurrencyInventory checkCurrencyInv = checkItem.getCurrencyInventory(checkStack);

                // Transfer currency from wallet to check
                if (CurrencyHelper.tryTransferCurrency(walletCurrencyInv, checkCurrencyInv, currency)) {
                    CheckItem.setWritten(checkStack); // Mark the check as written
                    // Close the menu so the client does not keep showing the unwritten-check UI.
                    player.closeContainer();
                }
            }
        });
    }

    public static void send(ServerPlayer player, boolean isMainHand, long currency) {
        CheckWritePacket packet = new CheckWritePacket(isMainHand, currency);
        player.connection.send(packet);
    }
}
