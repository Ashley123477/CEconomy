package com.ashley.ceconomy.api.general;


import net.minecraft.client.gui.screens.Screen;

import java.util.Random;

/** Use this class for complicated math functions. */
public class MathHelper {

    public static final Random random = new Random();

    /** @param startingValue The number to start the array with. */
    public static int[] getCountingArray (int startingValue, int endingValue) {

        if (endingValue < startingValue) {
            return new int[]{};
        }

        int length = endingValue - startingValue;

        int[] array = new int[length + 1];

        for (int i = 0; i < array.length; i++) {
            array[i] = startingValue + i;
        }

        return array;
    }

    /** Used to determine if a specified value can be added. */
    public static int getAmountToAdd (int startingValue, int amountToAdd, int maxAmount) {

        if (startingValue + amountToAdd > maxAmount) {
            return 0;
        }

        return amountToAdd;
    }

    /** Used to determine how much is left. */
    public static int getAmountToFill (int startingValue, int amountToAdd, int maxAmount) {

        if (startingValue + amountToAdd > maxAmount) {
            return maxAmount - startingValue;
        }

        return 0;
    }

    /** @param value The old value you want to scale. */
    public static int scaleInt (int value, int maxValue, int desiredMaxScale) {
        float f = value * (float) desiredMaxScale / maxValue;
        return (int) f;
    }

    /**
     * @param defaultValue The default value.
     * @param shiftValue The new value when the shift key is down.
     * @param ctrlValue The new value when the ctrl key is down.
     * @param bothValue  The new value when the both keys are down.
     * @return An int based on what keys are down.
     */
    public static int getShiftCtrlInt (int defaultValue, int shiftValue, int ctrlValue, int bothValue) {

        int i = defaultValue;

        boolean s = Screen.hasShiftDown();
        boolean c = Screen.hasControlDown();

        if (s) i = shiftValue;
        if (c) i = ctrlValue;
        if (s && c) i = bothValue;

        return i;
    }

    /** @param percent The percentage chance of rolling true. */
    public static boolean rollChance(double percent) {
        return (random.nextDouble() * 100) <= percent;
    }

    /** @param min The minimum value of the range. */
    public static float randomRange(float min, float max) {
        return min + (float)Math.random() * (max - min);
    }

    /** @param value The value to clamp. */
    public static long clamp(long value, long min, long max) {
        return value < min ? min : Math.min(value, max);
    }
}