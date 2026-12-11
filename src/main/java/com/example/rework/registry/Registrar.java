package com.example.rework.registry;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;

/**
 * Collects registry entries without touching a registry. This lets common code build blocks and
 * features once, while the entrypoint flushes them while registries are open.
 */
public final class Registrar {
    /** Receives one entry. Implemented by an anonymous class (generic methods cannot be lambdas). */
    public interface Sink {
        <T> void accept(Registry<T> registry, Identifier id, T value);
    }

    private record Entry<T>(Registry<T> registry, Identifier id, T value) {
        void sendTo(Sink sink) {
            sink.accept(registry, id, value);
        }
    }

    private final List<Entry<?>> entries = new ArrayList<>();

    public <T, V extends T> V add(Registry<T> registry, Identifier id, V value) {
        entries.add(new Entry<T>(registry, id, value));
        return value;
    }

    /** Sends every queued entry, in the order it was added. */
    public void flush(Sink sink) {
        for (Entry<?> entry : entries) {
            entry.sendTo(sink);
        }
    }

    /** Sends only the entries that belong to one registry (some loaders register one registry at a time). */
    public void flush(ResourceKey<? extends Registry<?>> registryKey, Sink sink) {
        for (Entry<?> entry : entries) {
            if (entry.registry().key().equals(registryKey)) {
                entry.sendTo(sink);
            }
        }
    }
}
