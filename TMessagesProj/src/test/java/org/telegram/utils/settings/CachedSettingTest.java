package org.telegram.utils.settings;

import android.content.SharedPreferences;

import org.junit.Test;

import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.*;

public class CachedSettingTest {
    private static final class Store {
        final Map<String, Object> values = new HashMap<>();
        int reads;
        final SharedPreferences.Editor editor = (SharedPreferences.Editor) Proxy.newProxyInstance(
                SharedPreferences.Editor.class.getClassLoader(),
                new Class<?>[] {SharedPreferences.Editor.class}, (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "putInt": values.put((String) args[0], (Integer) args[1]); return proxy;
                        case "putString":
                            if (args[1] == null) values.remove((String) args[0]);
                            else values.put((String) args[0], args[1]);
                            return proxy;
                        case "remove": values.remove((String) args[0]); return proxy;
                        case "apply": return null;
                        default: throw new UnsupportedOperationException(method.getName());
                    }
                });
        final SharedPreferences preferences = (SharedPreferences) Proxy.newProxyInstance(
                SharedPreferences.class.getClassLoader(),
                new Class<?>[] {SharedPreferences.class}, (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "contains": return values.containsKey(args[0]);
                        case "getInt": reads++; return values.getOrDefault(args[0], (Integer) args[1]);
                        case "getString": reads++; return values.getOrDefault(args[0], args[1]);
                        case "edit": return editor;
                        default: throw new UnsupportedOperationException(method.getName());
                    }
                });
    }

    private static final class Setting extends CachedSetting<Integer> {
        final Store store;
        Setting(Store store) { super("test", 42); this.store = store; }
        @Override SharedPreferences preferences() { return store.preferences; }
        @Override Integer readValue(SharedPreferences preferences) {
            return preferences.getInt(name, defaultValue);
        }
        @Override void writeValue(SharedPreferences.Editor editor, Integer value) {
            editor.putInt(name, value);
        }
    }

    private static CachedSetting<String> stringSetting(Store store, String defaultValue) {
        return new CachedSetting<String>("string", defaultValue) {
            @Override SharedPreferences preferences() { return store.preferences; }
            @Override String readValue(SharedPreferences preferences) {
                return preferences.getString(name, defaultValue);
            }
            @Override void writeValue(SharedPreferences.Editor editor, String value) {
                editor.putString(name, value);
            }
        };
    }

    @Test public void nullStringRemovesOverrideAndUsesDefault() {
        Store store = new Store();
        CachedSetting<String> setting = stringSetting(store, "default");
        setting.setValue("custom");
        setting.setValue(null);
        assertFalse(setting.isPresent());
        assertFalse(store.values.containsKey("string"));
        assertEquals("default", setting.getValue());
        assertEquals(setting.getValue(), stringSetting(store, "default").getValue());
    }

    @Test public void nullDefaultAndEmptyStringRemainDistinct() {
        Store store = new Store();
        CachedSetting<String> setting = stringSetting(store, null);
        setting.setValue("");
        assertTrue(setting.isPresent());
        assertEquals("", setting.getValue());
        setting.setValue(null);
        assertFalse(setting.isPresent());
        assertNull(setting.getValue());
        assertNull(stringSetting(store, null).getValue());
    }

    @Test public void lazyReadAndExplicitDefault() {
        Store store = new Store();
        Setting setting = new Setting(store);
        assertEquals(0, store.reads);
        assertEquals(Integer.valueOf(42), setting.getValue());
        assertFalse(setting.isPresent());
        assertEquals(1, store.reads);
        setting.setValue(42);
        assertTrue(setting.isPresent());
        assertEquals(Integer.valueOf(42), store.values.get("test"));
        assertEquals(1, store.reads);
    }

    @Test public void readsExistingValueAndResetRemovesOverride() {
        Store store = new Store();
        store.values.put("test", 19);
        Setting setting = new Setting(store);
        assertTrue(setting.isPresent());
        assertEquals(Integer.valueOf(19), setting.getValue());
        setting.resetValue();
        assertFalse(setting.isPresent());
        assertEquals(Integer.valueOf(42), setting.getValue());
        assertFalse(store.values.containsKey("test"));
        assertEquals(1, store.reads);
        assertEquals(Integer.valueOf(42), new Setting(store).getValue());
    }

    @Test public void writeBeforeReadDoesNotLoadOldValue() {
        Store store = new Store();
        store.values.put("test", 19);
        Setting setting = new Setting(store);
        setting.setValue(7);
        assertEquals(Integer.valueOf(7), setting.getValue());
        assertTrue(setting.isPresent());
        assertEquals(0, store.reads);
        assertEquals(Integer.valueOf(7), new Setting(store).getValue());
    }
}
