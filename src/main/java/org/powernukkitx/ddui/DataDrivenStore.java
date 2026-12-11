package org.powernukkitx.ddui;

import org.cloudburstmc.protocol.bedrock.data.ddui.*;
import org.cloudburstmc.protocol.bedrock.packet.ClientboundDataStorePacket;
import org.powernukkitx.Player;
import org.powernukkitx.ddui.element.*;
import org.powernukkitx.ddui.properties.*;

import java.util.LinkedHashMap;
import java.util.Map;

final class DataDrivenStore {

    private final String store;
    private final String property;
    private final String prefix;
    private final boolean variables;
    private final Map<String, Integer> versions = new LinkedHashMap<>();

    DataDrivenStore(DataDrivenScreen screen, int formId, boolean variables) {
        this.store = screen.getIdentifier().split(":")[0];
        this.property = screen.getProperty() + "_" + formId;
        this.prefix = store + "." + property + ".";
        this.variables = variables;
    }

    ClientboundDataStorePacket initialize(DataDrivenScreen screen) {
        ClientboundDataStorePacket packet = new ClientboundDataStorePacket();
        collect(screen, packet);
        if (!variables) {
            DataStoreChange change = new DataStoreChange();
            change.setDataStoreName(store);
            change.setProperty(property);
            change.setUpdateCount(1);
            change.setTheNewPropertyValue(screen.toPropertyValue());
            packet.getUpdates().add(change);
        }
        return packet;
    }

    private void collect(ObjectProperty<?> object, ClientboundDataStorePacket packet) {
        for (DataDrivenProperty<?, ?> child : object.getValue().values()) {
            if (child instanceof ObjectProperty<?> nested) {
                collect(nested, packet);
            } else {
                String path = child.getPath();
                if (prefix.length() + path.length() > 1000) {
                    throw new IllegalArgumentException("DDUI variable name exceeds the codec's 1000 character limit");
                }
                versions.put(path, variables ? 1 : 0);
                if (variables) packet.getUpdates().add(change(path, child.getValue(), 1));
            }
        }
    }

    private static DataStorePropertyType type(Object value) {
        return switch (value) {
            case Boolean ignored -> DataStorePropertyType.BOOLEAN;
            case Number ignored -> DataStorePropertyType.DOUBLE;
            case String ignored -> DataStorePropertyType.STRING;
            default -> throw new IllegalArgumentException("Unsupported DDUI value: " + value);
        };
    }

    private DataStoreChange change(String path, Object value, int version) {
        DataStoreChange change = new DataStoreChange();
        change.setVariableName(prefix + path);
        change.setUpdateCount(version);
        DynamicValueType valueType = switch (type(value)) {
            case DOUBLE -> DynamicValueType.NUMBER;
            case BOOLEAN -> DynamicValueType.BOOLEAN;
            case STRING -> DynamicValueType.STRING;
        };
        change.setTheNewPropertyValue(new DynamicValue(valueType, value instanceof Number number ? number.doubleValue() : value));
        return change;
    }

    synchronized ClientboundDataStorePacket update(DataDrivenProperty<?, ?> element, Object value) {
        String path = element.getPath();
        Integer current = versions.get(path);
        if (current == null || current == Integer.MAX_VALUE) return null;

        int next = current + 1;
        ClientboundDataStorePacket packet = new ClientboundDataStorePacket();
        if (variables) {
            packet.getUpdates().add(change(path, value, next));
        } else {
            packet.getUpdates().add(legacyUpdate(path, value, next));
        }
        versions.put(path, next);
        return packet;
    }

    private DataStoreUpdate legacyUpdate(String path, Object value, int version) {
        DataStoreUpdate update = new DataStoreUpdate();
        update.setDataStoreName(store);
        update.setProperty(property);
        update.setPath(path);
        update.setType(type(value));
        update.setData(value instanceof Number number ? number.doubleValue() : value);
        update.setPropertyUpdateCount(1);
        update.setPathUpdateCount(version);
        return update;
    }

    void receive(DataDrivenScreen screen, Player player, DataStoreUpdate update) {
        String path;
        if (variables) {
            String name = update.getVariableName();
            if (name == null || !name.startsWith(prefix)) return;
            path = name.substring(prefix.length());
        } else {
            if (!store.equals(update.getDataStoreName()) || !property.equals(update.getProperty())) return;
            path = update.getPath();
        }

        DataDrivenProperty<?, ?> element = screen.resolvePath(path);
        if (element == null || !element.getPath().equals(path)) return;
        Object value = normalize(element, update.getData());
        if (value == null || !isWritable(element, value)) return;

        synchronized (this) {
            Integer current = versions.get(path);
            if (current == null || current == Integer.MAX_VALUE) return;
            int next = current + 1;
            boolean accepted = variables ? update.getPropertyUpdateCount() == next
                    : update.getPropertyUpdateCount() == 1 && update.getPathUpdateCount() == next;
            if (!accepted) {
                if (variables) {
                    DataStoreUpdate correction = new DataStoreUpdate();
                    correction.setVariableName(prefix + path);
                    correction.setType(type(element.getValue()));
                    Object actual = element.getValue();
                    correction.setData(actual instanceof Number number ? number.doubleValue() : actual);
                    correction.setPropertyUpdateCount(next);
                    versions.put(path, next);
                    ClientboundDataStorePacket packet = new ClientboundDataStorePacket();
                    packet.getUpdates().add(correction);
                    player.sendPacket(packet);
                }
                return;
            }
            versions.put(path, next);
        }

        Observable.withInboundUpdate(player, screen, path, value, () -> element.triggerListeners(player, value));
    }

    synchronized ClientboundDataStorePacket remove() {
        ClientboundDataStorePacket packet = new ClientboundDataStorePacket();
        if (variables) {
            for (String path : versions.keySet()) {
                DataStoreRemoval removal = new DataStoreRemoval();
                removal.setDataStoreName(prefix + path);
                packet.getUpdates().add(removal);
            }
        }
        versions.clear();
        return packet;
    }

    private static Object normalize(DataDrivenProperty<?, ?> property, Object data) {
        if (property instanceof StringProperty && data instanceof String) return data;
        if (property instanceof BooleanProperty && data instanceof Boolean) return data;
        if (property instanceof LongProperty && data instanceof Number number) {
            double value = number.doubleValue();
            if (!Double.isFinite(value) || value != Math.rint(value)
                    || value < -9_007_199_254_740_991d || value > 9_007_199_254_740_991d) return null;
            return (long) value;
        }
        return null;
    }

    private static boolean isWritable(DataDrivenProperty<?, ?> property, Object value) {
        ObjectProperty<?> parent = property.getParent();
        String name = property.getName();
        if (parent instanceof Element<?> element && (element.getDisabled() || !element.getVisibility())) return false;
        if (parent instanceof TextFieldElement field) {
            return "text".equals(name) && field.getTextFieldVisible() && value instanceof String;
        }
        if (parent instanceof ToggleElement) return "toggled".equals(name) && value instanceof Boolean;
        if (parent instanceof SliderElement slider && "value".equals(name) && value instanceof Long n) {
            return n >= slider.getMinValue() && n <= slider.getMaxValue();
        }
        if (parent instanceof DropdownElement dropdown && "value".equals(name) && value instanceof Long n) {
            return dropdown.getProperty("items") instanceof ObjectProperty<?> items
                    && items.getProperty("length") instanceof LongProperty length && n >= 0 && n < length.getValue();
        }
        return (parent instanceof ButtonElement || parent instanceof CloseButtonElement)
                && property instanceof ButtonClickElement && value instanceof Long n && n >= 0;
    }
}
