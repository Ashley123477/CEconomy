package com.ashley.ceconomy.trades;

import com.google.gson.JsonObject;
import java.math.BigDecimal;

public record TradeRow(String tradeName, boolean buyMode, boolean adminMode, String stackForSale,
                       int amount, boolean dynamicPrice, long startingPrice, long priceExtremum,
                       double priceVaryRate, double priceStableRate) {
    public static final long MAX_PRICE = 9_000_000_000_000_000L;

    public static TradeRow read(String name, JsonObject row) {
        try {
            if (name == null || !name.matches("[A-Za-z0-9_.:-]{1,256}"))
                throw new IllegalArgumentException("tradeName must be a nonempty key (letters, digits, _, ., :, -)");
            TradeRow result = new TradeRow(name, bool(row, "buyMode", null), bool(row, "adminMode", null),
                    required(row, "stackForSale"), Math.toIntExact(integer(row, "amount")),
                    bool(row, "dynamicPrice", false), integer(row, "startingPrice"),
                    integer(row, "priceExtremum"), number(row, "priceVaryRate", null),
                    number(row, "priceStableRate", 0.0));
            if (result.amount < 1 || result.amount > 1_000_000)
                throw new IllegalArgumentException("amount must be between 1 and 1000000");
            if (result.startingPrice < 0 || result.startingPrice > MAX_PRICE ||
                    result.priceExtremum < 0 || result.priceExtremum > MAX_PRICE)
                throw new IllegalArgumentException("prices must be between 0 and " + MAX_PRICE);
            if (result.priceVaryRate < 0 || result.priceStableRate < 0 ||
                    result.priceVaryRate > MAX_PRICE || result.priceStableRate > MAX_PRICE)
                throw new IllegalArgumentException("price rates must be finite, nonnegative and <= " + MAX_PRICE);
            if (result.dynamicPrice && (result.buyMode ? result.priceExtremum > result.startingPrice :
                    result.priceExtremum < result.startingPrice))
                throw new IllegalArgumentException("dynamic priceExtremum must be <= startingPrice in buyMode, >= otherwise");
            return result;
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("tradeName '" + name + "': " + e.getMessage(), e);
        }
    }

    private static String required(JsonObject row, String key) {
        if (!row.has(key) || row.get(key).isJsonNull() || !row.get(key).isJsonPrimitive())
            throw new IllegalArgumentException(key + " is required");
        String text = row.get(key).getAsString().trim();
        if (text.isEmpty()) throw new IllegalArgumentException(key + " is required");
        return text;
    }

    private static boolean bool(JsonObject row, String key, Boolean fallback) {
        if (!row.has(key) || row.get(key).isJsonNull() || row.get(key).getAsString().isBlank()) {
            if (fallback != null) return fallback;
            throw new IllegalArgumentException(key + " is required");
        }
        String value = required(row, key);
        if (value.equalsIgnoreCase("true")) return true;
        if (value.equalsIgnoreCase("false")) return false;
        throw new IllegalArgumentException(key + " must be true or false");
    }

    private static long integer(JsonObject row, String key) {
        try { return new BigDecimal(required(row, key)).longValueExact(); }
        catch (ArithmeticException | NumberFormatException e) {
            throw new IllegalArgumentException(key + " must be an exact integer");
        }
    }

    private static double number(JsonObject row, String key, Double fallback) {
        if ((!row.has(key) || row.get(key).isJsonNull() || row.get(key).getAsString().isBlank()) && fallback != null)
            return fallback;
        double value;
        try { value = Double.parseDouble(required(row, key)); }
        catch (NumberFormatException e) { throw new IllegalArgumentException(key + " must be a number"); }
        if (!Double.isFinite(value)) throw new IllegalArgumentException(key + " must be finite");
        return value;
    }
}
