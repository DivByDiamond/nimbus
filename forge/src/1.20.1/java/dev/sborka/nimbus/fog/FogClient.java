package dev.sborka.nimbus.fog;

import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.world.level.material.FogType;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Forge client side of the fog: shortens the terrain fog distance and tints the fog color. */
public final class FogClient {
    private FogClient() {}

    /** Far distance of our dense fog as applied to the terrain, or a negative value without fog. */
    public static float appliedFarDistance() {
        return FogHooks.appliedFarDistance();
    }

    /** Used only by the client test driver to take reproducible screenshots. */
    public static void setTestOverride(double density) {
        FogHooks.setTestOverride(density);
    }

    /** Current fog density 0..1 as the fog itself uses it. */
    public static double density(float partialTick) {
        return FogHooks.density(partialTick);
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        FogHooks.reset();
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            FogHooks.tick();
        }
    }

    @SubscribeEvent
    public static void onRenderFog(ViewportEvent.RenderFog event) {
        if (event.getType() != FogType.NONE || event.getMode() != FogRenderer.FogMode.FOG_TERRAIN) {
            return;
        }
        float far = FogHooks.applyFar((float) event.getPartialTick(), event.getFarPlaneDistance());
        if (far < 0.0f) {
            return;
        }
        event.setNearPlaneDistance(0.0f);
        event.setFarPlaneDistance(far);
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onFogColor(ViewportEvent.ComputeFogColor event) {
        float[] color = FogHooks.tintColor(event.getRed(), event.getGreen(), event.getBlue(),
            (float) event.getPartialTick());
        event.setRed(color[0]);
        event.setGreen(color[1]);
        event.setBlue(color[2]);
    }
}
