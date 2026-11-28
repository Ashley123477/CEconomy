package com.ashley.ceconomy.trades;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.List;

/** Write the whole validated document before publishing the snapshot. */
public final class TradeCache {
    public static final int MAX_BYTES = 8 * 1024 * 1024;
    private TradeCache() {}
    public static String read(Path file) throws IOException {
        if (Files.size(file) > MAX_BYTES) throw new IOException("Trade file exceeds 8 MiB: " + file.getFileName());
        return Files.readString(file, StandardCharsets.UTF_8);
    }
    public static void write(Path target, List<TradeRow> rows) throws IOException {
        Files.createDirectories(target.getParent());
        Path temporary = Files.createTempFile(target.getParent(), ".trades-", ".tmp");
        try {
            String json = TradeDocument.normalized(rows);
            if (json.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) throw new IOException("Trade cache exceeds 8 MiB");
            Files.writeString(temporary, json, StandardCharsets.UTF_8);
            // Do not replace the known-good cache using a non-atomic fallback.
            Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } finally { Files.deleteIfExists(temporary); }
    }
}
