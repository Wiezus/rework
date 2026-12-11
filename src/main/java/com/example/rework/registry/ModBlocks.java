package com.example.rework.registry;

import com.example.rework.Rework;
import com.example.rework.block.FrostCrustBlock;
import com.example.rework.block.FrostSurfaces;
import com.example.rework.block.FrostVentBlock;
import com.example.rework.block.FrozenBlock;
import com.example.rework.block.FrozenPillarBlock;
import com.example.rework.item.FrostCrustItem;
import java.util.function.BiFunction;
import java.util.function.Function;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.MapColor;

public final class ModBlocks {
    public static FrostVentBlock FROST_VENT;
    public static FrostCrustBlock FROST_CRUST;

    private ModBlocks() {}

    public static void register(Registrar r) {
        FROST_VENT = add(r, "frost_vent",
                Properties.of()
                        .mapColor(MapColor.ICE)
                        .strength(1.5F, 3.0F)
                        .requiresCorrectToolForDrops()
                        .randomTicks(),
                FrostVentBlock::new);

        FROST_CRUST = add(r, "frost_crust",
                Properties.of()
                        .mapColor(MapColor.ICE)
                        .replaceable()
                        .noCollision()
                        .strength(0.2F),
                FrostCrustBlock::new, FrostCrustItem::new);

        // Every freezable block gets a generated "frozen_*" twin.
        for (String id : FROZEN_SURFACES) {
            Block original = BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(id));
            if (original == Blocks.AIR) {
                continue; // id does not exist in this game version
            }
            // a little slippery, like frost on the surface (ice is 0.98, normal blocks 0.6)
            BlockBehaviour.Properties props = Properties.ofFullCopy(original).friction(0.8F);
            Block frozen;
            if (original.defaultBlockState().hasProperty(BlockStateProperties.AXIS)) {
                frozen = add(r, "frozen_" + id, props, FrozenPillarBlock::new);
            } else {
                frozen = add(r, "frozen_" + id, props, FrozenBlock::new);
            }
            FrostSurfaces.link(original, frozen);
        }
    }

    /**
     * Vanilla blocks that Frost Crust can freeze Each one gets a
     * block called {@code frozen_<id>}. Keep in step with FROZEN in tools/gen_resources.py.
     */
    private static final String[] FROZEN_SURFACES = buildFrozenSurfaces();

    private static String[] buildFrozenSurfaces() {
        java.util.List<String> ids = new java.util.ArrayList<>();
        for (String wood : new String[] {"oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove",
                "cherry", "pale_oak"}) {
            ids.add(wood + "_planks");
            ids.add(wood + "_log");
            ids.add("stripped_" + wood + "_log");
        }
        for (String fungus : new String[] {"crimson", "warped"}) {
            ids.add(fungus + "_planks");
            ids.add(fungus + "_stem");
            ids.add("stripped_" + fungus + "_stem");
        }
        java.util.Collections.addAll(ids, "stone", "cobblestone", "mossy_cobblestone", "stone_bricks",
                "mossy_stone_bricks", "cracked_stone_bricks", "chiseled_stone_bricks", "smooth_stone", "granite",
                "diorite", "andesite", "deepslate", "cobbled_deepslate", "polished_deepslate", "deepslate_bricks",
                "deepslate_tiles", "tuff", "calcite", "blackstone", "sandstone", "bricks");
        return ids.toArray(new String[0]);
    }

    /** Builds a block + BlockItem pair and queues both. Ids must be set before construction (1.21.2+). */
    private static <B extends Block> B add(Registrar r, String name, BlockBehaviour.Properties props,
                                           Function<BlockBehaviour.Properties, B> factory) {
        return add(r, name, props, factory, BlockItem::new);
    }

    private static <B extends Block> B add(Registrar r, String name, BlockBehaviour.Properties props,
                                           Function<BlockBehaviour.Properties, B> factory,
                                           BiFunction<Block, Item.Properties, BlockItem> itemFactory) {
        Identifier id = Rework.id(name);
        ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, id);
        ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, id);

        B block = factory.apply(props.setId(blockKey));
        BlockItem item = itemFactory.apply(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix());
        // Vanilla's Items.registerBlock does this; without it Block#asItem() resolves to AIR.
        item.registerBlocks(Item.BY_BLOCK, item);

        r.add(BuiltInRegistries.BLOCK, id, block);
        r.add(BuiltInRegistries.ITEM, id, item);
        return block;
    }
}
