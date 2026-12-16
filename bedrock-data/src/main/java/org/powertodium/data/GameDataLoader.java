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

/**
 * Loads BedrockExtractor's manifest and verifies every listed file before
 * exposing the data set to registries.
 */
public final class GameDataLoader {
    private final ObjectMapper mapper = new ObjectMapper();

    public GameDataSet load(Path directory) throws IOException {
        Path root = directory.toAbsolutePath().normalize();
        Path manifestPath = root.resolve("manifest.json");
        if (!Files.isRegularFile(manifestPath)) {
            throw new IOException("Missing BedrockExtractor manifest: " + manifestPath);
        }

        JsonNode manifest = mapper.readTree(manifestPath.toFile());
        String gameVersion = firstText(manifest, "gameVersion", "game_version", "version");
        int protocol = firstInt(manifest, "protocolVersion", "protocol_version");
        if (gameVersion == null || protocol <= 0) {
            throw new IOException("Manifest does not expose a recognized game version and protocol version");
        }

        Map<String, String> hashes = readHashes(manifest);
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

    private Map<String, String> readHashes(JsonNode manifest) {
        Map<String, String> result = new LinkedHashMap<>();
        JsonNode files = manifest.path("files");
        if (files.isObject()) {
            files.fields().forEachRemaining(field -> {
                JsonNode value = field.getValue();
                String hash = value.isTextual() ? value.asText()
                        : firstText(value, "sha256", "sha-256", "hash");
                if (hash != null) result.put(field.getKey(), hash);
            });
        } else if (files.isArray()) {
            for (JsonNode file : files) {
                String name = firstText(file, "name", "path", "file");
                String hash = firstText(file, "sha256", "sha-256", "hash");
                if (name != null && hash != null) result.put(name, hash);
            }
        }
        return result;
    }

    private String firstText(JsonNode node, String... names) {
        for (String name : names) {
            JsonNode value = node.path(name);
            if (value.isTextual() && !value.asText().isBlank()) return value.asText();
        }
        return null;
    }

    private int firstInt(JsonNode node, String... names) {
        for (String name : names) {
            JsonNode value = node.path(name);
            if (value.canConvertToInt()) return value.asInt();
        }
        return -1;
    }

    private String sha256(Path file) throws IOException {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (var input = Files.newInputStream(file)) {
                byte[] buffer = new byte[8192];
                int read;
                while ((read = input.read(buffer)) >= 0) {
                    digest.update(buffer, 0, read);
                }
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is required by every Java implementation", impossible);
        }
    }
}
