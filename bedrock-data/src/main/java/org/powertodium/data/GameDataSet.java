package org.powertodium.data;

import java.nio.file.Path;
import java.util.Map;

/** A verified, version-specific Bedrock data directory. */
public record GameDataSet(
        String gameVersion,
        int protocolVersion,
        Path directory,
        Map<String, String> sha256
) {
    public GameDataSet {
        if (gameVersion == null || gameVersion.isBlank()) {
            throw new IllegalArgumentException("gameVersion is required");
        }
        if (protocolVersion <= 0) {
            throw new IllegalArgumentException("protocolVersion must be positive");
        }
        directory = directory.toAbsolutePath().normalize();
        sha256 = Map.copyOf(sha256);
    }
}
