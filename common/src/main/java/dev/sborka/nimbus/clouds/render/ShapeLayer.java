package dev.sborka.nimbus.clouds.render;

import dev.sborka.nimbus.api.NimbusClouds;
import dev.sborka.nimbus.clouds.field.mesh.BandGeometry;
import dev.sborka.nimbus.clouds.field.mesh.CameraImmersion;
import dev.sborka.nimbus.clouds.field.mesh.PuffWriter;

import java.util.List;
import org.jetbrains.annotations.Nullable;

/** The mesh of a shape shown through {@link NimbusClouds}; rebuilt only when the shape changes. */
final class ShapeLayer implements AutoCloseable {
    @Nullable private List<NimbusClouds.Box> built;
    @Nullable private CloudMesh mesh;
    @Nullable private BandGeometry geometry;
    private double originX;
    private double originZ;

    List<CloudFrame.Band> bands(CloudBackend backend, List<NimbusClouds.Box> shape, double camX, double camZ) {
        if (mesh == null || shape != built) {
            rebuild(backend, shape);
        }
        if (geometry.puffs() == 0) {
            return List.of();
        }
        return List.of(new CloudFrame.Band(0, mesh, (float) (originX - camX), (float) (originZ - camZ), 0.0f,
            new int[] {0}, new int[] {geometry.puffs()}, 1, 1.0f));
    }

    float immersion(double camX, double camY, double camZ, float seconds) {
        return CameraImmersion.of(geometry, (float) (camX - originX), (float) camY, (float) (camZ - originZ), 0.0f,
            seconds);
    }

    private void rebuild(CloudBackend backend, List<NimbusClouds.Box> shape) {
        // Single precision offsets from the first box keep far away shapes steady.
        originX = shape.isEmpty() ? 0.0 : Math.floor(shape.get(0).x());
        originZ = shape.isEmpty() ? 0.0 : Math.floor(shape.get(0).z());
        PuffWriter writer = new PuffWriter(shape.size(), (int) originX, (int) originZ);
        writer.beginChunk();
        for (NimbusClouds.Box box : shape) {
            writer.exact((float) (box.x() - originX), (float) box.y(), (float) (box.z() - originZ), box.sizeX() * 0.5f,
                box.sizeY() * 0.5f, box.sizeZ() * 0.5f, box.shade());
        }
        writer.endChunk();
        geometry = writer.finish(0, 0, 0, 1.0f, 0.0f, shape);
        if (mesh == null) {
            mesh = backend.createMesh();
        }
        mesh.upload(geometry.data(), geometry.puffs());
        built = shape;
    }

    @Override
    public void close() {
        if (mesh != null) {
            mesh.close();
        }
        mesh = null;
        built = null;
        geometry = null;
    }
}
