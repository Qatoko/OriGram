package org.telegram.utils.settings;

import android.content.SharedPreferences;

public final class BooleanSetting extends CachedSetting<Boolean> {

    private BooleanSetting(String name, boolean defaultValue) {
        super(name, defaultValue);
    }

    static BooleanSetting of(String name, boolean defaultValue) {
        return new BooleanSetting(name, defaultValue);
    }

    public boolean get() {
        return getValue();
    }

    public void set(boolean value) {
        setValue(value);
    }

    public void reset() {
        resetValue();
    }

    public boolean isSet() {
        return isPresent();
    }

    public synchronized boolean toggle() {
        boolean next = !getValue();
        setValue(next);
        return next;
    }

    @Override Boolean readValue(SharedPreferences preferences) {
        return preferences.getBoolean(name, defaultValue);
    }

    @Override void writeValue(SharedPreferences.Editor editor, Boolean value) {
        editor.putBoolean(name, value);
    }
}
