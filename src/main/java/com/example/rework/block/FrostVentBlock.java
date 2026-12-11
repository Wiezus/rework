package com.example.rework.block;

import com.example.rework.compat.IceCavesCompat;
import com.example.rework.registry.ModBlocks;
import com.example.rework.registry.ModTags;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Switches between two states, re-evaluated every 1-2 seconds:
 * <ul>
 *   <li>CHILLING - turns nearby water sources into vanilla Brittle Ice and applies the Freezing effect to
 *       nearby creatures; on random ticks it also spreads {@link FrostCrustBlock} and freezes nearby blocks.</li>
 *   <li>DORMANT  - only steams.</li>
 * </ul>
 * It chills only when ALL of these hold: ambient light is at or below {@link #LIGHT_THRESHOLD}, no face-adjacent
 * block is a heat source, and the block directly beneath it is not receiving redstone power.
 */
public class FrostVentBlock extends Block {
    public static final EnumProperty<VentMode> MODE = EnumProperty.create("mode", VentMode.class);

    /** Ambient light above this value puts the vent to sleep. */
    public static final int LIGHT_THRESHOLD = 5;
    public static final int FREEZE_RADIUS = 4;
    public static final int SPREAD_RADIUS = 4;
    public static final int FREEZE_BLOCK_RADIUS = 5;
    public static final int FREEZE_AURA_RADIUS = 3;
    private static final int FREEZE_AURA_TICKS = 60;

    private static final int MAX_FREEZES_PER_TICK = 2;
    private static final int FREEZE_SAMPLES = 24;
    // Crust growth and block freezing happen on RANDOM ticks, so the gamerule randomTickSpeed scales them.
    // One random tick of a vent is rare (about once a minute at the default speed), so each one does a batch.
    private static final int SPREAD_SAMPLES = 24;
    private static final int MAX_CRUST_PER_RANDOM_TICK = 4;
    private static final int BLOCK_FREEZE_SAMPLES = 32;
    private static final int MAX_BLOCK_FREEZES_PER_RANDOM_TICK = 3;
    private static final int TICK_DELAY_MIN = 20;
    private static final int TICK_DELAY_VARIANCE = 20;

    public FrostVentBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(MODE, VentMode.CHILLING));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(MODE);
    }

    // ---------------------------------------------------------------- ticking

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        if (!level.isClientSide() && !oldState.is(this)) {
            level.scheduleTick(pos, this, nextDelay(level.getRandom()));
        }
    }

    /**
     * Random ticks (speed set by the randomTickSpeed gamerule) drive the slow growth: a chilling vent
     * spreads Frost Crust and freezes wooden and stony blocks around it. They also restart the scheduled-tick
     * loop for vents that lost it (blocks placed during world generation never get onPlace).
     */
    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!level.getBlockTicks().hasScheduledTick(pos, this)) {
            level.scheduleTick(pos, this, nextDelay(random));
        }
        if (state.getValue(MODE) == VentMode.CHILLING) {
            spreadCrust(level, pos, random);
            freezeBlocks(level, pos, random);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        VentMode wanted = evaluate(level, pos);

        if (state.getValue(MODE) != wanted) {
            state = state.setValue(MODE, wanted);
            level.setBlock(pos, state, Block.UPDATE_ALL);
            level.playSound(null, pos,
                    SoundEvents.FIRE_EXTINGUISH,
                    SoundSource.BLOCKS, 0.5F, wanted == VentMode.DORMANT ? 1.0F : 1.6F);
        }

        if (wanted == VentMode.CHILLING) {
            freezeWater(level, pos, random);
            applyFreezingAura(level, pos);
        }

        level.scheduleTick(pos, this, nextDelay(random));
    }

    private static int nextDelay(RandomSource random) {
        return TICK_DELAY_MIN + random.nextInt(TICK_DELAY_VARIANCE);
    }

    // ------------------------------------------------------------- conditions

    public static VentMode evaluate(ServerLevel level, BlockPos pos) {
        if (isPoweredBeneath(level, pos)) {
            return VentMode.DORMANT;
        }
        if (hasAdjacentHeat(level, pos)) {
            return VentMode.DORMANT;
        }
        if (ambientLight(level, pos) > LIGHT_THRESHOLD) {
            return VentMode.DORMANT;
        }
        return VentMode.CHILLING;
    }

    /** True when the block under the vent receives redstone power (from any side, direct or via wire). */
    static boolean isPoweredBeneath(ServerLevel level, BlockPos pos) {
        return level.hasNeighborSignal(pos.below());
    }

    /**
     * The vent is an opaque cube, so its own cell is always dark. Ambient light is the brightest
     * of its six neighbouring cells (block light or sky light, whichever is higher).
     */
    static int ambientLight(ServerLevel level, BlockPos pos) {
        int best = 0;
        for (Direction direction : Direction.values()) {
            best = Math.max(best, level.getMaxLocalRawBrightness(pos.relative(direction)));
        }
        return best;
    }

    static boolean hasAdjacentHeat(ServerLevel level, BlockPos pos) {
        for (Direction direction : Direction.values()) {
            BlockPos neighbour = pos.relative(direction);
            BlockState neighbourState = level.getBlockState(neighbour);
            if (neighbourState.is(ModTags.HEAT_SOURCES) && isLitIfLightable(neighbourState)) {
                return true;
            }
            // Catches flowing lava as well as source blocks.
            if (level.getFluidState(neighbour).is(FluidTags.LAVA)) {
                return true;
            }
        }
        return false;
    }

    /** An unlit campfire is not a heat source; blocks without a LIT property always count. */
    private static boolean isLitIfLightable(BlockState state) {
        return !state.hasProperty(BlockStateProperties.LIT) || state.getValue(BlockStateProperties.LIT);
    }

    // ---------------------------------------------------------------- effects

    private static void spreadCrust(ServerLevel level, BlockPos origin, RandomSource random) {
        int grown = 0;
        for (int i = 0; i < SPREAD_SAMPLES && grown < MAX_CRUST_PER_RANDOM_TICK; i++) {
            BlockPos target = origin.offset(
                    random.nextInt(SPREAD_RADIUS * 2 + 1) - SPREAD_RADIUS,
                    random.nextInt(SPREAD_RADIUS * 2 + 1) - SPREAD_RADIUS,
                    random.nextInt(SPREAD_RADIUS * 2 + 1) - SPREAD_RADIUS);
            if (target.equals(origin) || !level.hasChunkAt(target)) {
                continue;
            }
            BlockState current = level.getBlockState(target);
            if (!current.isAir() && !current.is(ModBlocks.FROST_CRUST)) {
                continue;
            }

            List<Direction> faces = new ArrayList<>(List.of(Direction.values()));
            for (int k = faces.size() - 1; k > 0; k--) {
                Collections.swap(faces, k, random.nextInt(k + 1));
            }
            for (Direction face : faces) {
                BlockState surface = level.getBlockState(target.relative(face));
                if (!surface.is(ModTags.CRUST_SURFACES) && !FrostSurfaces.isFrozen(surface)) {
                    continue; // crust only clings to wood and stony blocks (frozen ones included)
                }
                BlockState placed = ModBlocks.FROST_CRUST.getStateForPlacement(current, level, target, face);
                if (placed != null) {
                    level.setBlock(target, placed, Block.UPDATE_ALL);
                    grown++; // one new face (or one growth stage) per sampled cell
                    break;
                }
            }
        }
    }

    /** Freezes exposed wooden and stony blocks near the vent (planks, logs, stone, deepslate, calcite...). */
    private static void freezeBlocks(ServerLevel level, BlockPos origin, RandomSource random) {
        int frozen = 0;
        int radiusSq = FREEZE_BLOCK_RADIUS * FREEZE_BLOCK_RADIUS;
        for (int i = 0; i < BLOCK_FREEZE_SAMPLES && frozen < MAX_BLOCK_FREEZES_PER_RANDOM_TICK; i++) {
            int dx = random.nextInt(FREEZE_BLOCK_RADIUS * 2 + 1) - FREEZE_BLOCK_RADIUS;
            int dy = random.nextInt(FREEZE_BLOCK_RADIUS * 2 + 1) - FREEZE_BLOCK_RADIUS;
            int dz = random.nextInt(FREEZE_BLOCK_RADIUS * 2 + 1) - FREEZE_BLOCK_RADIUS;
            if (dx * dx + dy * dy + dz * dz > radiusSq) {
                continue;
            }
            BlockPos target = origin.offset(dx, dy, dz);
            if (target.equals(origin) || !level.hasChunkAt(target)) {
                continue;
            }
            BlockState frozenState = FrostSurfaces.frozenVersion(level.getBlockState(target));
            if (frozenState == null || !isExposed(level, target)) {
                continue; // only blocks with a face open to air freeze, so the ice spreads over surfaces
            }
            FrostSurfaces.freeze(level, target, frozenState);
            frozen++;
        }
    }

    private static boolean isExposed(ServerLevel level, BlockPos pos) {
        for (Direction direction : Direction.values()) {
            if (level.getBlockState(pos.relative(direction)).isAir()) {
                return true;
            }
        }
        return false;
    }

    private static void freezeWater(ServerLevel level, BlockPos origin, RandomSource random) {
        int frozen = 0;
        int radiusSq = FREEZE_RADIUS * FREEZE_RADIUS;
        for (int i = 0; i < FREEZE_SAMPLES && frozen < MAX_FREEZES_PER_TICK; i++) {
            int dx = random.nextInt(FREEZE_RADIUS * 2 + 1) - FREEZE_RADIUS;
            int dy = random.nextInt(FREEZE_RADIUS * 2 + 1) - FREEZE_RADIUS;
            int dz = random.nextInt(FREEZE_RADIUS * 2 + 1) - FREEZE_RADIUS;
            if (dx * dx + dy * dy + dz * dz > radiusSq) {
                continue;
            }
            BlockPos target = origin.offset(dx, dy, dz);
            if (!level.hasChunkAt(target)) {
                continue;
            }
            BlockState state = level.getBlockState(target);
            // Only free-standing water sources; waterlogged blocks and flowing water are left alone.
            if (state.is(Blocks.WATER) && state.getFluidState().isSource()) {
                // Vanilla 26.4 Brittle Ice: cracks and breaks once something stands on it.
                level.setBlock(target, IceCavesCompat.brittleIce().defaultBlockState(), Block.UPDATE_ALL);
                level.playSound(null, target, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.4F, 1.8F);
                frozen++;
            }
        }
    }

    /**
     * Applies 26.4's Freezing effect to living things standing close to a chilling vent. Entities in
     * {@code #minecraft:freeze_immune_entity_types} (the Frostbite among them) are skipped, and the
     * effect is refreshed every tick cycle so it lapses about 3 seconds after leaving or after the
     * vent goes dormant. Leather armour protection is handled by vanilla.
     */
    private static void applyFreezingAura(ServerLevel level, BlockPos pos) {
        IceCavesCompat.freezing().ifPresent(effect -> {
            Vec3 centre = Vec3.atCenterOf(pos);
            AABB box = new AABB(pos).inflate(FREEZE_AURA_RADIUS);
            double radiusSq = FREEZE_AURA_RADIUS * FREEZE_AURA_RADIUS;
            for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, box,
                    e -> !e.isSpectator() && !BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(e.getType()).is(IceCavesCompat.FREEZE_IMMUNE))) {
                if (entity.distanceToSqr(centre) <= radiusSq) {
                    entity.addEffect(new MobEffectInstance(effect, FREEZE_AURA_TICKS, 0, true, true));
                }
            }
        });
    }

    // -------------------------------------------------------------- particles

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        double x = pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.6;
        double y = pos.getY() + 1.02;
        double z = pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.6;
        if (state.getValue(MODE) == VentMode.DORMANT) {
            if (random.nextInt(3) == 0) {
                level.addParticle(ParticleTypes.CLOUD, x, y, z, 0.0, 0.04, 0.0);
            }
        } else if (random.nextInt(6) == 0) {
            level.addParticle(ParticleTypes.SNOWFLAKE, x, y, z, 0.0, 0.02, 0.0);
        }
    }
}
