package org.powernukkitx.entity.effect;

import java.awt.Color;

/**
 * Freezes the target as if it stood in powder snow. The entity tick does the actual work, since it
 * shares the freezing ticks with powder snow.
 *
 * @author xRookieFight
 * @since 06/12/2026
 */
public class EffectFreezing extends Effect {

    public EffectFreezing() {
        // hmm, the real particle color isn't in any dump, this one is just icy enough
        super(EffectType.FREEZING, "%effect.freezing", new Color(168, 214, 240), true);
    }
}
