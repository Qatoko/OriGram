package org.telegram.utils.settings;

import android.content.SharedPreferences;

public final class LongSetting extends CachedSetting<Long> {

    private LongSetting(String name, long defaultValue) {
        super(name, defaultValue);
    }

    static LongSetting of(String name, long defaultValue) {
        return new LongSetting(name, defaultValue);
    }

    public long get() {
        return getValue();
    }

    public void set(long value) {
        setValue(value);
    }

    @Override Long readValue(SharedPreferences preferences) {
        return preferences.getLong(name, defaultValue);
    }

    @Override void writeValue(SharedPreferences.Editor editor, Long value) {
        editor.putLong(name, value);
    }
}
