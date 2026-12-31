package org.telegram.utils.settings;

import android.content.SharedPreferences;

import androidx.annotation.NonNull;

public final class EnumSetting<T extends Enum<T>> extends CachedSetting<T> {

    private EnumSetting(String name, @NonNull T defaultValue) {
        super(name, defaultValue);
    }

    static <T extends Enum<T>> EnumSetting<T> of(String name, @NonNull T defaultValue) {
        return new EnumSetting<>(name, defaultValue);
    }

    public @NonNull T get() {
        return getValue();
    }

    public void reset() {
        resetValue();
    }

    public void set(@NonNull T value) {
        setValue(value);
    }

    @Override T readValue(SharedPreferences preferences) {
        String storedValue = preferences.getString(name, defaultValue.name());
        if (storedValue != null) {
            try {
                return Enum.valueOf(defaultValue.getDeclaringClass(), storedValue);
            } catch (IllegalArgumentException ignore) {
            }
        }
        return defaultValue;
    }

    @Override void writeValue(SharedPreferences.Editor editor, T value) {
        editor.putString(name, value.name());
    }
}
