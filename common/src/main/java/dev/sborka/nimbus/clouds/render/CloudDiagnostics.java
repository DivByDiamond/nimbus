package dev.sborka.nimbus.clouds.render;

import dev.sborka.nimbus.Nimbus;

import java.util.HashSet;
import java.util.Set;

/**
 * Writes down why clouds may be missing. OpenGL does not report errors by itself and several reasons not to draw are
 * silent, so a player's log said nothing about an empty sky. Every distinct message is logged once.
 */
final class CloudDiagnostics {
    private final Set<String> seen = new HashSet<>();

    /** A reason the renderer draws nothing this frame. */
    void skipped(String reason) {
        if (seen.add(reason)) {
            Nimbus.LOGGER.info("Clouds are not drawn: {}", reason);
        }
    }

    /** One line with everything needed to understand a report from another machine. */
    void firstClouds(CloudBackend backend, int visiblePuffs, int width, int height) {
        if (visiblePuffs > 0 && seen.add("first")) {
            Nimbus.LOGGER.info("Clouds drawn: path {}, visible puffs {}, targets {}x{}, {}", backend.name(),
                visiblePuffs, width, height, backend.description());
        }
    }
}
