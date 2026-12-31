package org.powernukkitx.plugin;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;
import org.powernukkitx.Server;
import org.powernukkitx.lang.BaseLang;

import javax.tools.ToolProvider;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

class JavaPluginLoaderFailureTest {

    @TempDir
    Path directory;

    @Test
    void failedPluginLeavesNoClassLoaderBehind() throws Exception {
        Path source = Files.writeString(directory.resolve("BrokenPlugin.java"), """
                public class BrokenPlugin extends org.powernukkitx.plugin.PluginBase {
                    public BrokenPlugin() {
                        throw new NoClassDefFoundError("cn/nukkit/Player");
                    }
                }
                """);
        Assertions.assertEquals(0, ToolProvider.getSystemJavaCompiler().run(null, null, null,
                "-proc:none", "-classpath", System.getProperty("java.class.path"), source.toString()));
        Path jar = directory.resolve("BrokenPlugin.jar");
        try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(jar))) {
            out.putNextEntry(new JarEntry("plugin.yml"));
            out.write("name: BrokenPlugin\nversion: 1.0\nmain: BrokenPlugin\napi: [\"3.0.0\"]\n".getBytes(StandardCharsets.UTF_8));
            out.putNextEntry(new JarEntry("BrokenPlugin.class"));
            out.write(Files.readAllBytes(directory.resolve("BrokenPlugin.class")));
        }
        Server server = Mockito.mock(Server.class);
        Mockito.when(server.getLanguage()).thenReturn(Mockito.mock(BaseLang.class));
        Mockito.when(server.getPluginPath()).thenReturn(directory.toString());
        JavaPluginLoader loader = new JavaPluginLoader(server);

        Assertions.assertThrows(Throwable.class, () -> loader.loadPlugin(jar.toFile()));

        Assertions.assertTrue(loader.getClassLoaders().isEmpty());
        Assertions.assertNull(loader.getClassByName("BrokenPlugin"));
        // The jar can only be deleted on Windows once the class loader is closed
        Files.delete(jar);
    }
}
