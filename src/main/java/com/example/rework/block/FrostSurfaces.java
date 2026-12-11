package com.example.rework.block;

import com.example.rework.registry.ModTags;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * Bookkeeping for "frozen" blocks: the icy variant of a wooden or stony block, made by clicking the
 * original with Frost Crust and undone by scraping it with an axe.
 */
public final class FrostSurfaces {
    private static final Map<Block, Block> FROZEN_OF = new HashMap<>();
    private static final Map<Block, Block> ORIGINAL_OF = new HashMap<>();

    private FrostSurfaces() {}

    /** Called once per pair while blocks are registered. */
    public static void link(Block original, Block frozen) {
        FROZEN_OF.put(original, frozen);
        ORIGINAL_OF.put(frozen, original);
    }

    /** Every frozen block registered so far (used by the client to tint them). */
    public static java.util.Collection<Block> frozenBlocks() {
        return ORIGINAL_OF.keySet();
    }

    public static boolean isFrozen(BlockState state) {
        return state.is(ModTags.FROZEN);
    }

    /** The frozen version of {@code state} (same axis etc.), or null when this block cannot be frozen. */
    public static BlockState frozenVersion(BlockState state) {
        Block frozen = FROZEN_OF.get(state.getBlock());
        return frozen == null ? null : copyState(state, frozen);
    }

    /** The original version of a frozen {@code state}, or null when it is not frozen. */
    public static BlockState originalVersion(BlockState state) {
        Block original = ORIGINAL_OF.get(state.getBlock());
        return original == null ? null : copyState(state, original);
    }

    /** Carries over every property both blocks have (e.g. a log's axis). */
    private static BlockState copyState(BlockState from, Block to) {
        BlockState result = to.defaultBlockState();
        for (Property<?> property : from.getProperties()) {
            result = copyProperty(from, result, property);
        }
        return result;
    }

    private static <T extends Comparable<T>> BlockState copyProperty(BlockState from, BlockState to, Property<T> property) {
        return to.hasProperty(property) ? to.setValue(property, from.getValue(property)) : to;
    }

    /**
     * What middle-click ("pick block") gives for a frozen block: the plain original block, or with Ctrl
     * ({@code includeData}) the frozen block itself, so the frozen state can be duplicated.
     */
    public static ItemStack pickStack(BlockState state, boolean includeData) {
        BlockState original = originalVersion(state);
        return new ItemStack(includeData || original == null ? state.getBlock() : original.getBlock());
    }

    /** Freezes the block at {@code pos}. Server side only. */
    public static void freeze(ServerLevel level, BlockPos pos, BlockState frozen) {
        level.setBlock(pos, frozen, Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.6F, 1.7F);
        level.sendParticles(ParticleTypes.SNOWFLAKE,
                pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 12, 0.4, 0.4, 0.4, 0.02);
    }

    /**
     * Shared by every frozen block's {@code useItemOn}: an axe scrapes the ice off and gives back the
     * original block. Anything else falls through to normal interaction.
     */
    public static InteractionResult tryScrape(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand) {
        if (!stack.is(ItemTags.AXES)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        BlockState original = originalVersion(state);
        if (original == null) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.setBlock(pos, original, Block.UPDATE_ALL);
            serverLevel.playSound(null, pos, SoundEvents.AXE_SCRAPE, SoundSource.BLOCKS, 1.0F, 1.0F);
            serverLevel.sendParticles(ParticleTypes.SNOWFLAKE,
                    pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 10, 0.4, 0.4, 0.4, 0.05);
            stack.hurtAndBreak(1, player,
                    hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
        }
        return InteractionResult.SUCCESS;
    }
}
