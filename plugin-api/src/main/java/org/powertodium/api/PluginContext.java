package org.powertodium.api;

import java.util.logging.Logger;

/** Restricted services exposed to a plugin during loading. */
public interface PluginContext {
    Logger logger();
    String serverVersion();
    int protocolVersion();
}
