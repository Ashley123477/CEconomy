package com.ashley.ceconomy.trades;

import com.google.gson.*;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import java.io.*;
import java.util.*;

/** Strict whole-document parsing; duplicate JSON keys and partial CSV rows are errors. */
public final class TradeDocument {
    public static final List<String> COLUMNS = List.of("tradeName", "buyMode", "adminMode", "stackForSale",
            "amount", "dynamicPrice", "startingPrice", "priceExtremum", "priceVaryRate", "priceStableRate");
    public static final int MAX_ROWS = 10000;
    private TradeDocument() {}

    public static List<TradeRow> local(String json) {
        JsonElement root = strictJson(json);
        List<TradeRow> rows = new ArrayList<>();
        if (!root.isJsonObject()) throw new IllegalArgumentException("Trades.json must be an object keyed by tradeName");
        root.getAsJsonObject().entrySet().forEach(entry -> {
            if (!entry.getValue().isJsonObject())
                throw new IllegalArgumentException("tradeName '" + entry.getKey() + "': expected an object");
            JsonObject row = entry.getValue().getAsJsonObject();
            if (row.has("tradeName") && !entry.getKey().equals(row.get("tradeName").getAsString()))
                throw new IllegalArgumentException("tradeName '" + entry.getKey() + "': key does not match tradeName");
            rows.add(TradeRow.read(entry.getKey(), row));
        });
        return checked(rows);
    }

    public static List<TradeRow> sheetJson(String json) {
        JsonElement root = strictJson(json);
        JsonArray values = root.isJsonArray() ? root.getAsJsonArray() :
                root.getAsJsonObject().getAsJsonArray("values");
        if (values == null) throw new IllegalArgumentException("Google Sheets response has no values");
        List<List<String>> rows = new ArrayList<>();
        for (JsonElement row : values) {
            List<String> cells = new ArrayList<>();
            for (JsonElement cell : row.getAsJsonArray()) cells.add(cell.isJsonNull() ? "" : cell.getAsString());
            rows.add(cells);
        }
        return matrix(rows);
    }

    public static List<TradeRow> csv(String csv) { return matrix(csvRows(csv)); }

    private static List<TradeRow> matrix(List<List<String>> cells) {
        if (cells.isEmpty()) throw new IllegalArgumentException("Trade sheet is empty (missing header)");
        List<String> header = new ArrayList<>(cells.getFirst());
        if (!header.isEmpty()) header.set(0, header.getFirst().replace("\uFEFF", ""));
        Map<String, Integer> columns = new HashMap<>();
        for (int i = 0; i < header.size(); i++) {
            String key = header.get(i).trim();
            if (!key.isEmpty() && columns.putIfAbsent(key, i) != null)
                throw new IllegalArgumentException("Duplicate header: " + key);
        }
        for (String column : COLUMNS) if (!columns.containsKey(column))
            throw new IllegalArgumentException("Missing sheet column: " + column + " (is this an HTML/login page?)");
        List<TradeRow> rows = new ArrayList<>();
        for (int n = 1; n < cells.size(); n++) {
            List<String> row = cells.get(n);
            if (row.stream().allMatch(String::isBlank)) continue;
            JsonObject object = new JsonObject();
            for (String column : COLUMNS) {
                int index = columns.get(column);
                object.addProperty(column, index < row.size() ? row.get(index) : "");
            }
            String key = object.get("tradeName").getAsString().trim();
            try { rows.add(TradeRow.read(key, object)); }
            catch (IllegalArgumentException e) { throw new IllegalArgumentException("Sheet row " + (n + 1) + ": " + e.getMessage(), e); }
        }
        return checked(rows);
    }

    private static List<TradeRow> checked(List<TradeRow> rows) {
        if (rows.size() > MAX_ROWS) throw new IllegalArgumentException("Too many trade rows: " + rows.size());
        Set<String> keys = new HashSet<>();
        for (TradeRow row : rows) if (!keys.add(row.tradeName()))
            throw new IllegalArgumentException("tradeName '" + row.tradeName() + "': duplicate key");
        return List.copyOf(rows);
    }

    public static String normalized(List<TradeRow> rows) {
        Gson gson = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
        JsonObject root = new JsonObject();
        for (TradeRow row : rows) root.add(row.tradeName(), gson.toJsonTree(row));
        return gson.toJson(root);
    }

    public static JsonElement strictJson(String json) {
        try (JsonReader reader = new JsonReader(new StringReader(json))) {
            reader.setLenient(false);
            JsonElement value = read(reader, "$", 0);
            if (reader.peek() != JsonToken.END_DOCUMENT) throw new IllegalArgumentException("Trailing JSON data");
            return value;
        } catch (IOException | IllegalStateException e) { throw new IllegalArgumentException("Invalid JSON: " + e.getMessage(), e); }
    }

    private static JsonElement read(JsonReader reader, String path, int depth) throws IOException {
        if (depth > 64) throw new IllegalArgumentException("JSON nesting exceeds 64 at " + path);
        return switch (reader.peek()) {
            case BEGIN_OBJECT -> {
                reader.beginObject(); JsonObject object = new JsonObject();
                while (reader.hasNext()) {
                    String key = reader.nextName();
                    if (object.has(key)) throw new IllegalArgumentException("Duplicate JSON key at " + path + "." + key);
                    object.add(key, read(reader, path + "." + key, depth + 1));
                }
                reader.endObject(); yield object;
            }
            case BEGIN_ARRAY -> {
                reader.beginArray(); JsonArray array = new JsonArray();
                while (reader.hasNext()) array.add(read(reader, path + "[" + array.size() + "]", depth + 1));
                reader.endArray(); yield array;
            }
            case STRING -> new JsonPrimitive(reader.nextString());
            case NUMBER -> new JsonPrimitive(new java.math.BigDecimal(reader.nextString()));
            case BOOLEAN -> new JsonPrimitive(reader.nextBoolean());
            case NULL -> { reader.nextNull(); yield JsonNull.INSTANCE; }
            default -> throw new IllegalArgumentException("Unexpected JSON at " + path);
        };
    }

    public static List<List<String>> csvRows(String input) {
        List<List<String>> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean quoted = false, closed = false;
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (quoted) {
                if (c == '"') {
                    if (i + 1 < input.length() && input.charAt(i + 1) == '"') { cell.append('"'); i++; }
                    else { quoted = false; closed = true; }
                } else cell.append(c);
            } else if (c == ',' || c == '\n' || c == '\r') {
                row.add(cell.toString()); cell.setLength(0); closed = false;
                if (c != ',') {
                    rows.add(List.copyOf(row)); row.clear();
                    if (c == '\r' && i + 1 < input.length() && input.charAt(i + 1) == '\n') i++;
                }
            } else if (c == '"' && cell.isEmpty() && !closed) { quoted = true; }
            else {
                if (closed || c == '"') throw new IllegalArgumentException("Malformed CSV near character " + i);
                cell.append(c);
            }
            if (rows.size() > MAX_ROWS + 1) throw new IllegalArgumentException("Too many CSV rows");
        }
        if (quoted) throw new IllegalArgumentException("Truncated CSV: unterminated quoted cell");
        if (!cell.isEmpty() || !row.isEmpty() || closed) { row.add(cell.toString()); rows.add(List.copyOf(row)); }
        return rows;
    }
}
