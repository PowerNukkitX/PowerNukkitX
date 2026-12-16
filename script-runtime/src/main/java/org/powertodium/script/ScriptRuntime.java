package org.powertodium.script;

import java.nio.file.Path;

/**
 * Runtime boundary for JavaScript behavior-pack entry points.
 * The concrete engine and API compatibility surface are implemented separately.
 */
public interface ScriptRuntime extends AutoCloseable {
    void loadModule(Path entryPoint) throws Exception;
    void emitStartup() throws Exception;
    void tick(long tickNumber) throws Exception;
    @Override void close() throws Exception;
}
