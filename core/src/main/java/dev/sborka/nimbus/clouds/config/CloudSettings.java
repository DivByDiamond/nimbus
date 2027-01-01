package dev.sborka.nimbus.clouds.config;

import dev.sborka.nimbus.clouds.field.BandSpec;

/**
 * Snapshot of the configured values for one frame, so a frame never sees the config change halfway through.
 *
 * @param drawDistance   how far clouds are generated and drawn, in blocks
 * @param baseOffset     blocks added to the dimension cloud height
 * @param density        opacity of a dense cloud core
 * @param forceLegacy    whether the OpenGL 3.3 path is forced
 * @param halfResolution whether the cloud passes run at half resolution
 * @param cover          multiplier on the weather cloud cover
 * @param cumulusSize    size multiplier of the cumulus heaps
 * @param cumulusAmount  multiplier on how many cumulus heaps form
 * @param cumulusBand    whether the low cumulus band is drawn
 * @param altocumulusBand whether the middle altocumulus band is drawn
 * @param cirrusBand     whether the high cirrus band is drawn
 * @param windSpeed      multiplier on the cloud drift speed
 * @param brightness     multiplier on the light of the clouds
 * @param followFarTerrain whether the clouds reach as far as far terrain (Distant Horizons, Bobby)
 * @param farDrawDistance longest draw distance next to far terrain
 */
public record CloudSettings(int drawDistance, float baseOffset, float density, boolean forceLegacy,
                            boolean halfResolution, float cover, float cumulusSize, float cumulusAmount,
                            boolean cumulusBand, boolean altocumulusBand, boolean cirrusBand, float windSpeed,
                            float brightness, boolean followFarTerrain, int farDrawDistance) {
    /** Values from the config file. */
    public static CloudSettings fromConfig() {
        return new CloudSettings(CloudConfig.drawDistance(), (float) CloudConfig.baseOffset(),
            (float) CloudConfig.density(), CloudConfig.forceLegacyPath(), CloudConfig.halfResolution(),
            (float) CloudConfig.cover(), (float) CloudConfig.cumulusSize(), (float) CloudConfig.cumulusAmount(),
            CloudConfig.bandEnabled(BandSpec.Style.CUMULUS), CloudConfig.bandEnabled(BandSpec.Style.ALTOCUMULUS),
            CloudConfig.bandEnabled(BandSpec.Style.CIRRUS), (float) CloudConfig.windSpeed(),
            (float) CloudConfig.brightness(), CloudConfig.followFarTerrain(), CloudConfig.farDrawDistance());
    }

    /** The same settings with another draw distance. */
    public CloudSettings withDrawDistance(int distance) {
        if (distance == drawDistance) {
            return this;
        }
        return new CloudSettings(distance, baseOffset, density, forceLegacy, halfResolution, cover, cumulusSize,
            cumulusAmount, cumulusBand, altocumulusBand, cirrusBand, windSpeed, brightness, followFarTerrain,
            farDrawDistance);
    }

    /** Whether one of the altitude bands is drawn. */
    public boolean bandEnabled(BandSpec.Style style) {
        return switch (style) {
            case CUMULUS -> cumulusBand;
            case ALTOCUMULUS -> altocumulusBand;
            case CIRRUS -> cirrusBand;
        };
    }

    /** Generation radius of a band window: the draw distance plus room for the largest heap and a chunk of drift. */
    public int generationRadius(float chunkSize) {
        return drawDistance + (int) Math.ceil(chunkSize * REBUILD_CHUNKS) + 80;
    }

    /** How many chunks the camera may move from the window anchor before the window is rebuilt. */
    public static final float REBUILD_CHUNKS = 2.0f;
}
