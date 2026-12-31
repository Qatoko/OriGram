package org.telegram.utils.settings;

import android.content.SharedPreferences;

import androidx.annotation.Nullable;

public final class StringSetting extends CachedSetting<String> {

    private StringSetting(String name, @Nullable String defaultValue) {
        super(name, defaultValue);
    }

    static StringSetting of(String name, @Nullable String defaultValue) {
        return new StringSetting(name, defaultValue);
    }

    public @Nullable String get() {
        return getValue();
    }

    public void set(@Nullable String value) {
        setValue(value);
    }

    @Override String readValue(SharedPreferences preferences) {
        return preferences.getString(name, defaultValue);
    }

    @Override void writeValue(SharedPreferences.Editor editor, String value) {
        editor.putString(name, value);
    }
}
