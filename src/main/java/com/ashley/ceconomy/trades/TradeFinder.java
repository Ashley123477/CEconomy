package com.ashley.ceconomy.trades;

import com.ashley.ceconomy.packet.*;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;

public final class TradeFinder {
    private static final Map<ServerPlayer, Session> SESSIONS = new WeakHashMap<>();
    private static final class Session {
        UUID id;
        boolean active, open;
        final RequestQueue requests = new RequestQueue();
    }
    /** One pending request per player; replacing it never postpones the next response. */
    static final class RequestQueue {
        static final int INTERVAL_TICKS = 3;
        private long lastSent = Long.MIN_VALUE / 2;
        private TradeFindRequest pending;

        void submit(TradeFindRequest request) { pending = request; }
        void clear() { pending = null; }
        TradeFindRequest poll(long tick) {
            if (pending == null || tick - lastSent < INTERVAL_TICKS) return null;
            var request = pending;
            pending = null;
            lastSent = tick;
            return request;
        }
    }
    public static void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("trades")
                .executes(c -> open(c.getSource().getPlayerOrException(), "")));
    }
    private static int open(ServerPlayer player, String query) {
        Session session = SESSIONS.computeIfAbsent(player, ignored -> new Session());
        // Rotate the ID so closing the previous client screen cannot close this session.
        session.id = UUID.randomUUID(); session.active = true; session.open = true;
        session.requests.submit(new TradeFindRequest(session.id, query.substring(0, Math.min(query.length(), 80)), 0, 0));
        flush(player, session);
        return 1;
    }
    public static void request(ServerPlayer player, TradeFindRequest request) {
        Session session = SESSIONS.get(player);
        if (session == null || !session.active || !session.id.equals(request.session())) return;
        if (request.mode() == -1) { session.active = false; session.requests.clear(); return; }
        if (request.mode() < 0 || request.mode() > 2 || request.page() < 0 || request.query().length() > 80
                || request.locationGroup() < -1 || request.locationGroup() >= TradeFindSnapshot.PAGE_SIZE
                || request.locationPage() < 0) return;
        session.requests.submit(request);
        flush(player, session);
    }
    private static void flush(ServerPlayer player, Session session) {
        var request = session.requests.poll(player.server.overworld().getGameTime());
        if (request == null) return;
        send(player, session, session.open, request);
        session.open = false;
    }
    public static void tick(ServerTickEvent.Post event) {
        SESSIONS.forEach((player, session) -> {
            if (player.server == event.getServer() && session.active) flush(player, session);
        });
    }
    public static void loggedOut(PlayerEvent.PlayerLoggedOutEvent event) { SESSIONS.remove(event.getEntity()); }
    public static void stopped(ServerStoppedEvent event) {
        SESSIONS.keySet().removeIf(player -> player.server == event.getServer());
    }
    private static void send(ServerPlayer player, Session session, boolean open, TradeFindRequest request) {
        var all = TradeDirectory.get(player.server).searchGroups(player.server, request.query(), request.mode(), player.isCreative());
        PacketDistributor.sendToPlayer(player, TradeFindSnapshot.forPage(session.id, open, request, all));
    }
}

