package org.telegram.ui;

import android.app.Activity;
import android.os.Build;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.Theme;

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


    // The OS draws starting windows before this process can read its preferences.
    // These resource-backed variants are selected when the active app theme changes.
    private static final int[] SPLASH_COLORS = {
        0xFF000000, 0xFF101010, 0xFF181819, 0xFF202020, 0xFF282828, 0xFF303030, 0xFF404040, 0xFF151E27, 0xFF1D2733, 0xFF1F2732, 0xFF242D39, 0xFF303C4A, 0xFF202830, 0xFF222B25, 0xFF292331, 0xFF352A23, 0xFF45404A, 0xFF606060, 0xFF808080, 0xFFAAAAAA, 0xFFCCCCCC, 0xFFE0E0E0, 0xFFECECEC, 0xFFF5F5F5, 0xFFFFFFFF, 0xFFEAF1F5, 0xFFF3EDE4, 0xFFEAF1E8, 0xFFF0EAF4
    };
    private static final int[][] SPLASH_STYLES = {
        {R.style.OriGramSplashDark,
            R.style.OriGramSplashDarkBg0,
            R.style.OriGramSplashDarkBg1,
            R.style.OriGramSplashDarkBg2,
            R.style.OriGramSplashDarkBg3,
            R.style.OriGramSplashDarkBg4,
            R.style.OriGramSplashDarkBg5,
            R.style.OriGramSplashDarkBg6,
            R.style.OriGramSplashDarkBg7,
            R.style.OriGramSplashDarkBg8,
            R.style.OriGramSplashDarkBg9,
            R.style.OriGramSplashDarkBg10,
            R.style.OriGramSplashDarkBg11,
            R.style.OriGramSplashDarkBg12,
            R.style.OriGramSplashDarkBg13,
            R.style.OriGramSplashDarkBg14,
            R.style.OriGramSplashDarkBg15,
            R.style.OriGramSplashDarkBg16,
            R.style.OriGramSplashDarkBg17,
            R.style.OriGramSplashDarkBg18,
            R.style.OriGramSplashDarkBg19,
            R.style.OriGramSplashDarkBg20,
            R.style.OriGramSplashDarkBg21,
            R.style.OriGramSplashDarkBg22,
            R.style.OriGramSplashDarkBg23,
            R.style.OriGramSplashDarkBg24,
            R.style.OriGramSplashDarkBg25,
            R.style.OriGramSplashDarkBg26,
            R.style.OriGramSplashDarkBg27,
            R.style.OriGramSplashDarkBg28
        },
        {R.style.OriGramSplashLight,
            R.style.OriGramSplashLightBg0,
            R.style.OriGramSplashLightBg1,
            R.style.OriGramSplashLightBg2,
            R.style.OriGramSplashLightBg3,
            R.style.OriGramSplashLightBg4,
            R.style.OriGramSplashLightBg5,
            R.style.OriGramSplashLightBg6,
            R.style.OriGramSplashLightBg7,
            R.style.OriGramSplashLightBg8,
            R.style.OriGramSplashLightBg9,
            R.style.OriGramSplashLightBg10,
            R.style.OriGramSplashLightBg11,
            R.style.OriGramSplashLightBg12,
            R.style.OriGramSplashLightBg13,
            R.style.OriGramSplashLightBg14,
            R.style.OriGramSplashLightBg15,
            R.style.OriGramSplashLightBg16,
            R.style.OriGramSplashLightBg17,
            R.style.OriGramSplashLightBg18,
            R.style.OriGramSplashLightBg19,
            R.style.OriGramSplashLightBg20,
            R.style.OriGramSplashLightBg21,
            R.style.OriGramSplashLightBg22,
            R.style.OriGramSplashLightBg23,
            R.style.OriGramSplashLightBg24,
            R.style.OriGramSplashLightBg25,
            R.style.OriGramSplashLightBg26,
            R.style.OriGramSplashLightBg27,
            R.style.OriGramSplashLightBg28
        },
        {R.style.OriGramSplashSky,
            R.style.OriGramSplashSkyBg0,
            R.style.OriGramSplashSkyBg1,
            R.style.OriGramSplashSkyBg2,
            R.style.OriGramSplashSkyBg3,
            R.style.OriGramSplashSkyBg4,
            R.style.OriGramSplashSkyBg5,
            R.style.OriGramSplashSkyBg6,
            R.style.OriGramSplashSkyBg7,
            R.style.OriGramSplashSkyBg8,
            R.style.OriGramSplashSkyBg9,
            R.style.OriGramSplashSkyBg10,
            R.style.OriGramSplashSkyBg11,
            R.style.OriGramSplashSkyBg12,
            R.style.OriGramSplashSkyBg13,
            R.style.OriGramSplashSkyBg14,
            R.style.OriGramSplashSkyBg15,
            R.style.OriGramSplashSkyBg16,
            R.style.OriGramSplashSkyBg17,
            R.style.OriGramSplashSkyBg18,
            R.style.OriGramSplashSkyBg19,
            R.style.OriGramSplashSkyBg20,
            R.style.OriGramSplashSkyBg21,
            R.style.OriGramSplashSkyBg22,
            R.style.OriGramSplashSkyBg23,
            R.style.OriGramSplashSkyBg24,
            R.style.OriGramSplashSkyBg25,
            R.style.OriGramSplashSkyBg26,
            R.style.OriGramSplashSkyBg27,
            R.style.OriGramSplashSkyBg28
        },
        {R.style.OriGramSplashShadow,
            R.style.OriGramSplashShadowBg0,
            R.style.OriGramSplashShadowBg1,
            R.style.OriGramSplashShadowBg2,
            R.style.OriGramSplashShadowBg3,
            R.style.OriGramSplashShadowBg4,
            R.style.OriGramSplashShadowBg5,
            R.style.OriGramSplashShadowBg6,
            R.style.OriGramSplashShadowBg7,
            R.style.OriGramSplashShadowBg8,
            R.style.OriGramSplashShadowBg9,
            R.style.OriGramSplashShadowBg10,
            R.style.OriGramSplashShadowBg11,
            R.style.OriGramSplashShadowBg12,
            R.style.OriGramSplashShadowBg13,
            R.style.OriGramSplashShadowBg14,
            R.style.OriGramSplashShadowBg15,
            R.style.OriGramSplashShadowBg16,
            R.style.OriGramSplashShadowBg17,
            R.style.OriGramSplashShadowBg18,
            R.style.OriGramSplashShadowBg19,
            R.style.OriGramSplashShadowBg20,
            R.style.OriGramSplashShadowBg21,
            R.style.OriGramSplashShadowBg22,
            R.style.OriGramSplashShadowBg23,
            R.style.OriGramSplashShadowBg24,
            R.style.OriGramSplashShadowBg25,
            R.style.OriGramSplashShadowBg26,
            R.style.OriGramSplashShadowBg27,
            R.style.OriGramSplashShadowBg28
        },
        {R.style.OriGramSplashRetro,
            R.style.OriGramSplashRetroBg0,
            R.style.OriGramSplashRetroBg1,
            R.style.OriGramSplashRetroBg2,
            R.style.OriGramSplashRetroBg3,
            R.style.OriGramSplashRetroBg4,
            R.style.OriGramSplashRetroBg5,
            R.style.OriGramSplashRetroBg6,
            R.style.OriGramSplashRetroBg7,
            R.style.OriGramSplashRetroBg8,
            R.style.OriGramSplashRetroBg9,
            R.style.OriGramSplashRetroBg10,
            R.style.OriGramSplashRetroBg11,
            R.style.OriGramSplashRetroBg12,
            R.style.OriGramSplashRetroBg13,
            R.style.OriGramSplashRetroBg14,
            R.style.OriGramSplashRetroBg15,
            R.style.OriGramSplashRetroBg16,
            R.style.OriGramSplashRetroBg17,
            R.style.OriGramSplashRetroBg18,
            R.style.OriGramSplashRetroBg19,
            R.style.OriGramSplashRetroBg20,
            R.style.OriGramSplashRetroBg21,
            R.style.OriGramSplashRetroBg22,
            R.style.OriGramSplashRetroBg23,
            R.style.OriGramSplashRetroBg24,
            R.style.OriGramSplashRetroBg25,
            R.style.OriGramSplashRetroBg26,
            R.style.OriGramSplashRetroBg27,
            R.style.OriGramSplashRetroBg28
        },
        {R.style.OriGramSplashVintage,
            R.style.OriGramSplashVintageBg0,
            R.style.OriGramSplashVintageBg1,
            R.style.OriGramSplashVintageBg2,
            R.style.OriGramSplashVintageBg3,
            R.style.OriGramSplashVintageBg4,
            R.style.OriGramSplashVintageBg5,
            R.style.OriGramSplashVintageBg6,
            R.style.OriGramSplashVintageBg7,
            R.style.OriGramSplashVintageBg8,
            R.style.OriGramSplashVintageBg9,
            R.style.OriGramSplashVintageBg10,
            R.style.OriGramSplashVintageBg11,
            R.style.OriGramSplashVintageBg12,
            R.style.OriGramSplashVintageBg13,
            R.style.OriGramSplashVintageBg14,
            R.style.OriGramSplashVintageBg15,
            R.style.OriGramSplashVintageBg16,
            R.style.OriGramSplashVintageBg17,
            R.style.OriGramSplashVintageBg18,
            R.style.OriGramSplashVintageBg19,
            R.style.OriGramSplashVintageBg20,
            R.style.OriGramSplashVintageBg21,
            R.style.OriGramSplashVintageBg22,
            R.style.OriGramSplashVintageBg23,
            R.style.OriGramSplashVintageBg24,
            R.style.OriGramSplashVintageBg25,
            R.style.OriGramSplashVintageBg26,
            R.style.OriGramSplashVintageBg27,
            R.style.OriGramSplashVintageBg28
        },
        {R.style.OriGramSplashTelegramDefault,
            R.style.OriGramSplashTelegramDefaultBg0,
            R.style.OriGramSplashTelegramDefaultBg1,
            R.style.OriGramSplashTelegramDefaultBg2,
            R.style.OriGramSplashTelegramDefaultBg3,
            R.style.OriGramSplashTelegramDefaultBg4,
            R.style.OriGramSplashTelegramDefaultBg5,
            R.style.OriGramSplashTelegramDefaultBg6,
            R.style.OriGramSplashTelegramDefaultBg7,
            R.style.OriGramSplashTelegramDefaultBg8,
            R.style.OriGramSplashTelegramDefaultBg9,
            R.style.OriGramSplashTelegramDefaultBg10,
            R.style.OriGramSplashTelegramDefaultBg11,
            R.style.OriGramSplashTelegramDefaultBg12,
            R.style.OriGramSplashTelegramDefaultBg13,
            R.style.OriGramSplashTelegramDefaultBg14,
            R.style.OriGramSplashTelegramDefaultBg15,
            R.style.OriGramSplashTelegramDefaultBg16,
            R.style.OriGramSplashTelegramDefaultBg17,
            R.style.OriGramSplashTelegramDefaultBg18,
            R.style.OriGramSplashTelegramDefaultBg19,
            R.style.OriGramSplashTelegramDefaultBg20,
            R.style.OriGramSplashTelegramDefaultBg21,
            R.style.OriGramSplashTelegramDefaultBg22,
            R.style.OriGramSplashTelegramDefaultBg23,
            R.style.OriGramSplashTelegramDefaultBg24,
            R.style.OriGramSplashTelegramDefaultBg25,
            R.style.OriGramSplashTelegramDefaultBg26,
            R.style.OriGramSplashTelegramDefaultBg27,
            R.style.OriGramSplashTelegramDefaultBg28
        },
        {R.style.OriGramSplashTelegramAqua,
            R.style.OriGramSplashTelegramAquaBg0,
            R.style.OriGramSplashTelegramAquaBg1,
            R.style.OriGramSplashTelegramAquaBg2,
            R.style.OriGramSplashTelegramAquaBg3,
            R.style.OriGramSplashTelegramAquaBg4,
            R.style.OriGramSplashTelegramAquaBg5,
            R.style.OriGramSplashTelegramAquaBg6,
            R.style.OriGramSplashTelegramAquaBg7,
            R.style.OriGramSplashTelegramAquaBg8,
            R.style.OriGramSplashTelegramAquaBg9,
            R.style.OriGramSplashTelegramAquaBg10,
            R.style.OriGramSplashTelegramAquaBg11,
            R.style.OriGramSplashTelegramAquaBg12,
            R.style.OriGramSplashTelegramAquaBg13,
            R.style.OriGramSplashTelegramAquaBg14,
            R.style.OriGramSplashTelegramAquaBg15,
            R.style.OriGramSplashTelegramAquaBg16,
            R.style.OriGramSplashTelegramAquaBg17,
            R.style.OriGramSplashTelegramAquaBg18,
            R.style.OriGramSplashTelegramAquaBg19,
            R.style.OriGramSplashTelegramAquaBg20,
            R.style.OriGramSplashTelegramAquaBg21,
            R.style.OriGramSplashTelegramAquaBg22,
            R.style.OriGramSplashTelegramAquaBg23,
            R.style.OriGramSplashTelegramAquaBg24,
            R.style.OriGramSplashTelegramAquaBg25,
            R.style.OriGramSplashTelegramAquaBg26,
            R.style.OriGramSplashTelegramAquaBg27,
            R.style.OriGramSplashTelegramAquaBg28
        },
        {R.style.OriGramSplashTelegramPremium,
            R.style.OriGramSplashTelegramPremiumBg0,
            R.style.OriGramSplashTelegramPremiumBg1,
            R.style.OriGramSplashTelegramPremiumBg2,
            R.style.OriGramSplashTelegramPremiumBg3,
            R.style.OriGramSplashTelegramPremiumBg4,
            R.style.OriGramSplashTelegramPremiumBg5,
            R.style.OriGramSplashTelegramPremiumBg6,
            R.style.OriGramSplashTelegramPremiumBg7,
            R.style.OriGramSplashTelegramPremiumBg8,
            R.style.OriGramSplashTelegramPremiumBg9,
            R.style.OriGramSplashTelegramPremiumBg10,
            R.style.OriGramSplashTelegramPremiumBg11,
            R.style.OriGramSplashTelegramPremiumBg12,
            R.style.OriGramSplashTelegramPremiumBg13,
            R.style.OriGramSplashTelegramPremiumBg14,
            R.style.OriGramSplashTelegramPremiumBg15,
            R.style.OriGramSplashTelegramPremiumBg16,
            R.style.OriGramSplashTelegramPremiumBg17,
            R.style.OriGramSplashTelegramPremiumBg18,
            R.style.OriGramSplashTelegramPremiumBg19,
            R.style.OriGramSplashTelegramPremiumBg20,
            R.style.OriGramSplashTelegramPremiumBg21,
            R.style.OriGramSplashTelegramPremiumBg22,
            R.style.OriGramSplashTelegramPremiumBg23,
            R.style.OriGramSplashTelegramPremiumBg24,
            R.style.OriGramSplashTelegramPremiumBg25,
            R.style.OriGramSplashTelegramPremiumBg26,
            R.style.OriGramSplashTelegramPremiumBg27,
            R.style.OriGramSplashTelegramPremiumBg28
        },
        {R.style.OriGramSplashTelegramTurbo,
            R.style.OriGramSplashTelegramTurboBg0,
            R.style.OriGramSplashTelegramTurboBg1,
            R.style.OriGramSplashTelegramTurboBg2,
            R.style.OriGramSplashTelegramTurboBg3,
            R.style.OriGramSplashTelegramTurboBg4,
            R.style.OriGramSplashTelegramTurboBg5,
            R.style.OriGramSplashTelegramTurboBg6,
            R.style.OriGramSplashTelegramTurboBg7,
            R.style.OriGramSplashTelegramTurboBg8,
            R.style.OriGramSplashTelegramTurboBg9,
            R.style.OriGramSplashTelegramTurboBg10,
            R.style.OriGramSplashTelegramTurboBg11,
            R.style.OriGramSplashTelegramTurboBg12,
            R.style.OriGramSplashTelegramTurboBg13,
            R.style.OriGramSplashTelegramTurboBg14,
            R.style.OriGramSplashTelegramTurboBg15,
            R.style.OriGramSplashTelegramTurboBg16,
            R.style.OriGramSplashTelegramTurboBg17,
            R.style.OriGramSplashTelegramTurboBg18,
            R.style.OriGramSplashTelegramTurboBg19,
            R.style.OriGramSplashTelegramTurboBg20,
            R.style.OriGramSplashTelegramTurboBg21,
            R.style.OriGramSplashTelegramTurboBg22,
            R.style.OriGramSplashTelegramTurboBg23,
            R.style.OriGramSplashTelegramTurboBg24,
            R.style.OriGramSplashTelegramTurboBg25,
            R.style.OriGramSplashTelegramTurboBg26,
            R.style.OriGramSplashTelegramTurboBg27,
            R.style.OriGramSplashTelegramTurboBg28
        },
        {R.style.OriGramSplashTelegramNox,
            R.style.OriGramSplashTelegramNoxBg0,
            R.style.OriGramSplashTelegramNoxBg1,
            R.style.OriGramSplashTelegramNoxBg2,
            R.style.OriGramSplashTelegramNoxBg3,
            R.style.OriGramSplashTelegramNoxBg4,
            R.style.OriGramSplashTelegramNoxBg5,
            R.style.OriGramSplashTelegramNoxBg6,
            R.style.OriGramSplashTelegramNoxBg7,
            R.style.OriGramSplashTelegramNoxBg8,
            R.style.OriGramSplashTelegramNoxBg9,
            R.style.OriGramSplashTelegramNoxBg10,
            R.style.OriGramSplashTelegramNoxBg11,
            R.style.OriGramSplashTelegramNoxBg12,
            R.style.OriGramSplashTelegramNoxBg13,
            R.style.OriGramSplashTelegramNoxBg14,
            R.style.OriGramSplashTelegramNoxBg15,
            R.style.OriGramSplashTelegramNoxBg16,
            R.style.OriGramSplashTelegramNoxBg17,
            R.style.OriGramSplashTelegramNoxBg18,
            R.style.OriGramSplashTelegramNoxBg19,
            R.style.OriGramSplashTelegramNoxBg20,
            R.style.OriGramSplashTelegramNoxBg21,
            R.style.OriGramSplashTelegramNoxBg22,
            R.style.OriGramSplashTelegramNoxBg23,
            R.style.OriGramSplashTelegramNoxBg24,
            R.style.OriGramSplashTelegramNoxBg25,
            R.style.OriGramSplashTelegramNoxBg26,
            R.style.OriGramSplashTelegramNoxBg27,
            R.style.OriGramSplashTelegramNoxBg28
        }
    };
    private static int lastSplashTheme;

    private static int themedSplashStyle(int iconStyle, int color) {
        int paletteIndex = 0;
        int closest = Integer.MAX_VALUE;
        for (int i = 0; i < SPLASH_COLORS.length; i++) {
            int candidate = SPLASH_COLORS[i];
            int dr = android.graphics.Color.red(color) - android.graphics.Color.red(candidate);
            int dg = android.graphics.Color.green(color) - android.graphics.Color.green(candidate);
            int db = android.graphics.Color.blue(color) - android.graphics.Color.blue(candidate);
            int distance = dr * dr + dg * dg + db * db;
            if (distance < closest) {
                closest = distance;
                paletteIndex = i;
            }
        }
        // Keep the icon and its animation unchanged, only choose a background.
        for (int[] variants : SPLASH_STYLES) {
            if (variants[0] == iconStyle) return variants[paletteIndex + 1];
        }
        return iconStyle;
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
            int background = Theme.getColor(Theme.key_windowBackgroundWhite, null, true);
            int style = themedSplashStyle(selected.splashTheme, background);
            if (style != lastSplashTheme) {
                activity.getSplashScreen().setSplashScreenTheme(style);
                lastSplashTheme = style;
            }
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
