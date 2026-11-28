package com.ashley.ceconomy.trades;

import net.minecraft.nbt.CompoundTag;

/** 1.18.2 rules: fixed variation per set, fixed recovery toward starting price each minute. */
public final class DynamicTradePrice {
    private boolean initialized, dynamic, buyMode;
    private long starting, extremum;
    private double current, varyRate, stableRate;
    private int recoveryTicks;

    public void configure(TradeRow row) {
        boolean reset = !initialized;
        dynamic = row.dynamicPrice(); buyMode = row.buyMode(); starting = row.startingPrice();
        extremum = row.priceExtremum(); varyRate = row.priceVaryRate(); stableRate = row.priceStableRate();
        if (reset) current = starting;
        initialized = true;
        clamp();
    }

    public long price() { return dynamic ? Math.round(current) : starting; }
    public double current() { return current; }
    public int recoveryTicks() { return recoveryTicks; }
    public boolean dynamic() { return dynamic; }
    public void reset() { initialized = false; recoveryTicks = 0; }

    public void setFixed(long price) {
        initialized = true; dynamic = false; starting = price; current = price; extremum = price;
    }

    public long bulkPrice(int sets) {
        if (sets < 1 || sets > 1000) throw new IllegalArgumentException("sets must be between 1 and 1000");
        if (!dynamic) return Math.multiplyExact(starting, sets);
        double sum = 0, next = current;
        for (int i = 0; i < sets; i++) {
            sum += next;
            next = clampValue(next + (buyMode ? -varyRate : varyRate));
        }
        if (!Double.isFinite(sum) || sum >= Long.MAX_VALUE) throw new ArithmeticException("Bulk price overflow");
        return Math.round(sum);
    }

    public void traded(int sets) {
        if (dynamic) current = clampValue(current + (buyMode ? -varyRate : varyRate) * sets);
    }

    public boolean tick() {
        if (!dynamic) return false;
        if (++recoveryTicks < 1200) return false;
        recoveryTicks = 0;
        double previous = current;
        current = clampValue(current + (buyMode ? stableRate : -stableRate));
        return current != previous;
    }

    private double clampValue(double value) {
        return Math.max(buyMode ? extremum : starting, Math.min(buyMode ? starting : extremum, value));
    }
    private void clamp() { if (dynamic) current = clampValue(current); }

    public void save(CompoundTag tag) {
        tag.putBoolean("TradePriceInitialized", initialized);
        tag.putBoolean("IsDynamic", dynamic);
        tag.putLong("StartingPrice", starting); tag.putDouble("CurrentPrice", current);
        tag.putLong("Extremum", extremum); tag.putDouble("VaryRate", varyRate); tag.putDouble("StableRate", stableRate);
        tag.putInt("PriceRecoveryTicks", recoveryTicks);
    }

    public void load(CompoundTag tag, boolean buyMode, long fallbackPrice) {
        this.buyMode = buyMode;
        initialized = tag.contains("TradePriceInitialized") ? tag.getBoolean("TradePriceInitialized") :
                tag.contains("StartingPrice") || tag.contains("TradePrice");
        dynamic = tag.getBoolean("IsDynamic");
        starting = tag.contains("StartingPrice") ? tag.getLong("StartingPrice") : fallbackPrice;
        current = tag.contains("CurrentPrice") ? tag.getDouble("CurrentPrice") : starting;
        extremum = tag.contains("Extremum") ? tag.getLong("Extremum") : starting;
        varyRate = tag.getDouble("VaryRate"); stableRate = tag.getDouble("StableRate");
        recoveryTicks = Math.max(0, Math.min(1199, tag.getInt("PriceRecoveryTicks")));
        if (!Double.isFinite(current) || current < 0 || current > TradeRow.MAX_PRICE ||
                starting < 0 || starting > TradeRow.MAX_PRICE || extremum < 0 || extremum > TradeRow.MAX_PRICE ||
                !Double.isFinite(varyRate) || varyRate < 0 || !Double.isFinite(stableRate) || stableRate < 0) {
            reset(); dynamic = false; starting = Math.max(0, Math.min(TradeRow.MAX_PRICE, fallbackPrice)); current = starting;
        }
    }
}
