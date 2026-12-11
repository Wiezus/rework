package com.example.rework;

import com.example.rework.registry.ModTags;
import com.example.rework.registry.Registrar;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

public class ReworkFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        Registrar registrar = Rework.createRegistrar();
        registrar.flush(new Registrar.Sink() {
            @Override
            public <T> void accept(Registry<T> registry, Identifier id, T value) {
                Registry.register(registry, id, value);
            }
        });

        // Add the vent cluster to every biome in the #rework:ice_caves tag.
        BiomeModifications.addFeature(
                BiomeSelectors.tag(ModTags.ICE_CAVES),
                GenerationStep.Decoration.UNDERGROUND_DECORATION,
                ResourceKey.create(Registries.PLACED_FEATURE, Rework.id("frost_vent_cluster")));
    }
}
