package com.ashley.ceconomy.api.trade;

import com.ashley.ceconomy.block.entity.TradingPostBlockEntity;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

public final class TradeMatchCommands {
    private TradeMatchCommands() {}
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("ceconomy").requires(source -> source.hasPermission(2))
                .then(Commands.literal("matching")
                        .then(Commands.literal("clear").then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(context -> {
                            var pos = BlockPosArgument.getLoadedBlockPos(context, "pos");
                            if (!(context.getSource().getLevel().getBlockEntity(pos) instanceof TradingPostBlockEntity post)) return 0;
                            post.setMatchBinding(null);
                            context.getSource().sendSuccess(() -> Component.literal("Matching binding cleared"), false); return 1;
                        })))
                        .then(Commands.literal("bind").then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .then(Commands.argument("provider", ResourceLocationArgument.id())
                                        .then(Commands.literal("all").executes(context -> bind(context, TradeMatchBinding.PartialPolicy.ALL_OR_NOTHING)))
                                        .then(Commands.literal("partial").executes(context -> bind(context, TradeMatchBinding.PartialPolicy.ALLOW_PARTIAL))))))));
    }
    private static int bind(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> context,
                            TradeMatchBinding.PartialPolicy policy) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var source = context.getSource();
        var pos = BlockPosArgument.getLoadedBlockPos(context, "pos");
        ResourceLocation id = ResourceLocationArgument.getId(context, "provider");
        if (!(source.getLevel().getBlockEntity(pos) instanceof TradingPostBlockEntity post)
                || !post.isBuyMode() || !post.isTradeValid() || id == null || TradeMatchRegistry.get(id) == null) {
            source.sendFailure(Component.literal("Configure a valid buying post and registered provider first")); return 0;
        }
        post.setMatchBinding(new TradeMatchBinding(id, policy, new CompoundTag()));
        source.sendSuccess(() -> Component.literal("Bound matching buyer to " + id + " (" + policy + ")"), false);
        return 1;
    }
}
