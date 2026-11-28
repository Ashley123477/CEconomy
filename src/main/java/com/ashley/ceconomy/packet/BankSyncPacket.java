package com.ashley.ceconomy.packet;

import com.ashley.ceconomy.block.entity.BankBlockEntity;
import com.ashley.ceconomy.main.CEconomyMain;
import com.ashley.ceconomy.main.CEconomyRef;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public class BankSyncPacket implements CustomPacketPayload {

    // Define the packet type using ResourceLocation
    public static final Type<BankSyncPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(CEconomyRef.MOD_ID, "bank_sync"));

    // Define the StreamCodec for serialization and deserialization
    public static final StreamCodec<FriendlyByteBuf, BankSyncPacket> STREAM_CODEC =
            StreamCodec.of(BankSyncPacket::encode, BankSyncPacket::new);

    private final BlockPos bankPos;
    private final long currency;
    private final int remainingDeposit;

    // Constructor for sending the packet
    public BankSyncPacket(BlockPos bankPos, long currency, int remainingDeposit) {
        this.bankPos = bankPos;
        this.currency = currency;
        this.remainingDeposit = remainingDeposit;
    }

    // Constructor for decoding the packet when received
    public BankSyncPacket(FriendlyByteBuf buf) {
        this.bankPos = buf.readBlockPos();
        this.currency = buf.readLong();
        this.remainingDeposit = buf.readInt();
    }

    // Static method for serialization
    public static void encode(FriendlyByteBuf buf, BankSyncPacket packet) {
        buf.writeBlockPos(packet.bankPos);
        buf.writeLong(packet.currency);
        buf.writeInt(packet.remainingDeposit);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    // Handle the packet on the client side
    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> {
            BankSyncPacketClientHandler.handleClient(bankPos, currency, remainingDeposit);
        });
    }

    // Send the balance only to players who have this bank open.
    public static void sendToClient(BankBlockEntity bank, long currency, int remainingDeposit) {
        if (bank.getLevel() instanceof ServerLevel serverLevel) {
            BankSyncPacket packet = new BankSyncPacket(bank.getBlockPos(), currency, remainingDeposit);
            for (net.minecraft.server.level.ServerPlayer player : serverLevel.players()) {
                if (player.containerMenu instanceof com.ashley.ceconomy.screen.handler.BankScreenHandler handler
                        && handler.getBank() == bank) {
                    PacketDistributor.sendToPlayer(player, packet);
                }
            }
        }
    }

    public static void sendToPlayer(net.minecraft.server.level.ServerPlayer player, BankBlockEntity bank) {
        PacketDistributor.sendToPlayer(player,
                new BankSyncPacket(bank.getBlockPos(), bank.getCurrencyInventory().getCurrency(), bank.getRemainingDeposit()));
    }
}
