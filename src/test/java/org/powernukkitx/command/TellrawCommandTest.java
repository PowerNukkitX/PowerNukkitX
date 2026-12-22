package org.powernukkitx.command;

import org.junit.jupiter.api.Test;
import org.powernukkitx.PlayerFixture;
import org.powernukkitx.TestPlayer;
import org.powernukkitx.command.defaults.TellrawCommand;
import org.powernukkitx.command.tree.ParamList;
import org.powernukkitx.command.utils.RawText;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class TellrawCommandTest {

    @Test
    void parsesTheJsonIntoARawText() {
        TestPlayer player = PlayerFixture.get();
        TellrawCommand command = new TellrawCommand("tellraw");

        Map.Entry<String, ParamList> result = command.getParamTree().matchAndParse(player, "tellraw",
            new String[]{"@s", "{\"rawtext\":[{\"text\":\"Hello\"}]}"});

        assertNotNull(result);
        Object rawText = result.getValue().getResult(1);
        assertInstanceOf(RawText.class, rawText);
    }
}
