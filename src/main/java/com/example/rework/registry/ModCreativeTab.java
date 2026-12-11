package com.example.rework.registry;

import com.example.rework.Rework;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

/** Own creative tab: registered through the vanilla registry, so no loader-specific tab events are needed. */
public final class ModCreativeTab {
    private ModCreativeTab() {}

    public static void register(Registrar r) {
        CreativeModeTab tab = CreativeModeTab.builder(CreativeModeTab.Row.TOP, 0)
                .title(Component.translatable("itemGroup." + Rework.MOD_ID + ".main"))
                .icon(() -> new ItemStack(ModBlocks.FROST_VENT))
                .displayItems((parameters, output) -> {
                    output.accept(ModBlocks.FROST_VENT);
                    output.accept(ModBlocks.FROST_CRUST);
                })
                .build();
        r.add(BuiltInRegistries.CREATIVE_MODE_TAB, Rework.id("main"), tab);
    }
}
