package org.powernukkitx.level.vibration;

import org.junit.jupiter.api.Test;
import org.powernukkitx.nbt.tag.CompoundTag;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VibrationListenerStorageTest {

    @Test
    void dataSavedWithoutAListenerIsGivenAnIdleOne() {
        CompoundTag nbt = new CompoundTag().putString("id", "SculkSensor");

        CompoundTag listener = VibrationListenerStorage.getListener(nbt);

        assertTrue(listener.containsCompound(VibrationListenerStorage.TAG_SELECTOR));
        assertTrue(nbt.containsCompound(VibrationListenerStorage.TAG_VIBRATION_LISTENER));
        assertFalse(VibrationListenerStorage.hasScheduledVibration(nbt));
    }

    @Test
    void aListenerWithoutASelectorIsGivenOne() {
        CompoundTag nbt = new CompoundTag().putCompound(VibrationListenerStorage.TAG_VIBRATION_LISTENER, new CompoundTag());

        assertTrue(VibrationListenerStorage.getListener(nbt).containsCompound(VibrationListenerStorage.TAG_SELECTOR));
    }

    @Test
    void storedListenerDataIsKept() {
        CompoundTag nbt = VibrationListenerStorage.createInitialData();
        VibrationListenerStorage.getListener(nbt).putInt(VibrationListenerStorage.TAG_EVENT, 7);

        assertTrue(VibrationListenerStorage.getListener(nbt).containsInt(VibrationListenerStorage.TAG_EVENT));
    }
}
