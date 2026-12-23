package dev.sborka.nimbus;

import net.minecraft.resources.ResourceLocation;

/** Builds resource locations; 1.20.5 and 1.20.6 use the constructor instead of the 1.21 factory. */
public final class ResourceIds {
    private ResourceIds() {}

    public static ResourceLocation of(String namespace, String path) {
        return ResourceLocation.fromNamespaceAndPath(namespace, path);
    }
}
