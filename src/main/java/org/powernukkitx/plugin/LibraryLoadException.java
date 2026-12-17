package org.powernukkitx.plugin;

/**
 * @since 15-12-13
 * @deprecated only thrown by {@link LibraryLoader}, which is going away.
 */
@Deprecated(since = "3.1.0", forRemoval = true)
@SuppressWarnings("removal")
public class LibraryLoadException extends RuntimeException {

    public LibraryLoadException(Library library) {
        super("Load library " + library.getArtifactId() + " failed!");
    }

}
