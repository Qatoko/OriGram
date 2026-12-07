package org.telegram.ui;

import android.app.Activity;
import android.os.Build;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.R;

public class LauncherIconController {
    /**
     * The APK can have a different application icon after an in-place install.
     * Component enabled states survive that install, so synchronize once when
     * the packaged icon changes, not on every launch (ordinary launcher-only
     * selections must remain independent).
     */
    public static LauncherIcon getSystemIcon() {
        Context ctx = ApplicationLoader.applicationContext;
        PackageManager pm = ctx.getPackageManager();
        try {
            int systemIcon = pm.getApplicationInfo(ctx.getPackageName(), 0).icon;
            if (systemIcon != 0) {
                for (LauncherIcon icon : LauncherIcon.values()) {
                    try {
                        int aliasIcon = pm.getActivityInfo(icon.getComponentName(ctx),
                                PackageManager.MATCH_DISABLED_COMPONENTS).icon;
                        if (aliasIcon == systemIcon) {
                            return icon;
                        }
                    } catch (PackageManager.NameNotFoundException e) {
                        FileLog.e(e);
                    }
                }
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
        return null;
    }

    public static LauncherIcon getSelectedIcon() {
        for (LauncherIcon icon : LauncherIcon.values()) {
            if (isEnabled(icon)) return icon;
        }
        LauncherIcon system = getSystemIcon();
        return system == null ? LauncherIcon.DEFAULT : system;
    }

    public static void tryFixLauncherIconIfNeeded() {
        Context ctx = ApplicationLoader.applicationContext;
        android.content.SharedPreferences prefs = ctx.getSharedPreferences("origram_launcher_icon", Context.MODE_PRIVATE);
        LauncherIcon systemIcon = getSystemIcon();
        String previousCommit = prefs.getString("installed_build_commit", null);
        String currentCommit = org.telegram.messenger.BuildVars.ORIGRAM_BUILD_COMMIT;
        boolean sameBuild = previousCommit != null && previousCommit.equals(currentCommit);
        if (systemIcon != null) {
            String previous = prefs.getString("installed_system_icon", null);
            // On migration, preserve existing ordinary launcher selections on
            // the standard APK, but adopt a nonstandard packaged system icon.
            boolean changed = previous == null ? systemIcon != LauncherIcon.DEFAULT : !systemIcon.key.equals(previous);
            // If the launcher followed the old system icon, it should follow
            // the new packaged icon as well. Independent launcher choices survive.
            String selected = prefs.getString("selected_launcher_icon", null);
            boolean followedPrevious = previous != null && previous.equals(selected);
            if (previous != null && selected == null) {
                for (LauncherIcon candidate : LauncherIcon.values()) {
                    if (candidate.key.equals(previous) && isEnabled(candidate)) {
                        followedPrevious = true;
                        break;
                    }
                }
            }
            boolean migrateMismatch = !prefs.getBoolean("system_icon_sync_v2", false)
                    && prefs.getBoolean("system_mode", false);
            boolean updateInstalled = currentCommit != null && currentCommit.equals(prefs.getString("pending_global_icon_commit", ""));
            boolean newBuild = previousCommit != null && !sameBuild;
            if (updateInstalled || newBuild || changed && (sameBuild || followedPrevious || previous == null && previousCommit == null)
                    || migrateMismatch) {
                setIcon(systemIcon);
                if (updateInstalled || newBuild) {
                    prefs.edit().putBoolean("system_mode", true).remove("pending_global_icon_commit").apply();
                }
            }
            prefs.edit().putBoolean("system_icon_sync_v2", true).apply();
            if (!systemIcon.key.equals(previous)) {
                prefs.edit().putString("installed_system_icon", systemIcon.key).apply();
            }
        }
        if (currentCommit != null && !currentCommit.isEmpty()) {
            prefs.edit().putString("installed_build_commit", currentCommit).apply();
        }
        LauncherIcon active = null;
        int enabledCount = 0;
        for (LauncherIcon icon : LauncherIcon.values()) {
            if (isEnabled(icon)) {
                if (active == null) {
                    active = icon;
                }
                enabledCount++;
            }
        }
        String saved = prefs.getString("selected_launcher_icon", null);
        LauncherIcon preferred = null;
        for (LauncherIcon icon : LauncherIcon.values()) {
            if (icon.key.equals(saved)) {
                preferred = icon;
                break;
            }
        }
        if (preferred == null) {
            preferred = active != null ? active : systemIcon != null ? systemIcon : LauncherIcon.DEFAULT;
        }
        if (enabledCount != 1 || active != preferred) {
            setIcon(preferred);
        } else if (saved == null) {
            prefs.edit().putString("selected_launcher_icon", preferred.key).apply();
        }
    }

    public static boolean isEnabled(LauncherIcon icon) {
        Context ctx = ApplicationLoader.applicationContext;
        int i = ctx.getPackageManager().getComponentEnabledSetting(icon.getComponentName(ctx));
        return i == PackageManager.COMPONENT_ENABLED_STATE_ENABLED || i == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && icon == LauncherIcon.DEFAULT;
    }

    // The small status-bar notification icon follows the actual launcher
    // choice, not the APK's application icon or the current settings mode.
    public static int getNotificationIcon() {
        try {
            for (LauncherIcon icon : LauncherIcon.values()) {
                if (isEnabled(icon)) {
                    return icon.key.startsWith("Telegram") ? R.drawable.notification_telegram : R.drawable.notification;
                }
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
        return R.drawable.notification;
    }

    public static void setIcon(LauncherIcon icon) {
        Context ctx = ApplicationLoader.applicationContext;
        PackageManager pm = ctx.getPackageManager();
        // Enable the destination first, so there is always a launcher entry.
        if (!isEnabled(icon)) {
            pm.setComponentEnabledSetting(icon.getComponentName(ctx),
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP);
        }
        for (LauncherIcon i : LauncherIcon.values()) {
            if (i != icon && isEnabled(i)) {
                pm.setComponentEnabledSetting(i.getComponentName(ctx),
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP);
            }
        }
        ctx.getSharedPreferences("origram_launcher_icon", Context.MODE_PRIVATE).edit()
                .putString("selected_launcher_icon", icon.key).apply();
    }

    // Android persists this theme for future starting windows, before our process is created.
    public static void updateSplashScreenTheme(Activity activity) {
        if (activity == null || Build.VERSION.SDK_INT < 31) {
            return;
        }
        try {
            LauncherIcon selected = LauncherIcon.DEFAULT;
            for (LauncherIcon icon : LauncherIcon.values()) {
                if (isEnabled(icon)) {
                    selected = icon;
                    break;
                }
            }
            activity.getSplashScreen().setSplashScreenTheme(selected.splashTheme);
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    public enum LauncherIcon {
        DEFAULT("DefaultIcon", R.drawable.origram_icon_sky_background, R.drawable.origram_icon_sky_foreground, R.string.OriGramIconSky, R.style.OriGramSplashSky),
        SHADOW("NoxIcon", R.drawable.origram_icon_shadow_background, R.drawable.origram_icon_shadow_foreground, R.string.OriGramIconShadow, R.style.OriGramSplashShadow),
        RETRO("PremiumIcon", R.drawable.origram_icon_retro_background, R.drawable.origram_icon_retro_foreground, R.string.OriGramIconRetro, R.style.OriGramSplashRetro),
        ORIGRAM_VINTAGE("TurboIcon", R.drawable.origram_icon_vintage_background, R.drawable.origram_icon_vintage_foreground, R.string.OriGramIconVintage, R.style.OriGramSplashVintage),
        KRAFT("AquaIcon", R.drawable.origram_icon_dark_background, R.drawable.origram_icon_dark_foreground, R.string.OriGramIconKraft, R.style.OriGramSplashDark),
        VINTAGE("VintageIcon", R.drawable.origram_icon_light_background, R.drawable.origram_icon_light_foreground, R.string.OriGramIconPaper, R.style.OriGramSplashLight),
        TELEGRAM_DEFAULT("TelegramDefaultIcon", R.drawable.icon_background_sa, R.mipmap.icon_foreground_sa, R.string.OriGramIconTelegram, R.style.OriGramSplashTelegramDefault),
        AQUA("TelegramAquaIcon", R.drawable.icon_4_background_sa, R.mipmap.icon_foreground_sa, R.string.AppIconAqua, R.style.OriGramSplashTelegramAqua, false),
        PREMIUM("TelegramPremiumIcon", R.drawable.icon_3_background_sa, R.mipmap.icon_3_foreground_sa, R.string.AppIconPremium, R.style.OriGramSplashTelegramPremium, true),
        TURBO("TelegramTurboIcon", R.drawable.icon_5_background_sa, R.mipmap.icon_5_foreground_sa, R.string.AppIconTurbo, R.style.OriGramSplashTelegramTurbo, true),
        NOX("TelegramNoxIcon", R.mipmap.icon_2_background_sa, R.mipmap.icon_foreground_sa, R.string.AppIconNox, R.style.OriGramSplashTelegramNox, true);

        public final String key;
        public final int background;
        public final int foreground;
        public final int title;
        public final boolean premium;
        public final int splashTheme;

        private ComponentName componentName;

        public ComponentName getComponentName(Context ctx) {
            if (componentName == null) {
                componentName = new ComponentName(ctx.getPackageName(), "org.telegram.messenger." + key);
            }
            return componentName;
        }

        LauncherIcon(String key, int background, int foreground, int title, int splashTheme) {
            this(key, background, foreground, title, splashTheme, false);
        }

        LauncherIcon(String key, int background, int foreground, int title, int splashTheme, boolean premium) {
            this.key = key;
            this.background = background;
            this.foreground = foreground;
            this.title = title;
            this.splashTheme = splashTheme;
            this.premium = premium;
        }
    }
}
