package org.powertodium.server;

import org.powertodium.data.GameDataLoader;
import org.powertodium.data.GameDataSet;

import java.nio.file.Path;
import java.util.logging.Logger;

public final class PowerTodiumServer {
    private static final Logger LOGGER = Logger.getLogger("PowerTodiumX");

    private PowerTodiumServer() {}

    public static void main(String[] args) throws Exception {
        Path dataDirectory = args.length == 0 ? Path.of("gamedata") : Path.of(args[0]);
        LOGGER.info("Starting PowerTodiumX foundation...");
        LOGGER.info("Target baseline: Bedrock 1.26.70 / protocol 2259");

        if (!dataDirectory.toFile().isDirectory()) {
            LOGGER.warning("No game-data directory found at " + dataDirectory.toAbsolutePath());
            LOGGER.warning("Place a BedrockExtractor release dataset in ./gamedata to validate it.");
            LOGGER.info("Core bootstrap completed. Network/gameplay services are not implemented yet.");
            return;
        }

        GameDataSet data = new GameDataLoader().load(dataDirectory);
        LOGGER.info(() -> "Loaded Bedrock " + data.gameVersion()
                + " (protocol " + data.protocolVersion() + ") with "
                + data.sha256().size() + " verified data files.");
        LOGGER.info("Core bootstrap completed. Network/gameplay services are not implemented yet.");
    }
}
