package org.powernukkitx.item;

import org.powernukkitx.entity.EntityID;
import org.powernukkitx.registry.Registries;

public class ItemFrostbiteSpawnEgg extends ItemSpawnEgg {
    public ItemFrostbiteSpawnEgg() {
        super(FROSTBITE_SPAWN_EGG);
    }

    @Override
    public int getEntityNetworkId() {
        return Registries.ENTITY.getEntityNetworkId(EntityID.FROSTBITE);
    }

    @Override
    public void setDamage(int meta) {
    }
}
