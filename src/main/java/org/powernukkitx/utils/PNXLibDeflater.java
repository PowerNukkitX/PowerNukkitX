package org.powernukkitx.utils;

import org.powernukkitx.Server;
import org.powernukkitx.libdeflate.LibdeflateCompressor;

/**
 * @deprecated unused. Use {@link org.powernukkitx.libdeflate.LibdeflateCompressor} directly.
 */
@Deprecated(since = "3.1.0", forRemoval = true)
public final class PNXLibDeflater extends LibdeflateCompressor {
    public PNXLibDeflater() {
        this(Server.getInstance().getSettings().networkSettings().compressionLevel());
    }

    public PNXLibDeflater(int level) {
        super(level);
    }
}
