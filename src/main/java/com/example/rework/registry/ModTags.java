package com.example.rework.registry;

import com.example.rework.Rework;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;

public final class ModTags {
    /** Blocks that keep a Frost Vent dormant when face-adjacent (lit campfires, torches, magma, lava). */
    public static final TagKey<Block> HEAT_SOURCES = block("heat_sources");
    /** Floors a Frost Vent may be generated on. */
    public static final TagKey<Block> VENT_BASES = block("vent_bases");
    /** Wood and stony blocks the Frost Crust is allowed to spread onto. */
    public static final TagKey<Block> CRUST_SURFACES = block("crust_surfaces");
    /** Every frozen block (the {@code frozen_*} blocks and Frosted Calcite). Data-driven: datapacks and other mods may add to it. */
    public static final TagKey<Block> FROZEN = block("frozen");
    public static final TagKey<Block> CALCITE_FAMILY = block("calcite_family");
    public static final TagKey<Block> DEEPSLATE_FAMILY = block("deepslate_family");

    /** Biomes treated as "Ice Caves". Vanilla has no such biome, so this is the hook for yours. */
    public static final TagKey<Biome> ICE_CAVES = TagKey.create(Registries.BIOME, Rework.id("ice_caves"));

    private ModTags() {}

    private static TagKey<Block> block(String name) {
        return TagKey.create(Registries.BLOCK, Rework.id(name));
    }
}
