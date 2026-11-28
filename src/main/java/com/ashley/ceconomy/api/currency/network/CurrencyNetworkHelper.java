package com.ashley.ceconomy.api.currency.network;

import com.ashley.ceconomy.api.location.Location;
import com.ashley.ceconomy.main.CEconomyMain;
import com.ashley.ceconomy.api.currency.inventory.ICurrencyInventoryBlock;
import com.ashley.ceconomy.api.general.CurrencyNetworkScanner;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayList;
import java.util.List;

public class CurrencyNetworkHelper {

    public static ICurrencyInventoryBlock getConnectedBankWithLeastCurrency(Location location) {
        List<ICurrencyNetworkBank> connectedBanks = getConnectedBanks(location);

        ICurrencyInventoryBlock selectedBank = null;
        long leastCurrency = Long.MAX_VALUE;

        for (ICurrencyNetworkBank bank : connectedBanks) {
            if (bank instanceof ICurrencyInventoryBlock currencyBlock) {
                long currency = currencyBlock.getCurrencyInventory().getCurrency();
                if (CEconomyMain.isDebugMode()) {
                    System.out.println("[DEBUG] Bank at location: " + bank + " has currency: " + currency);
                }
                if (currency < leastCurrency) {
                    selectedBank = currencyBlock;
                    leastCurrency = currency;
                }
            }
        }

        if (selectedBank == null) {
            if (CEconomyMain.isDebugMode()) {
                System.out.println("[DEBUG] No connected bank with available currency.");
            }
        } else {
            if (CEconomyMain.isDebugMode()) {
                System.out.println("[DEBUG] Selected bank with least currency: " + leastCurrency);
            }
        }

        return selectedBank;
    }


    public static ICurrencyInventoryBlock getConnectedBankWithMostCurrency(Location location) {
        List<ICurrencyNetworkBank> connectedBanks = getConnectedBanks(location);

        ICurrencyInventoryBlock selectedBank = null;
        long mostCurrency = -1;

        for (ICurrencyNetworkBank bank : connectedBanks) {
            if (bank instanceof ICurrencyInventoryBlock currencyBlock) {
                long currency = currencyBlock.getCurrencyInventory().getCurrency();
                if (CEconomyMain.isDebugMode()) {
                    System.out.println("[DEBUG] Bank at location: " + bank + " has currency: " + currency);
                }
                if (currency > mostCurrency) {
                    selectedBank = currencyBlock;
                    mostCurrency = currency;
                    if (CEconomyMain.isDebugMode()) {
                        System.out.println("[DEBUG] New bank selected with most currency: " + mostCurrency);
                    }
                }
            } else {
                if (CEconomyMain.isDebugMode()) {
                    System.out.println("[DEBUG] Found bank, but it does not implement ICurrencyInventoryBlock: " + bank);
                }
            }
        }

        if (selectedBank == null) {
            if (CEconomyMain.isDebugMode()) {
                System.out.println("[DEBUG] No connected bank with currency found.");
            }
        } else {
            if (CEconomyMain.isDebugMode()) {
                System.out.println("[DEBUG] Selected bank with most currency: " + mostCurrency);
            }
        }

        return selectedBank;
    }

    public static List<ICurrencyNetworkBank> getConnectedBanks(Location location) {
        List<ICurrencyNetworkBank> connectedBanks = new ArrayList<>();

        CurrencyNetworkScanner scanner = new CurrencyNetworkScanner(location, location.getBlockState());
        scanner.scan(location, false); // Start the scan manually

        if (CEconomyMain.isDebugMode()) {
            System.out.println("[DEBUG] Scanning network for connected banks from location: " + location);
        }
        for (Location collectedLocation : scanner.getCollectedLocations()) {
            if (CEconomyMain.isDebugMode()) {
                System.out.println("[DEBUG] Found connected location: " + collectedLocation);
            }
            BlockEntity blockEntity = collectedLocation.getBlockEntity();
            if (blockEntity instanceof ICurrencyNetworkBank bank) {
                connectedBanks.add(bank);
                if (CEconomyMain.isDebugMode()) {
                    System.out.println("[DEBUG] Added connected bank: " + bank + " at " + collectedLocation);
                }
            } else {
                if (CEconomyMain.isDebugMode()) {
                    System.out.println("[DEBUG] Location is not a bank: " + blockEntity);
                }
            }
        }
        if (CEconomyMain.isDebugMode()) {
            System.out.println("[DEBUG] Total connected banks found: " + connectedBanks.size());
        }
        return connectedBanks;
    }



    public static boolean canConnectInDirection(ICurrencyNetwork currencyNetwork, Direction direction) {
        for (Direction dir : currencyNetwork.getConnectedDirections()) {
            if (CEconomyMain.isDebugMode()) {
                System.out.println("[DEBUG] Checking connection direction: " + dir);
            }
            if (dir.equals(direction)) {
                if (CEconomyMain.isDebugMode()) {
                    System.out.println("[DEBUG] Connection valid in direction: " + direction);
                }
                return true;
            }
        }
        if (CEconomyMain.isDebugMode()) {
            System.out.println("[DEBUG] No valid connection in direction: " + direction);
        }
        return false;
    }

}
