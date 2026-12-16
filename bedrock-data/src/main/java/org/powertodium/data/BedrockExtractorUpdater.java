package org.powertodium.data;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;
import java.util.Comparator;
/** Downloads a BedrockExtractor GitHub release, validates every SHA-256, then swaps the data directory. */
public final class BedrockExtractorUpdater {
    private static final String API = "https://api.github.com/repos/PowerNukkitX/BedrockExtractor";
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(20))
            .followRedirects(HttpClient.Redirect.NORMAL).build();
    private final ObjectMapper mapper = new ObjectMapper();

    /** releaseTag may be "latest" or an exact release tag such as "1.26.70". */
    public GameDataSet update(String releaseTag, Path destination) throws IOException, InterruptedException {
        String endpoint = releaseTag == null || releaseTag.isBlank() || releaseTag.equalsIgnoreCase("latest")
                ? API + "/releases/latest"
                : API + "/releases/tags/" + URLEncoder.encode(releaseTag, StandardCharsets.UTF_8).replace("+", "%20");
        JsonNode release = getJson(URI.create(endpoint));
        JsonNode assets = release.path("assets");
        if (!assets.isArray() || assets.isEmpty()) throw new IOException("BedrockExtractor release has no assets");

        Path target = destination.toAbsolutePath().normalize();
        Path parent = target.getParent();
        if (parent == null) throw new IOException("Data directory must have a parent");
        Files.createDirectories(parent);
        Path staging = Files.createTempDirectory(parent, ".powertodium-gamedata-");
        Path backup = parent.resolve(target.getFileName() + ".previous");
        try {
            boolean manifestFound = false;
            for (JsonNode asset : assets) {
                String name = required(asset, "name");
                String url = required(asset, "browser_download_url");
                Path part = Path.of(name);
                if (part.isAbsolute() || part.getNameCount() != 1 || name.equals(".") || name.equals(".."))
                    throw new IOException("Unsafe release asset name: " + name);
                download(URI.create(url), staging.resolve(part));
                if (name.equals("manifest.json")) manifestFound = true;
            }
            if (!manifestFound) throw new IOException("Release does not contain manifest.json");
            GameDataSet staged = new GameDataLoader().load(staging);
            String tag = release.path("tag_name").asText("");
            if (!tag.isBlank() && !tag.equalsIgnoreCase(staged.releaseTag()))
                throw new IOException("Release tag and manifest releaseTag do not match");
            deleteTree(backup);
            if (Files.exists(target)) move(target, backup);
            try { move(staging, target); }
            catch (IOException failure) {
                if (Files.exists(backup) && !Files.exists(target)) move(backup, target);
                throw failure;
            }
            deleteTree(backup);
            return new GameDataLoader().load(target);
        } finally { deleteTree(staging); }
    }
    private JsonNode getJson(URI uri) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(uri).timeout(Duration.ofMinutes(2))
                .header("Accept","application/vnd.github+json").header("X-GitHub-Api-Version","2022-11-28")
                .header("User-Agent","PowerTodiumX").GET().build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode()!=200) throw new IOException("GitHub API HTTP "+response.statusCode()+": "+response.body());
        return mapper.readTree(response.body());
    }
    private void download(URI uri, Path output) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(uri).timeout(Duration.ofMinutes(10))
                .header("User-Agent","PowerTodiumX").header("Accept","application/octet-stream").GET().build();
        HttpResponse<Path> response = http.send(request,HttpResponse.BodyHandlers.ofFile(output));
        if (response.statusCode()!=200) { Files.deleteIfExists(output); throw new IOException("Asset HTTP "+response.statusCode()+": "+uri); }
    }
    private String required(JsonNode node,String field) throws IOException {
        JsonNode value=node.path(field);
        if (!value.isTextual() || value.asText().isBlank()) throw new IOException("Missing release asset field "+field);
        return value.asText();
    }
    private static void move(Path a,Path b) throws IOException {
        try { Files.move(a,b,StandardCopyOption.ATOMIC_MOVE); }
        catch (AtomicMoveNotSupportedException e) { Files.move(a,b); }
    }
    private static void deleteTree(Path path) throws IOException {
        if (!Files.exists(path)) return;
        try (var walk=Files.walk(path)) {
            for (Path p:walk.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(p);
        }
    }
}
