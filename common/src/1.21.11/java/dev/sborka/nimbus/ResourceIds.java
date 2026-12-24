package dev.sborka.nimbus;

import net.minecraft.resources.Identifier;

/** 1.21.11 renamed ResourceLocation to Identifier. */
public final class ResourceIds {
    private ResourceIds() {}

    public static Identifier of(String namespace, String path) {
        return Identifier.fromNamespaceAndPath(namespace, path);
    }
}
