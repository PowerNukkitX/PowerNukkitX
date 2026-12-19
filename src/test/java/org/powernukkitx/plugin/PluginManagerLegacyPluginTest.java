package org.powernukkitx.plugin;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.powernukkitx.Server;
import org.powernukkitx.command.SimpleCommandMap;

import java.io.File;
import java.util.Map;
import java.util.regex.Pattern;

class PluginManagerLegacyPluginTest {

    @Test
    void detectsLegacyClassInSlashAndDotForms() {
        Assertions.assertTrue(PluginManager.logLegacyNukkitPlugin("OldPlugin", new NoClassDefFoundError("cn/nukkit/plugin/PluginBase")));
        Assertions.assertTrue(PluginManager.logLegacyNukkitPlugin("OldPlugin", new ClassNotFoundException("cn.nukkit.Player")));
    }

    @Test
    void detectsLegacyClassDeepInTheCauseChain() {
        Throwable wrapped = new RuntimeException("enable failed",
                new IllegalStateException(new NoClassDefFoundError("cn/nukkit/event/Listener")));
        Assertions.assertTrue(PluginManager.logLegacyNukkitPlugin("OldPlugin", wrapped));
    }

    @Test
    void ignoresOtherFailures() {
        Assertions.assertFalse(PluginManager.logLegacyNukkitPlugin("OldPlugin", null));
        Assertions.assertFalse(PluginManager.logLegacyNukkitPlugin("OldPlugin", new NoClassDefFoundError("com/example/Missing")));
        Assertions.assertFalse(PluginManager.logLegacyNukkitPlugin("OldPlugin", new NoClassDefFoundError()));
        Assertions.assertFalse(PluginManager.logLegacyNukkitPlugin("OldPlugin", new IllegalStateException("cn/nukkit/Player")));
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
