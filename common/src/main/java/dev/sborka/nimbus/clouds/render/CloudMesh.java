package dev.sborka.nimbus.clouds.render;

import dev.sborka.nimbus.clouds.field.mesh.PuffWriter;

/** Uploaded puffs of one band; created by the {@link CloudBackend} that draws it. */
public interface CloudMesh extends AutoCloseable {
    /**
     * Replaces the puffs.
     *
     * @param data  {@link PuffWriter#FLOATS_PER_PUFF} floats per puff
     * @param count number of puffs
     */
    void upload(float[] data, int count);

    @Override
    void close();
}
