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
/** Parses BedrockExtractor's actual manifest schema and verifies every extracted file. */
public final class GameDataLoader {
    private final ObjectMapper mapper = new ObjectMapper();
    public GameDataSet load(Path directory) throws IOException {
        Path root = directory.toAbsolutePath().normalize();
        Path manifestPath = root.resolve("manifest.json");
        if (!Files.isRegularFile(manifestPath)) throw new IOException("Missing BedrockExtractor manifest: " + manifestPath);
        JsonNode manifest = mapper.readTree(manifestPath.toFile());
        String bdsVersion = text(manifest, "bdsVersion");
        String releaseTag = text(manifest, "releaseTag");
        int protocol = manifest.path("protocol").asInt(-1);
        if (bdsVersion == null || releaseTag == null || protocol <= 0)
            throw new IOException("Invalid manifest: expected bdsVersion, releaseTag and protocol");
        JsonNode shaNode = manifest.path("sha256");
        if (!shaNode.isObject()) throw new IOException("Manifest field 'sha256' must be an object");
        Map<String,String> hashes = new LinkedHashMap<>();
        shaNode.fields().forEachRemaining(e -> { if (e.getValue().isTextual()) hashes.put(e.getKey(), e.getValue().asText()); });
        if (hashes.isEmpty()) throw new IOException("Manifest contains no SHA-256 entries");
        for (var entry : hashes.entrySet()) {
            Path file = root.resolve(entry.getKey()).normalize();
            if (!file.startsWith(root)) throw new IOException("Manifest path escapes data directory: " + entry.getKey());
            if (!Files.isRegularFile(file)) throw new IOException("Missing extracted file: " + entry.getKey());
            if (!sha256(file).equalsIgnoreCase(entry.getValue())) throw new IOException("SHA-256 mismatch: " + entry.getKey());
        }
        return new GameDataSet(bdsVersion, releaseTag, protocol, root, hashes);
    }
    private String text(JsonNode node, String key) {
        JsonNode value = node.path(key);
        return value.isTextual() && !value.asText().isBlank() ? value.asText() : null;
    }
    private String sha256(Path file) throws IOException {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (var in = Files.newInputStream(file)) {
                byte[] buffer = new byte[8192]; int n;
                while ((n = in.read(buffer)) != -1) digest.update(buffer, 0, n);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
}
