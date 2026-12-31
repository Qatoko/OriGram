package org.telegram.utils.settings;

import android.content.SharedPreferences;

public final class IntSetting extends CachedSetting<Integer> {

    private IntSetting(String name, int defaultValue) {
        super(name, defaultValue);
    }

    static IntSetting of(String name, int defaultValue) {
        return new IntSetting(name, defaultValue);
    }

    public int get() {
        return getValue();
    }

    public void set(int value) {
        setValue(value);
    }

    public void reset() {
        resetValue();
    }

    @Override Integer readValue(SharedPreferences preferences) {
        return preferences.getInt(name, defaultValue);
    }

    @Override void writeValue(SharedPreferences.Editor editor, Integer value) {
        editor.putInt(name, value);
    }
}
