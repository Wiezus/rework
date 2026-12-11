package com.example.rework.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** {@link FrozenBlock} for blocks with an axis (logs, stems, deepslate). The axis survives freezing and scraping. */
public class FrozenPillarBlock extends RotatedPillarBlock {
    public FrozenPillarBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        return FrostSurfaces.tryScrape(stack, state, level, pos, player, hand);
    }

    // Pick block (middle click). Declared for both the older and the newer vanilla signature; if neither
    // matches, middle click still works and simply gives the frozen block.
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return FrostSurfaces.pickStack(state, false);
    }

    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return FrostSurfaces.pickStack(state, includeData);
    }
}
