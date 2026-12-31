package org.telegram.utils.recorder.audio;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.OriGramSettingsStrings;

import java.util.ArrayList;
import java.util.LinkedHashMap;

/** Local, device-wide voice profiles. Built-in IDs are stable; custom IDs are never reused. */
public final class OriGramVoicePresets {
    public static final int BUILTIN_COUNT = 6;
    public static final int PITCH_MIN = 50, PITCH_MAX = 180;
    public static final int MODULATION_MIN = 0, MODULATION_MAX = 100;
    public static final int FREQUENCY_MIN = 10, FREQUENCY_MAX = 100;
    public static final int ECHO_MIN = 0, ECHO_MAX = 80;
    public static final int DELAY_MIN = 50, DELAY_MAX = 600;
    private static final String[] KEYS = {"voice_effect_original", "voice_effect_low", "voice_effect_high",
            "voice_effect_robot", "voice_effect_demon", "voice_effect_echo"};
    private static final LinkedHashMap<Integer, Preset> overrides = new LinkedHashMap<>();
    private static boolean loaded;
    private static int nextId = BUILTIN_COUNT;

    private OriGramVoicePresets() {}

    public static final class Preset {
        public final int id, pitch, speed, modulation, frequency, echo, delay;
        public final String customName;

        public Preset(int id, String customName, int pitch, int speed, int modulation,
                      int frequency, int echo, int delay) {
            this.id = id;
            this.customName = customName == null ? "" : customName.trim();
            this.pitch = clamp(pitch, PITCH_MIN, PITCH_MAX);
            this.speed = clamp(speed, 0, OriGramVoiceEffects.SPEED_COUNT - 1);
            this.modulation = clamp(modulation, MODULATION_MIN, MODULATION_MAX);
            this.frequency = clamp(frequency, FREQUENCY_MIN, FREQUENCY_MAX);
            this.echo = clamp(echo, ECHO_MIN, ECHO_MAX);
            this.delay = clamp(delay, DELAY_MIN, DELAY_MAX);
        }
        public boolean builtin() { return id >= 0 && id < BUILTIN_COUNT; }
        public String title() {
            return builtin() ? OriGramSettingsStrings.ogText(KEYS[id]) : customName;
        }
    }

    private static int clamp(int x, int min, int max) {
        return Math.max(min, Math.min(max, x));
    }

    private static SharedPreferences preferences() {
        return ApplicationLoader.applicationContext.getSharedPreferences("origram_voice_presets", Context.MODE_PRIVATE);
    }

    public static Preset defaults(int id) {
        return new Preset(id, "", id == 1 ? 76 : id == 2 ? 134 : id == 4 ? 64 : 100,
                OriGramVoiceEffects.NORMAL_SPEED, id == 3 ? 75 : id == 4 ? 15 : 0,
                id == 4 ? 28 : 45, id == 5 ? 30 : 0, 190);
    }

    private static void load() {
        if (loaded) return;
        try {
            SharedPreferences p = preferences();
            nextId = Math.max(BUILTIN_COUNT, p.getInt("next", BUILTIN_COUNT));
            JSONArray data = new JSONArray(p.getString("presets", "[]"));
            for (int i = 0; i < data.length(); i++) {
                JSONObject o = data.optJSONObject(i);
                if (o == null) continue;
                int id = o.optInt("id", -1);
                String name = o.optString("name", "").trim();
                if (id < 1 || id == Integer.MAX_VALUE || (id >= BUILTIN_COUNT && name.isEmpty())) continue;
                Preset d = defaults(id);
                overrides.put(id, new Preset(id, name, o.optInt("pitch", d.pitch), o.optInt("speed", d.speed),
                        o.optInt("modulation", d.modulation), o.optInt("frequency", d.frequency),
                        o.optInt("echo", d.echo), o.optInt("delay", d.delay)));
                nextId = Math.max(nextId, id + 1);
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
        loaded = true;
    }

    public static synchronized Preset get(int id) {
        load();
        Preset preset = overrides.get(id);
        if (preset != null) return preset;
        return defaults(id >= 0 && id < BUILTIN_COUNT ? id : 0);
    }

    public static synchronized ArrayList<Preset> all() {
        load();
        ArrayList<Preset> list = new ArrayList<>();
        for (int i = 0; i < BUILTIN_COUNT; i++) list.add(get(i));
        for (Preset preset : overrides.values()) if (!preset.builtin()) list.add(preset);
        return list;
    }

    public static synchronized Preset save(Preset draft) {
        load();
        if (draft.id == 0) return defaults(0);
        int id = draft.id < 0 ? nextId++ : draft.id;
        String name = draft.customName.trim();
        if (id >= BUILTIN_COUNT && name.isEmpty()) throw new IllegalArgumentException("Empty preset name");
        Preset saved = new Preset(id, name, draft.pitch, draft.speed, draft.modulation,
                draft.frequency, draft.echo, draft.delay);
        overrides.put(id, saved);
        persist();
        return saved;
    }

    /** Reset a built-in or remove a custom profile. Original always stays unmodified. */
    public static synchronized void resetOrDelete(int id) {
        load();
        if (id <= 0) return;
        overrides.remove(id);
        persist();
    }

    private static void persist() {
        try {
            JSONArray data = new JSONArray();
            for (Preset p : overrides.values()) {
                JSONObject o = new JSONObject();
                o.put("id", p.id); o.put("name", p.customName); o.put("pitch", p.pitch);
                o.put("speed", p.speed); o.put("modulation", p.modulation); o.put("frequency", p.frequency);
                o.put("echo", p.echo); o.put("delay", p.delay);
                data.put(o);
            }
            preferences().edit().putString("presets", data.toString()).putInt("next", nextId).apply();
        } catch (Exception e) {
            FileLog.e(e);
        }
    }
}
