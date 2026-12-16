package org.powertodium.data;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;

/** Loads the real BedrockExtractor manifest format and verifies every listed file. */
public final class GameDataLoader {
    private final ObjectMapper mapper = new ObjectMapper();

    public GameDataSet load(Path directory) throws IOException {
        Path root = directory.toAbsolutePath().normalize();
        Path manifestPath = root.resolve("manifest.json");
        if (!Files.isRegularFile(manifestPath)) {
            throw new IOException("Missing BedrockExtractor manifest: " + manifestPath);
        }

        JsonNode manifest = mapper.readTree(manifestPath.toFile());
        String bdsVersion = text(manifest, "bdsVersion");
        String releaseTag = text(manifest, "releaseTag");
        String gameVersion = releaseTag != null ? releaseTag : bdsVersion;
        int protocol = manifest.path("protocol").asInt(-1);
        if (gameVersion == null || protocol <= 0) {
            throw new IOException("Invalid BedrockExtractor manifest: expected bdsVersion/releaseTag and protocol");
        }

        Map<String, String> hashes = readHashes(manifest.path("sha256"));
        if (hashes.isEmpty()) {
            throw new IOException("Manifest contains no SHA-256 file entries");
        }

        for (Map.Entry<String, String> entry : hashes.entrySet()) {
            Path file = root.resolve(entry.getKey()).normalize();
            if (!file.startsWith(root)) {
                throw new IOException("Manifest path escapes data directory: " + entry.getKey());
            }
            if (!Files.isRegularFile(file)) {
                throw new IOException("Missing extracted data file: " + entry.getKey());
            }
            String actual = sha256(file);
            if (!actual.equalsIgnoreCase(entry.getValue())) {
                throw new IOException("SHA-256 mismatch for " + entry.getKey());
            }
        }
        return new GameDataSet(gameVersion, protocol, root, hashes);
    }

    private Map<String, String> readHashes(JsonNode node) throws IOException {
        Map<String, String> result = new LinkedHashMap<>();
        if (!node.isObject()) {
            throw new IOException("BedrockExtractor manifest field 'sha256' must be an object");
        }
        node.fields().forEachRemaining(entry -> {
            if (entry.getValue().isTextual()) result.put(entry.getKey(), entry.getValue().asText());
        });
        return result;
    }

    private String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isTextual() && !value.asText().isBlank() ? value.asText() : null;
    }

    private String sha256(Path file) throws IOException {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (var input = Files.newInputStream(file)) {
                byte[] buffer = new byte[8192];
                int read;
                while ((read = input.read(buffer)) != -1) digest.update(buffer, 0, read);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is required by Java", impossible);
        }
    }
}
