package com.example.rework.item;

import com.example.rework.block.FrostSurfaces;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Frost Crust item. Clicking a wooden or stony block freezes it and uses up one crust;
 * holding shift places the crust like Glow Lichen instead.
 */
public class FrostCrustItem extends BlockItem {

    public FrostCrustItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!context.isSecondaryUseActive()) {
            Level level = context.getLevel();
            BlockPos pos = context.getClickedPos();
            Player player = context.getPlayer();
            BlockState frozen = FrostSurfaces.frozenVersion(level.getBlockState(pos));
            if (frozen != null) {
                if (player != null && !player.getAbilities().mayBuild) {
                    return InteractionResult.FAIL;
                }
                if (level instanceof ServerLevel serverLevel) {
                    FrostSurfaces.freeze(serverLevel, pos, frozen);
                    context.getItemInHand().consume(1, player); // creative mode keeps the stack
                }
                return InteractionResult.SUCCESS;
            }
        }
        return super.useOn(context);
    }
}
