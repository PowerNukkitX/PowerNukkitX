package org.powernukkitx.config.updater;

import eu.okaeri.configs.migrate.view.RawConfigView;
import org.powernukkitx.Server;

/**
 * Moves the old snappy switch over to the compression setting.
 *
 * @author xRookieFight
 * @since 17/12/2026
 */
public class ConfigUpdater_3_0_3 implements ConfigUpdater.Updater {
    private final String version = "3.0.3";

    @Override
    public int getVersion() {
        return Integer.parseInt(version.replaceAll("\\.", ""));
    }

    @Override
    public void update(Server server) {
        RawConfigView view = new RawConfigView(server.getSettings());

        String key = "network-settings.snappy";
        if (view.exists(key)) {
            boolean snappy = Boolean.parseBoolean(String.valueOf(view.get(key)));
            view.remove(key);
            server.getSettings().networkSettings().compression(snappy ? "snappy" : "zlib");
        }

        server.getSettings().save();
    }
}
