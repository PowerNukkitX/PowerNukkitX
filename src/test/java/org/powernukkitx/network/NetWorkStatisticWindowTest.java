package org.powernukkitx.network;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.powernukkitx.network.Network.NetWorkStatisticData;
import org.powernukkitx.network.Network.NetWorkStatisticWindow;

class NetWorkStatisticWindowTest {

    private static final long SECOND_NANOS = 1_000_000_000L;

    @Test
    void reportsNothingUntilTwoSamplesExist() {
        NetWorkStatisticWindow window = NetWorkStatisticWindow.EMPTY;
        Assertions.assertEquals(0, window.bytesPerSecond(NetWorkStatisticData::upload));

        window = window.next(new NetWorkStatisticData(1_000, 2_000, SECOND_NANOS));
        Assertions.assertEquals(0, window.bytesPerSecond(NetWorkStatisticData::upload));
    }

    @Test
    void dividesTheDeltaByTheTimeBetweenSamples() {
        NetWorkStatisticWindow window = NetWorkStatisticWindow.EMPTY
            .next(new NetWorkStatisticData(1_000, 10_000, SECOND_NANOS))
            .next(new NetWorkStatisticData(5_000, 30_000, 3 * SECOND_NANOS));

        Assertions.assertEquals(2_000, window.bytesPerSecond(NetWorkStatisticData::upload), 1e-9);
        Assertions.assertEquals(10_000, window.bytesPerSecond(NetWorkStatisticData::download), 1e-9);
    }

    @Test
    void keepsOnlyTheTwoLatestSamples() {
        NetWorkStatisticWindow window = NetWorkStatisticWindow.EMPTY
            .next(new NetWorkStatisticData(0, 0, 0))
            .next(new NetWorkStatisticData(1_000_000, 0, SECOND_NANOS))
            .next(new NetWorkStatisticData(1_000_500, 0, 2 * SECOND_NANOS));

        Assertions.assertEquals(500, window.bytesPerSecond(NetWorkStatisticData::upload), 1e-9);
    }

    @Test
    void counterResetIsNotANegativeRate() {
        NetWorkStatisticWindow window = NetWorkStatisticWindow.EMPTY
            .next(new NetWorkStatisticData(50_000, 50_000, SECOND_NANOS))
            .next(new NetWorkStatisticData(100, 100, 2 * SECOND_NANOS));

        Assertions.assertEquals(0, window.bytesPerSecond(NetWorkStatisticData::upload));
    }
}
