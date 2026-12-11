package com.example.rework.client;

import com.example.rework.block.FrostSurfaces;
import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public class ReworkClient implements ClientModInitializer {
    /**
     * One bluish hue for every frozen block (the model marks its faces tint index 0). Only color() is
     * overridden; colorInWorld() is expected to fall back to it, which avoids importing BlockAndTintGetter.
     */
    private static final BlockTintSource FROZEN_HUE = new BlockTintSource() {
        @Override
        public int color(BlockState state) {
            return 0xFF000000 | FrozenTint.color(0);
        }
    };

    @Override
    public void onInitializeClient() {
        Block[] frozen = FrostSurfaces.frozenBlocks().toArray(new Block[0]);
        BlockColorRegistry.register(List.of(FROZEN_HUE), frozen);
    }
}
