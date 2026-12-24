package dev.sborka.nimbus.fog;

import dev.sborka.nimbus.Nimbus;

import net.minecraft.world.level.material.FogType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** Client side of the fog: shortens the terrain fog distance and tints the fog color. */
@EventBusSubscriber(modid = Nimbus.MOD_ID, value = Dist.CLIENT)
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
    public static void onClientTick(ClientTickEvent.Post event) {
        FogHooks.tick();
    }

    @SubscribeEvent
    public static void onRenderFog(ViewportEvent.RenderFog event) {
        // Water, lava and effects like blindness have their own fog; ours only replaces the open air one.
        if (event.getType() != FogType.ATMOSPHERIC && event.getType() != FogType.DIMENSION_OR_BOSS) {
            return;
        }
        float far = FogHooks.applyFar((float) event.getPartialTick(), event.getFogData().renderDistanceEnd);
        if (far < 0.0f) {
            return;
        }
        event.setNearPlaneDistance(0.0f);
        event.setFarPlaneDistance(far);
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
