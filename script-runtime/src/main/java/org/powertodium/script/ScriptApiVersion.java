package org.powertodium.script;

/** Version of the compatibility surface implemented by PowerTodiumX. */
public record ScriptApiVersion(String module, String version) {
    public ScriptApiVersion {
        if (module == null || !module.startsWith("@minecraft/")) {
            throw new IllegalArgumentException("Expected a @minecraft/* module name");
        }
        if (version == null || version.isBlank()) {
            throw new IllegalArgumentException("version is required");
        }
    }
}
