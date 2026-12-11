package com.example.rework;

import com.example.rework.registry.ModBlocks;
import com.example.rework.registry.ModCreativeTab;
import com.example.rework.registry.Registrar;
import net.minecraft.resources.Identifier;

/** Mod id, id helper and the one place that builds all content. */
public final class Rework {
    public static final String MOD_ID = "rework";

    private Rework() {}

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    /**
     * Creates every game object and queues it for registration. The Fabric entrypoint decides
     * WHEN the queue is flushed.
     */
    public static Registrar createRegistrar() {
        Registrar registrar = new Registrar();
        ModBlocks.register(registrar);
        ModCreativeTab.register(registrar);
        return registrar;
    }
}
