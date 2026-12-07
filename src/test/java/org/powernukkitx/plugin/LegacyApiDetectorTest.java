package org.powernukkitx.plugin;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.powernukkitx.Server;
import org.powernukkitx.command.SimpleCommandMap;

import java.io.File;
import java.util.Map;
import java.util.regex.Pattern;

class LegacyApiDetectorTest {

    @Test
    void findsLegacyClassInSlashAndDotForms() {
        Assertions.assertEquals("cn.nukkit.plugin.PluginBase",
                LegacyApiDetector.findLegacyClass(new NoClassDefFoundError("cn/nukkit/plugin/PluginBase")));
        Assertions.assertEquals("cn.nukkit.Player",
                LegacyApiDetector.findLegacyClass(new ClassNotFoundException("cn.nukkit.Player")));
    }

    @Test
    void findsLegacyClassDeepInTheCauseChain() {
        Throwable wrapped = new RuntimeException("enable failed",
                new IllegalStateException(new NoClassDefFoundError("cn/nukkit/event/Listener")));
        Assertions.assertEquals("cn.nukkit.event.Listener", LegacyApiDetector.findLegacyClass(wrapped));
    }

    @Test
    void ignoresOtherFailures() {
        Assertions.assertNull(LegacyApiDetector.findLegacyClass(null));
        Assertions.assertNull(LegacyApiDetector.findLegacyClass(new NoClassDefFoundError("com/example/Missing")));
        Assertions.assertNull(LegacyApiDetector.findLegacyClass(new NoClassDefFoundError()));
        Assertions.assertNull(LegacyApiDetector.findLegacyClass(new IllegalStateException("cn/nukkit/Player")));
    }

    @Test
    void pluginManagerReportsLegacyPluginInsteadOfThrowing() throws Exception {
        PluginLoader loader = Mockito.mock(PluginLoader.class);
        File file = new File("OldPlugin.jar");
        Mockito.when(loader.getPluginFilters()).thenReturn(new Pattern[]{Pattern.compile("^.+\\.jar$")});
        Mockito.when(loader.getPluginDescription(file)).thenReturn(new PluginDescription(Map.of(
                "name", "OldPlugin", "version", "1.0", "main", "com.example.OldPlugin", "api", java.util.List.of("1.0.0"))));
        Mockito.when(loader.loadPlugin(file)).thenThrow(new NoClassDefFoundError("cn/nukkit/plugin/PluginBase"));

        PluginManager manager = new PluginManager(Mockito.mock(Server.class), Mockito.mock(SimpleCommandMap.class));

        Assertions.assertNull(manager.loadPlugin(file, Map.of("test", loader)));
        Assertions.assertTrue(manager.getPlugins().isEmpty());
    }
}
