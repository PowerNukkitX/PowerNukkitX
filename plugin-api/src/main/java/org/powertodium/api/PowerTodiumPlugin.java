package org.powertodium.api;

/** Entry point implemented by server-side Java plugins. */
public interface PowerTodiumPlugin {
    default void onLoad(PluginContext context) throws Exception {}
    default void onEnable() throws Exception {}
    default void onDisable() throws Exception {}
}
