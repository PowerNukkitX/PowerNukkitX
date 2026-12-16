package org.powertodium.data;
import java.nio.file.Path;
import java.util.Map;
/** A verified, version-specific BedrockExtractor release. */
public record GameDataSet(String bdsVersion, String releaseTag, int protocolVersion, Path directory, Map<String,String> sha256) {
    public GameDataSet {
        if (bdsVersion == null || bdsVersion.isBlank()) throw new IllegalArgumentException("bdsVersion is required");
        if (releaseTag == null || releaseTag.isBlank()) throw new IllegalArgumentException("releaseTag is required");
        if (protocolVersion <= 0) throw new IllegalArgumentException("protocolVersion must be positive");
        directory = directory.toAbsolutePath().normalize();
        sha256 = Map.copyOf(sha256);
    }
    public String gameVersion() { return releaseTag; }
}
