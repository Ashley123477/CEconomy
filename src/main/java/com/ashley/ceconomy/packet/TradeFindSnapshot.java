package com.ashley.ceconomy.packet;

import com.ashley.ceconomy.main.CEconomyRef;
import com.ashley.ceconomy.trades.TradeDirectory;
import com.ashley.ceconomy.trades.TradeGroups;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import java.util.*;

/** A bounded item page, with server-paged locations and full location counts. */
public record TradeFindSnapshot(UUID session, boolean open, String query, int mode, int page, int total,
                                List<TradeDirectory.Entry> entries, List<Integer> locationTotals,
                                int locationGroup, int locationPage) implements CustomPacketPayload {
    public static final int PAGE_SIZE = 6, LOCATIONS_PER_PAGE = 3;
    public TradeFindSnapshot {
        entries = List.copyOf(entries); locationTotals = List.copyOf(locationTotals);
        var groups = TradeGroups.group(entries);
        if (groups.size() > PAGE_SIZE || groups.size() != locationTotals.size() || mode < 0 || mode > 2
                || page < 0 || total < groups.size() || locationGroup < -1 || locationGroup >= groups.size()
                || locationPage < 0 || locationGroup == -1 && locationPage != 0)
            throw new IllegalArgumentException("Invalid trade page");
        for (int i = 0; i < groups.size(); i++) {
            int size = groups.get(i).locations().size(), count = locationTotals.get(i);
            if (size < 1 || size > LOCATIONS_PER_PAGE || count < size
                    || i == locationGroup && locationPage > (count - 1) / LOCATIONS_PER_PAGE)
                throw new IllegalArgumentException("Invalid trade location page");
        }
    }
    public TradeFindSnapshot(UUID session, boolean open, String query, int mode, int page, int total,
                             List<TradeDirectory.Entry> entries) {
        this(session, open, query, mode, page, total, entries,
                TradeGroups.group(entries).stream().map(g -> g.locations().size()).toList(), -1, 0);
    }
    public static TradeFindSnapshot forPage(UUID session, boolean open, TradeFindRequest request, List<TradeGroups.Group> all) {
        int page = Math.min(Math.max(0, request.page()), Math.max(0, (all.size() - 1) / PAGE_SIZE));
        int from = page * PAGE_SIZE;
        var groups = all.subList(from, Math.min(from + PAGE_SIZE, all.size()));
        int selected = page == request.page() && request.locationGroup() >= 0 && request.locationGroup() < groups.size()
                ? request.locationGroup() : -1;
        int locationPage = selected < 0 ? 0 : Math.min(Math.max(0, request.locationPage()),
                (groups.get(selected).locations().size() - 1) / LOCATIONS_PER_PAGE);
        var entries = new ArrayList<TradeDirectory.Entry>();
        var totals = new ArrayList<Integer>();
        for (int i = 0; i < groups.size(); i++) {
            var locations = groups.get(i).locations();
            int start = i == selected ? locationPage * LOCATIONS_PER_PAGE : 0;
            entries.addAll(locations.subList(start, Math.min(start + LOCATIONS_PER_PAGE, locations.size())));
            totals.add(locations.size());
        }
        return new TradeFindSnapshot(session, open, request.query(), request.mode(), page, all.size(),
                entries, totals, selected, locationPage);
    }

    /** Ignore earlier navigation replies, while accepting pages clamped after listings disappear. */
    public boolean answers(TradeFindRequest desired) {
        if (!session.equals(desired.session()) || !query.equals(desired.query()) || mode != desired.mode()
                || page != desired.page() && desired.page() * (long)PAGE_SIZE < total) return false;
        if (locationGroup < 0) return desired.locationGroup() == -1 || page != desired.page()
                || desired.locationGroup() >= locationTotals.size();
        return locationGroup == desired.locationGroup() && (locationPage == desired.locationPage()
                || desired.locationPage() * (long)LOCATIONS_PER_PAGE >= locationTotals.get(locationGroup));
    }
    public static final Type<TradeFindSnapshot> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(CEconomyRef.MOD_ID, "trade_find_snapshot"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TradeFindSnapshot> STREAM_CODEC = StreamCodec.of(
            TradeFindSnapshot::encode, TradeFindSnapshot::decode);
    private static void encode(RegistryFriendlyByteBuf buf, TradeFindSnapshot p) {
        buf.writeUUID(p.session); buf.writeBoolean(p.open); buf.writeUtf(p.query, 80);
        buf.writeVarInt(p.mode); buf.writeVarInt(p.page); buf.writeVarInt(p.total);
        buf.writeVarInt(p.locationGroup); buf.writeVarInt(p.locationPage);
        var groups = TradeGroups.group(p.entries);
        buf.writeVarInt(groups.size());
        for (int i = 0; i < groups.size(); i++) {
            var group = groups.get(i);
            ItemStack.STREAM_CODEC.encode(buf, group.stack());
            buf.writeVarInt(p.locationTotals.get(i));
            buf.writeVarInt(group.locations().size());
            for (var e : group.locations()) {
                buf.writeUtf(e.dimension(), 256); buf.writeBlockPos(e.pos());
                buf.writeVarInt(e.amount()); buf.writeLong(e.price()); buf.writeBoolean(e.buying()); buf.writeBoolean(e.quoted());
                buf.writeVarInt(e.stock()); buf.writeBoolean(e.loaded());
            }
        }
    }
    private static TradeFindSnapshot decode(RegistryFriendlyByteBuf buf) {
        UUID session = buf.readUUID(); boolean open = buf.readBoolean(); String query = buf.readUtf(80);
        int mode = buf.readVarInt(), page = buf.readVarInt(), total = buf.readVarInt();
        int selected = buf.readVarInt(), locationPage = buf.readVarInt(), size = buf.readVarInt();
        if (size < 0 || size > PAGE_SIZE) throw new IllegalArgumentException("Invalid trade group page size");
        var entries = new ArrayList<TradeDirectory.Entry>();
        var totals = new ArrayList<Integer>();
        for (int i = 0; i < size; i++) {
            var stack = ItemStack.STREAM_CODEC.decode(buf);
            totals.add(buf.readVarInt());
            int locations = buf.readVarInt();
            if (stack.isEmpty() || locations < 1 || locations > LOCATIONS_PER_PAGE || locations > buf.readableBytes() / 22)
                throw new IllegalArgumentException("Invalid trade location count");
            for (int j = 0; j < locations; j++) entries.add(new TradeDirectory.Entry(buf.readUtf(256), buf.readBlockPos(),
                    stack, buf.readVarInt(), buf.readLong(), buf.readBoolean(), buf.readBoolean(),
                    buf.readVarInt(), buf.readBoolean()));
        }
        return new TradeFindSnapshot(session, open, query, mode, page, total, entries, totals, selected, locationPage);
    }
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> ClientPacketHandlers.showTradeFinder(this));
    }
}
