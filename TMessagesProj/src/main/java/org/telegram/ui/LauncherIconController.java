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
        LauncherIcon system = getSystemIcon();
        return system == null || system.key.startsWith("Telegram") ? LauncherIcon.DEFAULT : system;
    }

    public static void tryFixLauncherIconIfNeeded() {
        Context ctx = ApplicationLoader.applicationContext;
        android.content.SharedPreferences prefs = ctx.getSharedPreferences("origram_launcher_icon", Context.MODE_PRIVATE);
        LauncherIcon systemIcon = getSystemIcon();
        LauncherIcon target = systemIcon == null || systemIcon.key.startsWith("Telegram") ? LauncherIcon.DEFAULT : systemIcon;
        try {
            setIcon(target);
        } catch (Exception e) {
            FileLog.e(e);
        }
        prefs.edit().putBoolean("system_mode", true)
            .putString("installed_system_icon", target.key)
            .putString("installed_build_commit", org.telegram.messenger.BuildVars.ORIGRAM_BUILD_COMMIT)
            .remove("pending_global_icon_commit").apply();
    }

    public static boolean isEnabled(LauncherIcon icon) {
        Context ctx = ApplicationLoader.applicationContext;
        int i = ctx.getPackageManager().getComponentEnabledSetting(icon.getComponentName(ctx));
        return i == PackageManager.COMPONENT_ENABLED_STATE_ENABLED || i == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && icon == LauncherIcon.DEFAULT;
    }

    // The small status-bar notification icon follows the actual launcher
    // choice, not the APK's application icon or the current settings mode.
    public static int getNotificationIcon() {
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
