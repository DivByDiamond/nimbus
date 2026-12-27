package dev.sborka.nimbus;

import net.minecraft.resources.ResourceLocation;

/** Builds resource locations; 1.20.1 only has the constructor. */
public final class ResourceIds {
    private ResourceIds() {}

    public static ResourceLocation of(String namespace, String path) {
        return new ResourceLocation(namespace, path);
    }
}
