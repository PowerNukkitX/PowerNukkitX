package org.powernukkitx.addons;

import org.powernukkitx.addons.parser.BehaviorBlockParser;
import org.powernukkitx.addons.parser.BehaviorItemParser;
import org.powernukkitx.addons.parser.BehaviorRecipeParser;
import org.powernukkitx.addons.parser.ItemCatalogParser;
import org.powernukkitx.addons.parser.LootTableParser;
import org.powernukkitx.level.loot.LootTable;
import org.powernukkitx.registry.Registries;
import org.powernukkitx.resourcepacks.ResourcePack;
import org.powernukkitx.resourcepacks.ResourcePackManager;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Reads the server-side content of the loaded behaviour packs into the registries.
 * <p>
 * Behaviour packs are the half of an addon the client never sees: their JSON describes
 * items, blocks, entities, recipes and loot that the server has to know about. This walks
 * the packs the {@link ResourcePackManager} loaded, in the order it resolved their
 * dependencies, and registers what it can parse. Anything without a parser yet is
 * collected in the {@link AddonFeatureTracker} and reported once at the end.
 * <p>
 * Must run after the registries are initialised and before players can join, because the
 * content it registers feeds the item registry and creative inventory a joining client is
 * sent.
 */
@Slf4j
public final class AddonManager {

    /**
     * Pack directories that hold content this pipeline cannot read yet. They are reported
     * so the gap is visible, rather than the pack looking like it loaded completely.
     */
    private static final Map<String, String> UNSUPPORTED_SECTIONS = Map.of(
            "entities/", "entities",
            "spawn_rules/", "spawn rules",
            "trading/", "trading",
            "functions/", "functions"
    );

    @Getter
    private final AddonFeatureTracker featureTracker = new AddonFeatureTracker();

    private final BehaviorBlockParser blockParser = new BehaviorBlockParser(featureTracker);
    private final BehaviorItemParser itemParser = new BehaviorItemParser(featureTracker);
    private final BehaviorRecipeParser recipeParser = new BehaviorRecipeParser(featureTracker);
    private final LootTableParser lootTableParser = new LootTableParser(featureTracker);
    private final ItemCatalogParser itemCatalogParser = new ItemCatalogParser(featureTracker);

    /**
     * Parses every loaded behaviour pack and registers its content.
     * <p>
     * A pack that cannot be read is logged and skipped, so one broken pack never stops
     * the others from loading.
     *
     * @param packManager the pack manager holding the already-loaded packs
     */
    public void loadContent(@NotNull ResourcePackManager packManager) {
        List<ResourcePack> behaviorPacks = packManager.getBehaviorPacks();
        if (behaviorPacks.isEmpty()) {
            return;
        }

        int blockCount = 0;
        int itemCount = 0;
        int recipeCount = 0;
        int lootTableCount = 0;
        for (ResourcePack pack : behaviorPacks) {
            File file = pack.getFile();
            if (file == null) {
                continue;
            }
            try (ZipFile zip = new ZipFile(file, StandardCharsets.UTF_8)) {
                String root = packRoot(zip);
                Map<String, List<String>> entries = indexEntries(zip, root);
                blockCount += loadBlocks(pack, zip, root, entries.getOrDefault("blocks/", List.of()));
                itemCount += loadItems(pack, zip, root, entries.getOrDefault("items/", List.of()));
                recipeCount += loadRecipes(pack, zip, root, entries.getOrDefault("recipes/", List.of()));
                loadItemCatalog(pack, zip, root, entries.getOrDefault("item_catalog/", List.of()));
                lootTableCount += loadLootTables(pack, zip, root, entries.getOrDefault("loot_tables/", List.of()));
                trackUnsupportedSections(pack, entries);
            } catch (IOException e) {
                log.error("Failed to read behavior pack {}", pack.getPackName(), e);
            }
        }

        if (recipeCount > 0) {
            Registries.RECIPE.rebuildPacket();
        }
        if (blockCount > 0 || itemCount > 0 || recipeCount > 0 || lootTableCount > 0) {
            log.info("Registered {} data-driven block(s), {} item(s), {} recipe(s) and {} loot table(s) from {} behavior pack(s)",
                    blockCount, itemCount, recipeCount, lootTableCount, behaviorPacks.size());
        }
        if (!featureTracker.isEmpty()) {
            featureTracker.logSummary();
        }
    }

    /**
     * Blocks are loaded before items so that an item document reusing a block's identifier is
     * recognised as that block's item form rather than registered twice.
     */
    private int loadBlocks(ResourcePack pack, ZipFile zip, String root, List<String> entryNames) {
        int count = 0;
        for (String entryName : entryNames) {
            if (!entryName.toLowerCase(Locale.ENGLISH).endsWith(".json")) {
                continue;
            }
            JsonObject document = readJson(zip, root + entryName, pack.getPackName());
            if (document != null && read(pack, entryName, () -> blockParser.parseAndRegister(pack.getPackName(), entryName, document)) != null) {
                count++;
            }
        }
        return count;
    }

    private int loadItems(ResourcePack pack, ZipFile zip, String root, List<String> entryNames) {
        int count = 0;
        for (String entryName : entryNames) {
            if (!entryName.toLowerCase(Locale.ENGLISH).endsWith(".json")) {
                continue;
            }
            JsonObject document = readJson(zip, root + entryName, pack.getPackName());
            if (root == null) {
                continue;
            }
            if (read(pack, entryName, () -> itemParser.parseAndRegister(pack.getPackName(), entryName, document)) != null) {
                count++;
            }
        }
        return count;
    }

