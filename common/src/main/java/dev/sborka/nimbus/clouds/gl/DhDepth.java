package dev.sborka.nimbus.clouds.gl;

import dev.sborka.nimbus.Nimbus;

import com.seibel.distanthorizons.api.DhApi;
import com.seibel.distanthorizons.api.enums.config.EDhApiDepthDirection;
import com.seibel.distanthorizons.api.enums.config.EDhApiDepthRange;
import com.seibel.distanthorizons.api.interfaces.render.IDhApiBlazeTextureWrapper;
import com.seibel.distanthorizons.api.interfaces.render.IDhApiRenderProxy;
import com.seibel.distanthorizons.api.methods.events.abstractEvents.DhApiBeforeRenderEvent;
import com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.DhApiCancelableEventParam;
import com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.DhApiRenderParam;
import com.seibel.distanthorizons.api.objects.DhApiResult;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

/**
 * Depth of the Distant Horizons LOD terrain, which never reaches the game's depth buffer. Only this class touches the
 * DH API, and only after {@link #register} has found the mod.
 */
final class DhDepth {
    /**
     * @param texture     GL id of the DH depth texture
     * @param inverseProj from DH clip space back to view space
     * @param empty       depth value of a pixel without LOD terrain
     * @param zeroToOne   true when the stored depth is the NDC z itself
     */
    record Frame(int texture, Matrix4f inverseProj, float empty, boolean zeroToOne) {}

    private static final Matrix4f INVERSE_PROJ = new Matrix4f();
    private static boolean registered;
    private static boolean broken;
    /** True when DH rendered since the last {@link #take}; a stale texture must not hide clouds. */
    private static boolean rendered;
    private static boolean logged;
    /** LOD render distance in blocks while DH draws, else 0. */
    private static int reach;
    /** True while DH draws with the vanilla fog switched off. */
    private static boolean fogRemoved;

    private DhDepth() {}

    static void register() {
        if (registered) {
            return;
        }
        registered = true;
        try {
            Class.forName("com.seibel.distanthorizons.api.DhApi", false, DhDepth.class.getClassLoader());
            Listener.bind();
        } catch (ClassNotFoundException e) {
            broken = true;
        } catch (RuntimeException | LinkageError e) {
            disable(e);
        }
    }

    /** The DH terrain of this frame, or null when there is none. */
    @Nullable
    static Frame take() {
        if (broken || !rendered) {
            reach = 0;
            fogRemoved = false;
            return null;
        }
        rendered = false;
        try {
            Frame frame = Listener.frame();
            reach = frame == null ? 0 : Listener.reach();
            fogRemoved = frame != null && Listener.vanillaFogOff();
            return frame;
        } catch (RuntimeException | LinkageError e) {
            disable(e);
            reach = 0;
            fogRemoved = false;
            return null;
        }
    }

    /** Whether DH keeps the game's fog off, so a fog bank cannot be seen on the terrain. */
    static boolean fogRemoved() {
        return fogRemoved;
    }

    /** How far the DH terrain of the last frame reaches, in blocks; 0 when DH drew nothing. */
    static int reach() {
        return reach;
    }

    private static void disable(Throwable cause) {
        broken = true;
        Nimbus.LOGGER.warn("Distant Horizons is present but its API failed, clouds ignore its terrain", cause);
    }

    private static final class Listener extends DhApiBeforeRenderEvent {
        static void bind() {
            DhApi.events.bind(DhApiBeforeRenderEvent.class, new Listener());
        }

        @Override
        public void beforeRender(DhApiCancelableEventParam<DhApiRenderParam> event) {
            // DH matrices are row major.
            INVERSE_PROJ.set(event.value.dhProjectionMatrix.getValuesAsArray()).transpose().invert();
            rendered = true;
        }

        /** DH's own OpenGL engine gives a GL id; its Blaze3D engine gives the game's texture object instead. */
        private static int depthTexture(IDhApiRenderProxy proxy) {
            DhApiResult<Integer> id = proxy.getDhDepthTextureGlId();
            if (id.success && id.payload != null && id.payload > 0) {
                return id.payload;
            }
            DhApiResult<IDhApiBlazeTextureWrapper> blaze = proxy.getDhDepthTextureBlazeWrapper();
            if (!blaze.success || blaze.payload == null) {
                return 0;
            }
            // The wrapped object is {texture, view, sampler}.
            return blaze.payload.getWrappedMcObject() instanceof Object[] parts && parts.length > 0
                ? SceneTarget.glId(parts[0]) : 0;
        }

        static int reach() {
            Integer chunks = DhApi.Delayed.configs == null ? null
                : DhApi.Delayed.configs.graphics().chunkRenderDistance().getValue();
            return chunks == null ? 0 : Math.max(0, chunks) * 16;
        }

        static boolean vanillaFogOff() {
            return DhApi.Delayed.configs != null
                && Boolean.FALSE.equals(DhApi.Delayed.configs.graphics().fog().enableVanillaFog().getValue());
        }

        @Nullable
        static Frame frame() {
            IDhApiRenderProxy proxy = DhApi.Delayed.renderProxy;
            if (proxy == null) {
                return null;
            }
            int texture = depthTexture(proxy);
            if (texture <= 0) {
                return null;
            }
            float empty = proxy.getDepthDirection() == EDhApiDepthDirection.REVERSE_Z ? 0.0f : 1.0f;
            if (!logged) {
                logged = true;
                Nimbus.LOGGER.info("Clouds are hidden behind Distant Horizons terrain");
            }
            return new Frame(texture, INVERSE_PROJ, empty,
                proxy.getDepthRange() == EDhApiDepthRange.ZERO_TO_POS_ONE);
        }
    }
}
