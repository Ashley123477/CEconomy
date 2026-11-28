package com.ashley.ceconomy.trades;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.*;

class TradeReloadTest {
    @TempDir Path directory;
    TradeRow row() { return new TradeRow("kept", false, true, "minecraft:stone", 1, false, 50, 50, 0, 0); }

    @Test void downloadAndValidationFailuresKeepCacheAndActiveSnapshot() throws Exception {
        Path cache = directory.resolve("Trades.last-valid.json"); TradeCache.write(cache, List.of(row()));
        String bytes = Files.readString(cache);
        AtomicReference<String> active = new AtomicReference<>("old");
        try (ExecutorService io = Executors.newSingleThreadExecutor()) {
            var downloadFailure = TradeReload.run(io, () -> { throw new IOException("HTTP 403"); },
                    rows -> CompletableFuture.completedFuture("new"), cache,
                    next -> { active.set(next); return CompletableFuture.completedFuture(null); });
            assertThrows(ExecutionException.class, () -> downloadFailure.get(5, TimeUnit.SECONDS));
            var validationFailure = TradeReload.run(io, () -> List.of(row()),
                    rows -> CompletableFuture.failedFuture(new IllegalArgumentException("tradeName 'broken': invalid item")),
                    cache, next -> { active.set(next.toString()); return CompletableFuture.completedFuture(null); });
            assertThrows(ExecutionException.class, () -> validationFailure.get(5, TimeUnit.SECONDS));
            assertEquals("old", active.get()); assertEquals(bytes, Files.readString(cache));
        }
    }

    @Test void fetchIsAsynchronousAndValidationAndPublicationUseServerExecutor() throws Exception {
        String caller = Thread.currentThread().getName();
        try (ExecutorService io = Executors.newSingleThreadExecutor(r -> new Thread(r, "test-trade-io"));
             ExecutorService server = Executors.newSingleThreadExecutor(r -> new Thread(r, "test-server"))) {
            AtomicReference<String> active = new AtomicReference<>("old");
            Path cache = directory.resolve("Trades.last-valid.json");
            TradeReload.run(io, () -> {
                assertEquals("test-trade-io", Thread.currentThread().getName());
                assertNotEquals(caller, Thread.currentThread().getName()); return List.of(row());
            }, rows -> CompletableFuture.supplyAsync(() -> {
                assertEquals("test-server", Thread.currentThread().getName()); return "new";
            }, server), cache, next -> CompletableFuture.runAsync(() -> {
                assertEquals("test-server", Thread.currentThread().getName());
                assertTrue(Files.exists(cache)); active.set(next);
            }, server)).get(5, TimeUnit.SECONDS);
            assertEquals("new", active.get());
            assertEquals(List.of(row()), TradeDocument.local(TradeCache.read(cache)));
        }
    }

    @Test void cacheWriteFailureDoesNotPublishUncachedDefinitions() throws Exception {
        Path invalidParent = directory.resolve("file-instead-of-directory");
        Files.writeString(invalidParent, "keep");
        AtomicReference<String> active = new AtomicReference<>("old");
        try (ExecutorService io = Executors.newSingleThreadExecutor()) {
            var failure = TradeReload.run(io, () -> List.of(row()), rows -> CompletableFuture.completedFuture("new"),
                    invalidParent.resolve("Trades.last-valid.json"),
                    next -> { active.set(next); return CompletableFuture.completedFuture(null); });
            assertThrows(ExecutionException.class, () -> failure.get(5, TimeUnit.SECONDS));
            assertEquals("old", active.get()); assertEquals("keep", Files.readString(invalidParent));
        }
    }
}