    /**
     * Recipes are read after blocks and items, because their ingredients and results are
     * resolved against the item registry as they are parsed. They are not read at all while
     * recipes are disabled in the gameplay settings.
     */
    private int loadRecipes(ResourcePack pack, ZipFile zip, String root, List<String> entryNames) {
        if (!Registries.RECIPE.isEnabled()) {
            return 0;
        }
        int count = 0;
        for (String entryName : entryNames) {
            if (!entryName.toLowerCase(Locale.ENGLISH).endsWith(".json")) {
                continue;
            }
            JsonObject document = readJson(zip, root + entryName, pack.getPackName());
            if (root != null) {
                Integer registered = read(pack, entryName, () -> recipeParser.parseAndRegister(pack.getPackName(), entryName, document));
                count += registered == null ? 0 : registered;
            }
        }
        return count;
    }

    /**
     * The catalog sorts the pack's items and blocks into creative groups, so it is read once they are
     * registered.
     */
    private void loadItemCatalog(ResourcePack pack, ZipFile zip, String root, List<String> entryNames) {
        for (String entryName : entryNames) {
            if (!entryName.toLowerCase(Locale.ENGLISH).endsWith(".json")) {
                continue;
            }
            JsonObject document = readJson(zip, root + entryName, pack.getPackName());
            if (root != null) {
                read(pack, entryName, () -> itemCatalogParser.parse(pack.getPackName(), document));
            }
        }
    }

    /**
     * Loot tables are looked up by path when loot is generated, so they may load after the
     * blocks that reference them.
     */
    private int loadLootTables(ResourcePack pack, ZipFile zip, String root, List<String> entryNames) {
        int count = 0;
        for (String entryName : entryNames) {
            if (!entryName.toLowerCase(Locale.ENGLISH).endsWith(".json")) {
                continue;
            }
            JsonObject document = readJson(zip, root + entryName, pack.getPackName());
            LootTable table = document == null ? null : read(pack, entryName, () -> lootTableParser.parse(pack.getPackName(), document));
            if (table != null) {
                Registries.LOOT_TABLE.register(entryName, table);
                count++;
            }
        }
        return count;
    }

    private void trackUnsupportedSections(ResourcePack pack, Map<String, List<String>> entries) {
        for (Map.Entry<String, String> section : UNSUPPORTED_SECTIONS.entrySet()) {
            if (!entries.getOrDefault(section.getKey(), List.of()).isEmpty()) {
                featureTracker.reportUnsupported(pack.getPackName(), "pack-section", section.getValue());
            }
        }
    }

    /**
     * @return the directory holding the pack's {@code manifest.json}, with its trailing slash, or the
     * empty string when the manifest sits at the top of the zip; packs zipped from their folder have it
     * one level down
     */
    private static String packRoot(ZipFile zip) {
        String root = null;
        Enumeration<? extends ZipEntry> entries = zip.entries();
        while (entries.hasMoreElements()) {
            String name = entries.nextElement().getName();
            if (name.equals("manifest.json") || name.endsWith("/manifest.json")) {
                String directory = name.substring(0, name.length() - "manifest.json".length());
                if (root == null || directory.length() < root.length()) {
                    root = directory;
                }
            }
        }
        return root == null ? "" : root;
    }

    /**
     * Walks the zip once and groups the files below {@code root} by the directory they sit in
     * directly below it, so that reading several sections of a pack does not mean walking a
     * several-thousand entry archive once per section.
     *
     * @return directory name relative to {@code root} including its trailing slash, mapped to
     * every file at or below it, of any type, by its path relative to {@code root}
     */
    private static Map<String, List<String>> indexEntries(ZipFile zip, String root) {
        Map<String, List<String>> byDirectory = new LinkedHashMap<>();
        Enumeration<? extends ZipEntry> entries = zip.entries();
        while (entries.hasMoreElements()) {
            ZipEntry entry = entries.nextElement();
            if (entry.isDirectory()) {
                continue;
            }
            if (!entry.getName().startsWith(root)) {
                continue;
            }
            String name = entry.getName().substring(root.length());
            int slash = name.indexOf('/');
            if (slash < 0) {
                continue;
            }
            byDirectory.computeIfAbsent(name.substring(0, slash + 1), _ -> new ArrayList<>()).add(name);
        }
        return byDirectory;
    }

    /**
     * Runs one document's parser, so a document the parser fails on is logged and skipped instead of stopping
     * the server from starting.
     *
     * @return what the parser returned, or null when it failed
     */
    private static <T> @Nullable T read(ResourcePack pack, String entryName, Supplier<T> parser) {
        try {
            return parser.get();
        } catch (RuntimeException e) {
            log.error("Behavior pack '{}': could not load {}", pack.getPackName(), entryName, e);
            return null;
        }
    }

    private static @Nullable JsonObject readJson(ZipFile zip, String entryName, String packName) {
        ZipEntry entry = zip.getEntry(entryName);
        if (entry == null) {
            return null;
        }
        try (InputStreamReader reader = new InputStreamReader(zip.getInputStream(entry), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch (RuntimeException | IOException e) {
            log.warn("Behavior pack '{}': could not parse {}", packName, entryName, e);
            return null;
        }
    }
}
