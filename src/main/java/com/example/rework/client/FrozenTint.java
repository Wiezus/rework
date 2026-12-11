package com.example.rework.client;

/** The bluish hue that frozen blocks add on top of the vanilla textures of the blocks they were made from. */
public final class FrozenTint {
    /** How far white is blended towards {@link #BLUE}: 0 = no hue, 1 = fully blue. "A little" is about 0.35. */
    public static final float STRENGTH = 0.5F;
    public static final int BLUE = 0x96BEFF;

    private FrozenTint() {}

    /**
     * Tint colour (0xRRGGBB) that the block model multiplies into the texture. Frozen block models mark all
     * of their faces with tint index 0. Change {@link #STRENGTH} to make the hue weaker or stronger
     * (the item tint in tools/gen_resources.py, ITEM_TINT, should be kept in step).
     */
    public static int hue(float strength) {
        int r = blend(0xFF, (BLUE >> 16) & 0xFF, strength);
        int g = blend(0xFF, (BLUE >> 8) & 0xFF, strength);
        int b = blend(0xFF, BLUE & 0xFF, strength);
        return (r << 16) | (g << 8) | b;
    }

    public static int color(int tintIndex) {
        return tintIndex == 0 ? hue(STRENGTH) : 0xFFFFFF;
    }

    private static int blend(int from, int to, float t) {
        return Math.round(from + (to - from) * t);
    }
}
