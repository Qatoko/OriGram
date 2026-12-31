package org.telegram.utils.settings;

import android.content.SharedPreferences;

public final class FloatSetting extends CachedSetting<Float> {

    private FloatSetting(String name, float defaultValue) {
        super(name, defaultValue);
    }

    static FloatSetting of(String name, float defaultValue) {
        return new FloatSetting(name, defaultValue);
    }

    public float get() {
        return getValue();
    }

    public void set(float value) {
        setValue(value);
    }

    @Override Float readValue(SharedPreferences preferences) {
        return preferences.getFloat(name, defaultValue);
    }

    @Override void writeValue(SharedPreferences.Editor editor, Float value) {
        editor.putFloat(name, value);
    }
}
