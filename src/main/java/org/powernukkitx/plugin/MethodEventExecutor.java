package org.powernukkitx.plugin;

import org.powernukkitx.event.Event;
import org.powernukkitx.event.Listener;
import org.powernukkitx.utils.EventException;
import lombok.extern.slf4j.Slf4j;
import org.objectweb.asm.*;

import java.lang.invoke.MethodHandles;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.concurrent.atomic.AtomicInteger;

import static org.objectweb.asm.Opcodes.*;

/**
 * @author MagicDroidX (Nukkit Project)
 */
@Slf4j
public class MethodEventExecutor implements EventExecutor {

    public static final AtomicInteger compileTime = new AtomicInteger(0);

    private final Method method;

    public MethodEventExecutor(Method method) {
        this.method = method;
    }

    @SuppressWarnings("unchecked")
    @Override
    public void execute(Listener listener, Event event) throws EventException {
        try {
            Class<Event>[] params = (Class<Event>[]) method.getParameterTypes();
            for (Class<Event> param : params) {
                if (param.isAssignableFrom(event.getClass())) {
                    method.invoke(listener, event);
                    break;
                }
            }
        } catch (InvocationTargetException ex) {
            throw new EventException(ex.getCause() != null ? ex.getCause() : ex);
        } catch (ClassCastException ex) {
            log.debug("Ignoring a ClassCastException", ex);
            // We are going to ignore ClassCastException because EntityDamageEvent can't be cast to EntityDamageByEntityEvent
        } catch (Throwable t) {
            throw new EventException(t);
        }
    }

    public Method getMethod() {
        return method;
    }

    /**
     * @deprecated the executor is always defined in the listener's own class loader, so {@code classLoader} is
     * ignored. Use {@link #compile(Class, Method)}.
     */
    @Deprecated(since = "3.1.0", forRemoval = true)
    public static EventExecutor compile(ClassLoader classLoader, Class<? extends Listener> listenerClass, Method method) {
        return compile(listenerClass, method);
    }

