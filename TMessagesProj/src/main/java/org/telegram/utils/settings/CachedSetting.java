package org.telegram.utils.settings;

import android.content.SharedPreferences;

/** One lazy, thread-safe cache and persistence lifecycle for typed settings. */
abstract class CachedSetting<T> {
    final String name;
    final T defaultValue;
    private volatile State<T> state;

    private static final class State<T> {
        final T value;
        final boolean present;

        State(T value, boolean present) {
            this.value = value;
            this.present = present;
        }
    }

    CachedSetting(String name, T defaultValue) {
        this.name = name;
        this.defaultValue = defaultValue;
    }

    SharedPreferences preferences() {
        return SettingsPreferences.get();
    }

    abstract T readValue(SharedPreferences preferences);
    abstract void writeValue(SharedPreferences.Editor editor, T value);

    private State<T> current() {
        State<T> cached = state;
        if (cached != null) return cached;
        synchronized (this) {
            if (state == null) {
                SharedPreferences preferences = preferences();
                state = new State<>(readValue(preferences), preferences.contains(name));
            }
            return state;
        }
    }

    final T getValue() {
        return current().value;
    }

    final boolean isPresent() {
        return current().present;
    }

    final synchronized void setValue(T value) {
        SharedPreferences.Editor editor = preferences().edit();
        writeValue(editor, value);
        // A null string removes the preference; a cold read then returns the default.
        state = new State<>(value == null ? defaultValue : value, value != null);
        editor.apply();
    }

    final synchronized void resetValue() {
        state = new State<>(defaultValue, false);
        preferences().edit().remove(name).apply();
    }
}
