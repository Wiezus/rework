package com.example.rework.compat;

import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * Looks up the 26.4 "Deep Freeze" content by id instead of by Java field. The snapshot notes name the
 * features but do not publish every registry id, so each lookup has a safe fallback and can be switched
 * to a direct field reference (e.g. {@code Blocks.BRITTLE_ICE}) once you have confirmed it compiles.
 */
public final class IceCavesCompat {
    /** Entities that do not take the Freezing effect (Frostbite is documented as immune). */
    public static final TagKey<EntityType<?>> FREEZE_IMMUNE =
            TagKey.create(Registries.ENTITY_TYPE, Identifier.withDefaultNamespace("freeze_immune_entity_types"));

    private static Block brittleIce;

    private IceCavesCompat() {}

    /** Vanilla Brittle Ice. Falls back to plain ice if the id is not present. */
    public static Block brittleIce() {
        if (brittleIce == null) {
            Block block = BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace("brittle_ice"));
            brittleIce = block == Blocks.AIR ? Blocks.ICE : block;
        }
        return brittleIce;
    }

    /** Vanilla Freezing mob effect, if this game version has it. */
    public static Optional<Holder.Reference<MobEffect>> freezing() {
        return BuiltInRegistries.MOB_EFFECT.get(Identifier.withDefaultNamespace("freezing"));
    }
}
