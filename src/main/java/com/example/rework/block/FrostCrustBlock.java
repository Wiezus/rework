package com.example.rework.block;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A thin crust that clings to any face of neighbouring solid blocks, like Glow Lichen, but every face has
 * its own growth stage: 0 = no crust there, 1 to {@link #MAX_STAGE} = increasingly dense. Placing more
 * crust on a face that already has some (by hand, or by a Frost Vent) grows that face one stage, so one
 * block can carry stage 3 below, stage 2 on the sides and stage 1 on top.
 * <p>
 * Faces are integer properties (4^6 = 4096 states) instead of booleans plus stages (which would be 46656).
 */
public class FrostCrustBlock extends Block {
    public static final int MAX_STAGE = 3;

    public static final Map<Direction, IntegerProperty> STAGES = new EnumMap<>(Direction.class);

    static {
        for (Direction direction : Direction.values()) {
            STAGES.put(direction, IntegerProperty.create(direction.getName(), 0, MAX_STAGE));
        }
    }

    /** One 1/16-thick plate per face, combined for every set of faces (bit i = Direction with ordinal i). */
    private static final VoxelShape[] SHAPES = new VoxelShape[64];

    static {
        VoxelShape[] plates = new VoxelShape[6];
        plates[Direction.DOWN.ordinal()] = Block.box(0, 0, 0, 16, 1, 16);
        plates[Direction.UP.ordinal()] = Block.box(0, 15, 0, 16, 16, 16);
        plates[Direction.NORTH.ordinal()] = Block.box(0, 0, 0, 16, 16, 1);
        plates[Direction.SOUTH.ordinal()] = Block.box(0, 0, 15, 16, 16, 16);
        plates[Direction.WEST.ordinal()] = Block.box(0, 0, 0, 1, 16, 16);
        plates[Direction.EAST.ordinal()] = Block.box(15, 0, 0, 16, 16, 16);
        for (int mask = 0; mask < 64; mask++) {
            VoxelShape shape = Shapes.empty();
            for (int i = 0; i < 6; i++) {
                if ((mask & (1 << i)) != 0) {
                    shape = Shapes.or(shape, plates[i]);
                }
            }
            SHAPES[mask] = shape;
        }
    }

    public FrostCrustBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        for (Direction direction : Direction.values()) {
            builder.add(STAGES.get(direction));
        }
    }

    // ------------------------------------------------------------------ helpers

    /** Growth stage on {@code face}: 0 when there is no crust there. */
    public static int stage(BlockState state, Direction face) {
        return state.getValue(STAGES.get(face));
    }

    public static boolean hasAnyFace(BlockState state) {
        for (Direction direction : Direction.values()) {
            if (stage(state, direction) > 0) {
                return true;
            }
        }
        return false;
    }

    private static boolean canAttach(BlockGetter level, BlockPos pos, Direction face) {
        BlockPos neighbour = pos.relative(face);
        return level.getBlockState(neighbour).isFaceSturdy(level, neighbour, face.getOpposite());
    }

    // ------------------------------------------------------------------ placement

    /**
     * The state after adding one crust to {@code face} of the cell at {@code pos}: a new face starts at stage 1,
     * an existing face grows one stage. Null when the face has nothing to cling to or is already at the top stage.
     */
    public BlockState getStateForPlacement(BlockState current, BlockGetter level, BlockPos pos, Direction face) {
        if (!canAttach(level, pos, face)) {
            return null;
        }
        BlockState base = current.is(this) ? current : defaultBlockState();
        int stage = stage(base, face);
        if (stage >= MAX_STAGE) {
            return null;
        }
        return base.setValue(STAGES.get(face), stage + 1);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        BlockState current = context.getLevel().getBlockState(pos);
        // The face you clicked comes first (clicking a floor adds to this cell's bottom face);
        // after that the directions you are looking towards, like Glow Lichen.
        List<Direction> order = new ArrayList<>(7);
        if (!context.replacingClickedOnBlock()) {
            order.add(context.getClickedFace().getOpposite());
        }
        for (Direction direction : context.getNearestLookingDirections()) {
            if (!order.contains(direction)) {
                order.add(direction);
            }
        }
        for (Direction direction : order) {
            BlockState placed = getStateForPlacement(current, context.getLevel(), pos, direction);
            if (placed != null) {
                return placed;
            }
        }
        return null;
    }

    /** More crust may be placed into an existing crust cell while any face can still grow. */
    @Override
    protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        if (context.getItemInHand().is(this.asItem()) && !context.isSecondaryUseActive()) {
            for (Direction direction : Direction.values()) {
                int stage = stage(state, direction);
                if (stage < MAX_STAGE && canAttach(context.getLevel(), context.getClickedPos(), direction)) {
                    return true;
                }
            }
        }
        return super.canBeReplaced(state, context);
    }

    // ------------------------------------------------------------------ survival and shape

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        boolean any = false;
        for (Direction direction : Direction.values()) {
            if (stage(state, direction) > 0) {
                if (!canAttach(level, pos, direction)) {
                    return false;
                }
                any = true;
            }
        }
        return any;
    }

    /** A face whose support disappears falls off; the block vanishes when its last face does. */
    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
                                     Direction directionToNeighbour, BlockPos neighbourPos, BlockState neighbourState,
                                     RandomSource random) {
        if (stage(state, directionToNeighbour) == 0
                || neighbourState.isFaceSturdy(level, neighbourPos, directionToNeighbour.getOpposite())) {
            return state;
        }
        BlockState removed = state.setValue(STAGES.get(directionToNeighbour), 0);
        return hasAnyFace(removed) ? removed : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int mask = 0;
        for (Direction direction : Direction.values()) {
            if (stage(state, direction) > 0) {
                mask |= 1 << direction.ordinal();
            }
        }
        return SHAPES[mask];
    }
}
