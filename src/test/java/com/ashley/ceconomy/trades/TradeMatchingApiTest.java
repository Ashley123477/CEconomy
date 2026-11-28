package com.ashley.ceconomy.trades;

import com.ashley.ceconomy.api.trade.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import org.junit.jupiter.api.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class TradeMatchingApiTest {
    @BeforeAll static void bootstrap() { TestSupport.ensureBootstrapped(); }
    @Test void providerReloadFailureRetainsRegistrationAndSuccessfulReloadInvalidatesIt() {
        var id = ResourceLocation.fromNamespaceAndPath("ceconomy", "unit_"+UUID.randomUUID());
        try {
            TradeMatchRegistry.register(id,new NamedItemPriceProvider(Map.of("A",1L)));
            var initial = TradeMatchRegistry.get(id);
            assertThrows(IllegalArgumentException.class, () -> TradeMatchRegistry.reload(id,
                    () -> new NamedItemPriceProvider(Map.of("A",0L))));
            assertSame(initial,TradeMatchRegistry.get(id));
            TradeMatchRegistry.reload(id, () -> new NamedItemPriceProvider(Map.of("A",2L)));
            assertNotEquals(initial.revision(), TradeMatchRegistry.get(id).revision());
            assertThrows(IllegalStateException.class, () -> TradeMatchRegistry.register(id,initial.provider()));
            assertNull(TradeMatchRegistry.get(id));
            TradeMatchRegistry.reload(id, () -> initial.provider());
            assertNotNull(TradeMatchRegistry.get(id));
        } finally { TradeMatchRegistry.unregister(id); }
    }
    @Test void providerInputsAndBindingsOwnDefensiveComponentSnapshots() {
        var stack = new ItemStack(Items.PAPER,3);
        stack.set(DataComponents.CUSTOM_NAME,Component.literal("A"));
        var options = new CompoundTag(); options.putInt("Factor",2);
        var context = new TradeMatchProvider.Context(UUID.randomUUID(),ResourceLocation.withDefaultNamespace("overworld"),
                BlockPos.ZERO,"example",stack,1,1,false,options);
        var candidate = new TradeMatchProvider.Candidate(9,stack);
        var binding = new TradeMatchBinding(ResourceLocation.fromNamespaceAndPath("example","named"),
                TradeMatchBinding.PartialPolicy.ALLOW_PARTIAL,options);
        stack.set(DataComponents.CUSTOM_NAME,Component.literal("Changed")); options.putInt("Factor",99);
        assertEquals("A",candidate.stack().get(DataComponents.CUSTOM_NAME).getString());
        assertEquals("A",context.template().get(DataComponents.CUSTOM_NAME).getString());
        context.options().putInt("Factor",999); candidate.stack().shrink(3); binding.options().putInt("Factor",999);
        assertEquals(3,candidate.stack().getCount()); assertEquals(2,context.options().getInt("Factor"));
        assertEquals(2,binding.options().getInt("Factor"));
        assertEquals(binding,TradeMatchBinding.load(binding.save()));
    }
    @Test void exampleProviderQuotesOnlyListedNamesAndRespectsRequestedQuantity() {
        var alpha = new ItemStack(Items.PAPER,2); alpha.set(DataComponents.CUSTOM_NAME,Component.literal("A"));
        var beta = new ItemStack(Items.PAPER,4); beta.set(DataComponents.CUSTOM_NAME,Component.literal("B"));
        var context = new TradeMatchProvider.Context(UUID.randomUUID(),ResourceLocation.withDefaultNamespace("overworld"),
                BlockPos.ZERO,"example",new ItemStack(Items.PAPER),1,1,true,new CompoundTag());
        var provider = new NamedItemPriceProvider(Map.of("A",20L,"B",10L));
        var offer = provider.quote(context,List.of(new TradeMatchProvider.Candidate(9,alpha),
                new TradeMatchProvider.Candidate(10,beta),new TradeMatchProvider.Candidate(11,new ItemStack(Items.PAPER,64))),4);
        assertEquals(List.of(new TradeMatchProvider.Selection(9,2,20),new TradeMatchProvider.Selection(10,2,10)),offer.selections());
        assertEquals(2,alpha.getCount()); assertEquals(4,beta.getCount());
        assertThrows(UnsupportedOperationException.class,offer.selections()::clear);
    }
    @Test void quoteDisplayCodecRoundTripsAvailabilityIdQuantityAndPrice() {
        var id = UUID.randomUUID();
        for (var display : Arrays.asList(new TradeQuoteService.Display(id,4,60,"Mixed named items",100),null)) {
            var packet = new com.ashley.ceconomy.packet.MatchingQuoteSyncPacket(BlockPos.ZERO,5,4,display,"Status");
            var buf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
            try {
                com.ashley.ceconomy.packet.MatchingQuoteSyncPacket.STREAM_CODEC.encode(buf,packet);
                assertEquals(packet,com.ashley.ceconomy.packet.MatchingQuoteSyncPacket.STREAM_CODEC.decode(buf));
                assertFalse(buf.isReadable());
            } finally { buf.release(); }
        }
    }
}
