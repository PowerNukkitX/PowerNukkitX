package org.powernukkitx.plugin;

/**
 * @since 15-12-13
 * @deprecated only used by {@link LibraryLoader}, which is going away.
 */
@Deprecated(since = "3.1.0", forRemoval = true)
public interface Library {

    String getGroupId();

    String getArtifactId();

    String getVersion();

}