    /**
     * Generates an executor that calls {@code method} directly, defined in the listener's package and class loader.
     *
     * @return the executor, or {@code null} if the method is not public or the class cannot be defined
     */
    public static EventExecutor compile(Class<? extends Listener> listenerClass, Method method) {
        if (!Modifier.isPublic(method.getModifiers())) {
            return null;
        }

        MethodHandles.Lookup listenerLookup;
        try {
            listenerLookup = MethodHandles.privateLookupIn(listenerClass, MethodHandles.lookup());
        } catch (IllegalAccessException e) {
            log.warn("Could not compile an event executor for {}, using reflection", method, e);
            return null;
        }

        var eventClass = method.getParameterTypes()[0];
        var eventType = Type.getType(eventClass);
        var listenerType = Type.getType(listenerClass);
        var packageName = listenerClass.getPackageName();
        var internalName = (packageName.isEmpty() ? "" : packageName.replace('.', '/') + "/")
                + "PNXMethodEventExecutor$" + compileTime.incrementAndGet();

        ClassWriter classWriter = new ClassWriter(0);
        FieldVisitor fieldVisitor;
        MethodVisitor methodVisitor;
        classWriter.visit(V17, ACC_PUBLIC | ACC_SUPER, internalName, null, "java/lang/Object", new String[]{"org/powernukkitx/plugin/EventExecutor", "org/powernukkitx/plugin/CompiledExecutor"});
        classWriter.visitSource("EventHandler@" + method.getDeclaringClass().getName() + "#" + method.getName(), null);
        {
            fieldVisitor = classWriter.visitField(ACC_PRIVATE | ACC_FINAL, "originMethod", "Ljava/lang/reflect/Method;", null, null);
            fieldVisitor.visitEnd();
        }
        {
            methodVisitor = classWriter.visitMethod(ACC_PUBLIC, "<init>", "(Ljava/lang/reflect/Method;)V", null, null);
            methodVisitor.visitCode();
            var label0 = new Label();
            methodVisitor.visitLabel(label0);
            methodVisitor.visitLineNumber(13, label0);
            methodVisitor.visitVarInsn(ALOAD, 0);
            methodVisitor.visitMethodInsn(INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
            var label1 = new Label();
            methodVisitor.visitLabel(label1);
            methodVisitor.visitLineNumber(14, label1);
            methodVisitor.visitVarInsn(ALOAD, 0);
            methodVisitor.visitVarInsn(ALOAD, 1);
            methodVisitor.visitFieldInsn(PUTFIELD, internalName, "originMethod", "Ljava/lang/reflect/Method;");
            var label2 = new Label();
            methodVisitor.visitLabel(label2);
            methodVisitor.visitLineNumber(15, label2);
            methodVisitor.visitInsn(RETURN);
            var label3 = new Label();
            methodVisitor.visitLabel(label3);
            methodVisitor.visitLocalVariable("this", "L" + internalName + ";", null, label0, label3, 0);
            methodVisitor.visitLocalVariable("originMethod", "Ljava/lang/reflect/Method;", null, label0, label3, 1);
            methodVisitor.visitMaxs(2, 2);
            methodVisitor.visitEnd();
        }
        {
            methodVisitor = classWriter.visitMethod(ACC_PUBLIC, "execute", "(Lorg/powernukkitx/event/Listener;Lorg/powernukkitx/event/Event;)V", null, new String[]{"org/powernukkitx/utils/EventException"});
            methodVisitor.visitCode();
            var label0 = new Label();
            methodVisitor.visitLabel(label0);
            methodVisitor.visitVarInsn(ALOAD, 2);
            methodVisitor.visitTypeInsn(INSTANCEOF, eventType.getInternalName());
            var label1 = new Label();
            methodVisitor.visitJumpInsn(IFEQ, label1);
            var label2 = new Label();
            methodVisitor.visitLabel(label2);
            methodVisitor.visitVarInsn(ALOAD, 1);
            methodVisitor.visitTypeInsn(CHECKCAST, listenerType.getInternalName());
            methodVisitor.visitVarInsn(ALOAD, 2);
            methodVisitor.visitTypeInsn(CHECKCAST, eventType.getInternalName());
            methodVisitor.visitMethodInsn(INVOKEVIRTUAL, listenerType.getInternalName(), method.getName(), "(" + eventType.getDescriptor() + ")V", false);
            methodVisitor.visitLabel(label1);
            methodVisitor.visitFrame(Opcodes.F_SAME, 0, null, 0, null);
            methodVisitor.visitInsn(RETURN);
            var label3 = new Label();
            methodVisitor.visitLabel(label3);
            methodVisitor.visitLocalVariable("this", "L" + internalName + ";", null, label0, label3, 0);
            methodVisitor.visitLocalVariable("listener", "Lorg/powernukkitx/event/Listener;", null, label0, label3, 1);
            methodVisitor.visitLocalVariable("event", "Lorg/powernukkitx/event/Event;", null, label0, label3, 2);
            methodVisitor.visitMaxs(2, 3);
            methodVisitor.visitEnd();
        }
        {
            methodVisitor = classWriter.visitMethod(ACC_PUBLIC, "getOriginMethod", "()Ljava/lang/reflect/Method;", null, null);
            methodVisitor.visitCode();
            var label0 = new Label();
            methodVisitor.visitLabel(label0);
            methodVisitor.visitVarInsn(ALOAD, 0);
            methodVisitor.visitFieldInsn(GETFIELD, internalName, "originMethod", "Ljava/lang/reflect/Method;");
            methodVisitor.visitInsn(ARETURN);
            var label1 = new Label();
            methodVisitor.visitLabel(label1);
            methodVisitor.visitLocalVariable("this", "L" + internalName + ";", null, label0, label1, 0);
            methodVisitor.visitMaxs(1, 1);
            methodVisitor.visitEnd();
        }
        classWriter.visitEnd();

        try {
            var clazz = listenerLookup.defineClass(classWriter.toByteArray());
            return (EventExecutor) clazz.getConstructor(Method.class).newInstance(method);
        } catch (ReflectiveOperationException | LinkageError e) {
            log.warn("Could not compile an event executor for {}, using reflection", method, e);
            return null;
        }
    }
}
