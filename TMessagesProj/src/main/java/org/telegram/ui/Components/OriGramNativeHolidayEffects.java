package org.telegram.ui.Components;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.view.View;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.BuildVars;

import java.util.Calendar;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/** Preferences for Telegram's own title decorations, independent of OriGram weather. */
public final class OriGramNativeHolidayEffects {
    public static final int SEASONAL = 0, ALWAYS = 1, OFF = 2;
    public static final int SNOW = 0, FIREWORKS = 1, HAT = 2;
    private static final String[] KEYS = {"snow", "fireworks", "hat"};
    private static final int[] modes = {SEASONAL, SEASONAL, SEASONAL};
    private static final Set<View> hosts = Collections.newSetFromMap(new WeakHashMap<View, Boolean>());
    private static boolean loaded;
    private static int revision;
    private static long nextDateCheck;
    private static boolean newYearDay, hatSeason;
    private static final Runnable DATE_TICK = new Runnable() {
        @Override public void run() {
            nextDateCheck = 0;
            for (View host : hosts) if (host != null) host.invalidate();
            scheduleDateTick();
        }
    };

    private OriGramNativeHolidayEffects() {}

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences("origram_native_holidays", Context.MODE_PRIVATE);
    }

    private static void load() {
        if (loaded) return;
        SharedPreferences p = prefs();
        for (int i = 0; i < KEYS.length; i++) modes[i] = Math.max(SEASONAL, Math.min(OFF, p.getInt(KEYS[i], SEASONAL)));
        loaded = true;
    }

    public static int getMode(int effect) {
        load();
        return modes[effect];
    }

    public static void setMode(int effect, int mode) {
        load();
        mode = Math.max(SEASONAL, Math.min(OFF, mode));
        if (modes[effect] == mode) return;
        modes[effect] = mode;
        prefs().edit().putInt(KEYS[effect], mode).apply();
        revision++;
        for (View host : hosts) if (host != null) host.invalidate();
        scheduleDateTick();
    }

    public static int revision() { return revision; }

    private static void updateDate() {
        long now = SystemClock.elapsedRealtime();
        if (nextDateCheck != 0 && now < nextDateCheck) return;
        nextDateCheck = now + 60_000L;
        Calendar date = Calendar.getInstance();
        int month = date.get(Calendar.MONTH), day = date.get(Calendar.DAY_OF_MONTH);
        newYearDay = month == Calendar.JANUARY && day == 1;
        hatSeason = newYearDay || (month == Calendar.DECEMBER && day >= (BuildVars.DEBUG_PRIVATE_VERSION ? 29 : 31));
    }

    public static boolean isActive(int effect) {
        int mode = getMode(effect);
        if (mode == ALWAYS) return true;
        if (mode == OFF) return false;
        updateDate();
        return effect == SNOW ? newYearDay : hatSeason;
    }

    public static void register(View host) {
        if (hosts.add(host)) scheduleDateTick();
    }

    public static void unregister(View host) {
        if (hosts.remove(host)) scheduleDateTick();
    }

    private static void scheduleDateTick() {
        AndroidUtilities.cancelRunOnUIThread(DATE_TICK);
        load();
        if (!hosts.isEmpty() && (modes[SNOW] == SEASONAL || modes[FIREWORKS] == SEASONAL || modes[HAT] == SEASONAL)) {
            AndroidUtilities.runOnUIThread(DATE_TICK, 60_000L);
        }
    }
}
