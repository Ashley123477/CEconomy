package com.ashley.ceconomy.trades;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.*;
import java.util.function.Function;

/** Fetch/parse -> complete registry validation -> durable cache -> server-thread publication. */
public final class TradeReload {
    private TradeReload() {}
    private record Candidate<T>(List<TradeRow> rows, T definitions) {}

    public static <T> CompletableFuture<Void> run(Executor io, Callable<List<TradeRow>> fetch,
            Function<List<TradeRow>, CompletableFuture<T>> validate,
            Path cache, Function<T, CompletableFuture<Void>> publish) {
        return CompletableFuture.supplyAsync(() -> {
            try { return fetch.call(); } catch (Exception e) { throw new CompletionException(e); }
        }, io).thenCompose(rows -> validate.apply(rows).thenApply(definitions -> new Candidate<>(rows, definitions)))
                .thenApplyAsync(candidate -> {
                    try { TradeCache.write(cache, candidate.rows()); }
                    catch (Exception e) { throw new CompletionException(e); }
                    return candidate;
                }, io).thenCompose(candidate -> publish.apply(candidate.definitions()));
    }
}
