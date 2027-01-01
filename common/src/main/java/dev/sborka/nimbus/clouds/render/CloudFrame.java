package dev.sborka.nimbus.clouds.render;

import dev.sborka.nimbus.clouds.shade.CloudLight;

import java.util.List;
import org.joml.Matrix4f;

/**
 * Everything a backend needs to draw one frame.
 *
 * @param viewProj      the game's projection times view rotation; all positions are camera relative
 * @param cloudViewProj the same with the depth range of the clouds ({@link View#depthRemapA()})
 * @param view     camera and fade values
 * @param bands    bands with something visible, in draw order
 * @param shading  lighting of the composite
 */
public record CloudFrame(Matrix4f viewProj, Matrix4f cloudViewProj, View view, List<Band> bands, Shading shading) {
    /**
     * @param seconds         animation time
     * @param curvature       vertical drop per squared horizontal block
     * @param near            near plane distance
     * @param far             far plane distance
     * @param drawDistance    cloud draw distance
     * @param fogStart        start of the fog distance fade
     * @param fogEnd          end of the fog distance fade
     * @param fogHide         share hidden by the fog regardless of distance
     * @param resolutionScale 1 for full size cloud targets, 2 for half size
     * @param originY         camera relative height of world Y 0
     * @param cloudFar        far plane of {@code cloudViewProj}
     * @param depthRemapA     clip z scale from the game's projection to the cloud one: z' = a z + b w
     * @param depthRemapB     clip z offset, see {@code depthRemapA}
     */
    public record View(float seconds, float curvature, float near, float far, float forwardX, float forwardY,
                       float forwardZ, float drawDistance, float fogStart, float fogEnd, float fogHide,
                       int resolutionScale, float originY, float cloudFar, float depthRemapA,
                       float depthRemapB) {}

    /**
     * One band and the runs of its puffs that survived the culling.
     *
     * @param originX camera relative X of the mesh origin
     * @param originZ camera relative Z of the mesh origin
     * @param shift   live strength shift of the puffs
     * @param starts  first puff of each run
     * @param counts  puffs of each run
     * @param runs    number of valid entries in the arrays
     * @param weight  share of the optical depth, below 1 while two windows of a band cross-fade
     */
    public record Band(int index, CloudMesh mesh, float originX, float originZ, float shift, int[] starts,
                       int[] counts, int runs, float weight) {}

    /**
     * @param light     colours of this frame
     * @param lightDir  direction of the direct light (x, y, z)
     * @param fogColor  haze colour (r, g, b)
     * @param sigma     extinction per unit of optical depth
     * @param sunSin    sine of the sun elevation
     * @param immersion 0..1 how far the camera is inside a cloud
     * @param bright    keep the undersides white, for shapes that are meant to be read from below
     */
    public record Shading(CloudLight.Result light, float[] lightDir, float[] fogColor, float sigma, float sunSin,
                          float immersion, boolean bright) {}
}
