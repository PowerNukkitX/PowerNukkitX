package org.powernukkitx.plugin;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.powernukkitx.event.Event;
import org.powernukkitx.event.Listener;

import java.io.IOException;
import java.io.InputStream;
import java.util.Objects;

/**
 * Verifies compiled event executors call the handler directly and only for matching events.
 */
public class MethodEventExecutorTest {

    public static class CountingEvent extends Event {
    }

    public static class OtherEvent extends Event {
    }

    public static class PublicListener implements Listener {
        int calls;
        CountingEvent received;

        public void onEvent(CountingEvent event) {
            calls++;
            received = event;
        }
    }

    static class PackagePrivateListener implements Listener {
        int calls;
        CountingEvent received;

        public void onEvent(CountingEvent event) {
            calls++;
            received = event;
        }
    }

    @Test
    void compiledExecutorInvokesPublicListener() throws Exception {
        PublicListener listener = new PublicListener();
        EventExecutor executor = MethodEventExecutor.compile(PublicListener.class,
                PublicListener.class.getMethod("onEvent", CountingEvent.class));

        Assertions.assertNotNull(executor);
        Assertions.assertInstanceOf(CompiledExecutor.class, executor);
        CountingEvent event = new CountingEvent();
        executor.execute(listener, event);
        executor.execute(listener, new OtherEvent());
        Assertions.assertEquals(1, listener.calls);
        Assertions.assertSame(event, listener.received);
        Assertions.assertEquals("onEvent", ((CompiledExecutor) executor).getOriginMethod().getName());
    }

    @Test
    void compiledExecutorInvokesPackagePrivateListener() throws Exception {
        PackagePrivateListener listener = new PackagePrivateListener();
        EventExecutor executor = MethodEventExecutor.compile(PackagePrivateListener.class,
                PackagePrivateListener.class.getMethod("onEvent", CountingEvent.class));

        Assertions.assertNotNull(executor);
        CountingEvent event = new CountingEvent();
        executor.execute(listener, event);
        Assertions.assertEquals(1, listener.calls);
        Assertions.assertSame(event, listener.received);
    }

    @Test
    void compiledExecutorInvokesListenerFromAnotherClassLoader() throws Exception {
        Class<? extends Listener> listenerClass = new IsolatingClassLoader(getClass().getClassLoader())
                .define(IsolatedListener.class.getName()).asSubclass(Listener.class);
        Assertions.assertNotSame(IsolatedListener.class, listenerClass);
        Listener listener = listenerClass.getConstructor().newInstance();

        EventExecutor executor = MethodEventExecutor.compile(listenerClass, listenerClass.getMethod("onEvent", CountingEvent.class));

        Assertions.assertInstanceOf(CompiledExecutor.class, executor);
        CountingEvent event = new CountingEvent();
        executor.execute(listener, event);
        Assertions.assertSame(event, listenerClass.getField("received").get(listener));
    }

    public static class IsolatedListener implements Listener {
        public CountingEvent received;

        public void onEvent(CountingEvent event) {
            received = event;
        }
    }

    private static final class IsolatingClassLoader extends ClassLoader {
        IsolatingClassLoader(ClassLoader parent) {
            super(parent);
        }

        Class<?> define(String name) throws IOException {
            try (InputStream in = getParent().getResourceAsStream(name.replace('.', '/') + ".class")) {
                byte[] bytes = Objects.requireNonNull(in, name).readAllBytes();
                return defineClass(name, bytes, 0, bytes.length);
            }
        }
    }
}
