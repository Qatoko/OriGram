/*
 * This is the source code of Telegram for Android v. 5.x.x.
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 *
 * Copyright Nikolai Kudashov, 2013-2018.
 */

package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import android.Manifest;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Dialog;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Region;
import android.os.Looper;
import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.view.ViewTreeObserver;
import androidx.dynamicanimation.animation.FloatValueHolder;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;
import org.telegram.messenger.MessageObject;
import org.telegram.ui.Components.OriGramMessageSwipeIndicator;
import org.telegram.ui.Components.Reactions.ReactionsUtils;
import org.telegram.ui.Components.Reactions.ReactionsEffectOverlay;
import android.view.KeyEvent;
import android.view.ViewConfiguration;
import android.view.VelocityTracker;
import androidx.core.graphics.ColorUtils;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.Keep;
import androidx.annotation.NonNull;
import androidx.core.content.FileProvider;
import androidx.recyclerview.widget.DefaultItemAnimator;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.BuildVars;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MediaDataController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.SharedConfig.MessageOption;
import static org.telegram.messenger.OriGramSettingsStrings.ogText;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.time.SunDate;
import org.telegram.tlgen.*;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.ServiceFill;
import org.telegram.ui.Dictation.SpeechSettingsActivity;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.SimpleActionBarMenu;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.EmojiThemes;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.ActionBar.ThemeColors;
import org.telegram.ui.ActionBar.ThemeDescription;
import org.telegram.ui.Cells.AppIconsSelectorCell;
import org.telegram.ui.Cells.BrightnessControlCell;
import org.telegram.ui.Cells.ChatListCell;
import org.telegram.ui.Cells.ChatMessageCell;
import org.telegram.ui.Cells.HeaderCell;
import org.telegram.ui.Cells.NotificationsCheckCell;
import org.telegram.ui.Cells.RadioButtonCell;
import org.telegram.ui.Cells.RadioColorCell;
import org.telegram.ui.Cells.ShadowSectionCell;
import org.telegram.ui.Cells.TextCell;
import org.telegram.ui.Cells.TextCheckCell;
import org.telegram.ui.Cells.TextInfoPrivacyCell;
import org.telegram.ui.Cells.TextSettingsCell;
import org.telegram.ui.Cells.ThemePreviewMessagesCell;
import org.telegram.ui.Cells.ThemeTypeCell;
import org.telegram.ui.Cells.ThemesHorizontalListCell;
import org.telegram.ui.Components.AlertsCreator;
import org.telegram.ui.Components.ChatAttachAlert;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.OriGramSheetMotion;
import org.telegram.ui.Components.OriGramGestureFollow;
import org.telegram.ui.Components.OriGramMessageMenuEditor;
import org.telegram.ui.Components.Reactions.ReactionsLayoutInBubble;
import org.telegram.ui.Components.OriGramPreviewEditor;
import org.telegram.ui.Components.OriGramPreviewTransition;
import org.telegram.ui.Components.OriGramPreviewSampleSection;
import org.telegram.ui.Components.OriGramPreviewLayout;
import org.telegram.ui.Components.OriGramControlMorph;
import org.telegram.ui.Components.OriGramSliderStyle;
import org.telegram.ui.Components.OriGramSettingsCapsules;
import org.telegram.ui.Components.OriGramToggleButton;
import org.telegram.ui.Components.OriGramActionButton;
import org.telegram.ui.Components.OriGramDropdown;
import org.telegram.ui.Components.MessageStylePickerView;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.PermissionRequest;
import org.telegram.ui.Components.RLottieDrawable;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.ShareAlert;
import org.telegram.ui.Components.SimpleThemeDescription;
import org.telegram.ui.Components.SwipeGestureSettingsView;
import org.telegram.ui.Components.TextHelper;
import org.telegram.ui.Components.ThemeEditorView;
import org.telegram.ui.Components.blur3.BlurredBackgroundWithFadeDrawable;
import org.telegram.ui.Components.blur3.drawable.color.impl.BlurredBackgroundProviderImpl;
import org.telegram.ui.Stories.recorder.ButtonWithCounterView;
import org.telegram.ui.bots.BotWebViewAttachedSheet;
import org.telegram.ui.bots.BotWebViewSheet;
import org.telegram.ui.bots.WebViewRequestProps;
import org.telegram.ui.web.SearchEngine;
import org.telegram.ui.web.WebBrowserSettings;
import org.telegram.utils.glass.BaseFragmentSimpleGlass;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashSet;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicReference;

public class ThemeActivity extends BaseFragment implements NotificationCenter.NotificationCenterDelegate {

    private static final int REQUEST_CUSTOM_APP_ICON = 28731;

    public void chooseCustomAppIcon() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        try {
            startActivityForResult(intent, REQUEST_CUSTOM_APP_ICON);
        } catch (Exception e) {
            FileLog.e(e);
            try {
                intent.setAction(Intent.ACTION_GET_CONTENT);
                startActivityForResult(intent, REQUEST_CUSTOM_APP_ICON);
            } catch (Exception fallback) {
                FileLog.e(fallback);
                showCustomIconMessage(R.string.OriGramCustomIconPickerFailed);
            }
        }
    }

    @Override
    public void onActivityResultFragment(int requestCode, int resultCode, Intent data) {
        super.onActivityResultFragment(requestCode, resultCode, data);
        if (requestCode == REQUEST_EXPORT_LOCAL_FONT) {
            String id = pendingLocalFontExport;
            boolean emoji = pendingLocalFontEmoji;
            pendingLocalFontExport = null;
            if (id != null && resultCode == Activity.RESULT_OK && data != null && data.getData() != null) {
                exportLocalFont(id, emoji, data.getData());
            }
            return;
        }
        if (requestCode == REQUEST_LOCAL_TEXT_FONT) {
            if (resultCode == Activity.RESULT_OK && data != null && data.getData() != null) importTextFont(data.getData());
            return;
        }
        if (requestCode == REQUEST_LOCAL_EMOJI_FONT) {
            if (resultCode == Activity.RESULT_OK && data != null && data.getData() != null) changeLocalEmoji(data.getData());
            return;
        }
        if (chatAppearanceEditor != null && chatAppearanceEditor.wallpaperBrowser != null && (requestCode == 10 || requestCode == 11)) {
            chatAppearanceEditor.wallpaperBrowser.onActivityResultFragment(requestCode, resultCode, data);
        }
        if (requestCode == REQUEST_EDIT_UI_ICON) {
            String generation = pendingIconEditGeneration, name = pendingIconEditName;
            pendingIconEditGeneration = pendingIconEditName = null;
            if (generation != null && name != null && resultCode == Activity.RESULT_OK && data != null && data.getData() != null)
                runCustomIconEditorChange(generation, name, data.getData());
            return;
        }
        if (requestCode == REQUEST_EXPORT_UI_ICON_PACK) {
            String generation = pendingIconExport;
            pendingIconExport = null;
            if (generation != null && resultCode == Activity.RESULT_OK && data != null && data.getData() != null) {
                exportCustomUiIconPack(generation, data.getData());
            }
            return;
        }
        if (requestCode == REQUEST_CUSTOM_UI_ICON_PACK) {
            if (resultCode == Activity.RESULT_OK && data != null && data.getData() != null) {
                importCustomUiIconPack(data.getData());
            }
            return;
        }
        if (requestCode == REQUEST_CUSTOM_APP_ICON && resultCode == Activity.RESULT_OK
                && data != null && data.getData() != null) {
            showCustomIconMessage(R.string.OriGramCustomIconNotImplemented);
        }
    }

    private static final int REQUEST_LOCAL_EMOJI_FONT = 28760;
    private static final int REQUEST_LOCAL_TEXT_FONT = 28761;
    private static final int REQUEST_EXPORT_LOCAL_FONT = 28762;
    private String pendingLocalFontExport;
    private boolean pendingLocalFontEmoji;
    private boolean localTextFontBusy;
    private boolean applyingLocalFont;
    private int localEmojiRow = -1;
    private int systemFontRow = -1;
    private AppearanceAssetsEditor appearanceAssetsEditor;
    private OriGramPreviewLayout.SinglePage simplePreviewEditor;
    private int simplePreviewSourceRow = -1;
    private boolean appearanceApplyAfterExit;
    private boolean localEmojiBusy;

    private String fontText(String ru, String en) {
        return "ru".equals(org.telegram.messenger.OriGramSettingsStrings.language()) ? ru : en;
    }

    private void applyAppearanceAssetsOnExit() {
        Activity activity = getParentActivity();
        if (!appearanceApplyAfterExit || appearanceAssetsEditor != null || !(activity instanceof LaunchActivity)
                || activity.isFinishing() || localTextFontBusy || customUiIconPackBusy || applyingLocalFont || applyingIconPack) return;
        Context app = activity.getApplicationContext();
        boolean fonts = org.telegram.messenger.OriGramSystemFonts.pending(app);
        boolean icons = org.telegram.messenger.OriGramIconPacks.pending();
        appearanceApplyAfterExit = false;
        if (!fonts && !icons) return;
        applyingLocalFont = localTextFontBusy = fonts;
        applyingIconPack = customUiIconPackBusy = icons;
        new Thread(() -> {
            org.telegram.messenger.OriGramSystemFonts.Selection font = null;
            org.telegram.messenger.OriGramIconPacks.Selection icon = null;
            try { if (fonts) font = org.telegram.messenger.OriGramSystemFonts.prepare(app); }
            catch (RuntimeException e) { FileLog.e(e); }
            try { if (icons) icon = org.telegram.messenger.OriGramIconPacks.prepare(app); }
            catch (RuntimeException e) { FileLog.e(e); }
            final org.telegram.messenger.OriGramSystemFonts.Selection nextFont = font;
            final org.telegram.messenger.OriGramIconPacks.Selection nextIcon = icon;
            AndroidUtilities.runOnUIThread(() -> {
                applyingLocalFont = localTextFontBusy = false;
                applyingIconPack = customUiIconPackBusy = false;
                if (activity.isFinishing()) return;
                boolean fontReady = fonts && org.telegram.messenger.OriGramSystemFonts.matches(app, nextFont);
                boolean iconReady = icons && org.telegram.messenger.OriGramIconPacks.matches(nextIcon);
                boolean failed = fonts && !fontReady || icons && !iconReady;
                org.telegram.messenger.OriGramIconPacks.Selection previous = null;
                try {
                    if (fontReady) {
                        AndroidUtilities.applyOriGramFonts(nextFont);
                        ((LaunchActivity) activity).applyOriGramTextTheme();
                        Theme.applyOriGramFontPaints();
                    }
                    if (iconReady) {
                        previous = org.telegram.messenger.OriGramIconPacks.publish(nextIcon);
                        Theme.reloadOriGramIcons(activity);
                    }
                    if (fontReady || iconReady) ((LaunchActivity) activity).rebuildAllFragments(true);
                } catch (RuntimeException e) {
                    FileLog.e(e);
                    failed = true;
                    if (previous != null) {
                        org.telegram.messenger.OriGramIconPacks.publish(previous);
                        try { Theme.reloadOriGramIcons(activity); ((LaunchActivity) activity).rebuildAllFragments(true); }
                        catch (RuntimeException restoreError) { FileLog.e(restoreError); }
                    }
                }
                if (failed && getParentActivity() == activity) showCustomUiIconPackResult(fontText(
                        "Не удалось обновить внешний вид. Выбор сохранён.",
                        "Could not update appearance. Your choice is saved."));
                if (iconReady && !failed) new Thread(() -> org.telegram.messenger.OriGramCustomIconPack.pruneInactive(app),
                        "OriGramIconCleanup").start();
            });
        }, "OriGramAppearanceApply").start();
    }

    private void importTextFont(android.net.Uri uri) {
        Activity activity = getParentActivity();
        if (activity == null || localTextFontBusy) return;
        Context app = activity.getApplicationContext();
        localTextFontBusy = true;
        if (appearanceAssetsEditor != null) appearanceAssetsEditor.refreshControls();
        new Thread(() -> {
            boolean success = false;
            try {
                org.telegram.messenger.OriGramSystemFonts.install(app, uri);
                success = true;
            } catch (Exception e) { FileLog.e(e); }
            final boolean ok = success;
            AndroidUtilities.runOnUIThread(() -> {
                localTextFontBusy = false;
                if (getParentActivity() != activity || activity.isFinishing()) return;
                refreshAppearanceAssets();
                if (!ok) showDialog(new AlertDialog.Builder(activity)
                        .setTitle(ogText("system_font_title"))
                        .setMessage(fontText("Не удалось импортировать шрифт. Выберите корректный файл TTF или OTF.",
                                "Could not import the font. Choose a valid TTF or OTF file."))
                        .setPositiveButton(getString(R.string.OK), null).create());
            });
        }, "OriGramTextFontImport").start();
    }

    private void showLocalFontActions(String id, String label, boolean emoji, Runnable remove) {
        Activity activity = getParentActivity();
        if (activity == null || (emoji ? localEmojiBusy : localTextFontBusy)) return;
        showDialog(new AlertDialog.Builder(activity).setTitle(label)
                .setItems(new CharSequence[]{fontText("Экспортировать", "Export"), getString(R.string.Delete)}, (dialog, which) -> {
                    if (which == 0) {
                        AndroidUtilities.runOnUIThread(() -> beginLocalFontExport(id, label, emoji));
                    } else if (which == 1) {
                        AndroidUtilities.runOnUIThread(remove);
                    }
                }).create());
    }

    private void beginLocalFontExport(String id, String label, boolean emoji) {
        Activity activity = getParentActivity();
        if (activity == null || (emoji ? localEmojiBusy : localTextFontBusy)) return;
        Context app = activity.getApplicationContext();
        String name = emoji ? org.telegram.messenger.OriGramLocalEmoji.exportName(app, id, label)
                : org.telegram.messenger.OriGramSystemFonts.exportName(app, id, label);
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/octet-stream");
        intent.putExtra(Intent.EXTRA_TITLE, name);
        pendingLocalFontExport = id;
        pendingLocalFontEmoji = emoji;
        try { startActivityForResult(intent, REQUEST_EXPORT_LOCAL_FONT); }
        catch (Exception e) {
            pendingLocalFontExport = null;
            FileLog.e(e);
            showLocalFontExportResult(false, emoji);
        }
    }

    private void exportLocalFont(String id, boolean emoji, android.net.Uri uri) {
        Activity activity = getParentActivity();
        if (activity == null) return;
        Context app = activity.getApplicationContext();
        new Thread(() -> {
            boolean success = false;
            try (java.io.OutputStream out = app.getContentResolver().openOutputStream(uri, "w")) {
                if (out == null) throw new java.io.IOException("No destination");
                if (emoji) org.telegram.messenger.OriGramLocalEmoji.export(app, id, out);
                else org.telegram.messenger.OriGramSystemFonts.export(app, id, out);
                success = true;
            } catch (Exception e) { FileLog.e(e); }
            final boolean ok = success;
            AndroidUtilities.runOnUIThread(() -> {
                if (getParentActivity() == activity && !activity.isFinishing()) showLocalFontExportResult(ok, emoji);
            });
        }, "OriGramFontExport").start();
    }

    private void showLocalFontExportResult(boolean success, boolean emoji) {
        Activity activity = getParentActivity();
        if (activity == null || activity.isFinishing()) return;
        showDialog(new AlertDialog.Builder(activity)
                .setTitle(ogText(emoji ? "local_emoji_title" : "system_font_title"))
                .setMessage(success ? fontText("Файл сохранён.", "File saved.")
                        : fontText("Не удалось сохранить файл.", "Could not save the file."))
                .setPositiveButton(getString(R.string.OK), null).create());
    }

    private void removeTextFont(org.telegram.messenger.OriGramSystemFonts.Entry entry) {
        Activity activity = getParentActivity();
        if (activity == null || localTextFontBusy) return;
        showDialog(new AlertDialog.Builder(activity).setTitle(entry.name)
                .setMessage(fontText("Удалить этот шрифт?", "Remove this font?"))
                .setNegativeButton(getString(R.string.Cancel), null)
                .setPositiveButton(getString(R.string.OK), (dialog, which) -> {
                    if (org.telegram.messenger.OriGramSystemFonts.remove(activity.getApplicationContext(), entry.id)) {
                        refreshAppearanceAssets();
                    }
                }).create());
    }

    private void removeLocalEmoji(org.telegram.messenger.OriGramLocalEmoji.Entry entry) {
        Activity activity = getParentActivity();
        if (activity == null || localEmojiBusy) return;
        showDialog(new AlertDialog.Builder(activity).setTitle(entry.name)
                .setMessage(fontText("Удалить этот набор эмодзи?", "Remove this emoji set?"))
                .setNegativeButton(getString(R.string.Cancel), null)
                .setPositiveButton(getString(R.string.OK), (dialog, which) -> {
                    runLocalEmojiChange(app -> org.telegram.messenger.OriGramLocalEmoji.remove(app, entry.id));
                }).create());
    }

    private void refreshLocalEmojiRow() {
        refreshAppearanceAssets();
    }

    private void showSystemFontChoices() {
        Activity activity = getParentActivity();
        if (activity == null || activity.isFinishing()) return;
        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(12), dp(12), dp(12), dp(8));
        TextView title = new TextView(activity);
        title.setText(ogText("system_font_title"));
        title.setTextSize(17); title.setTypeface(AndroidUtilities.bold()); title.setGravity(Gravity.CENTER);
        ThemeBind.textColor(title, Theme.key_dialogTextBlack, getResourceProvider());
        content.addView(title, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 8));
        TextView subtitle = new TextView(activity);
        subtitle.setText(ogText("system_font_info")); subtitle.setTextSize(13); subtitle.setGravity(Gravity.CENTER);
        ThemeBind.textColor(subtitle, Theme.key_dialogTextGray2, getResourceProvider());
        content.addView(subtitle, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 12));
        androidx.core.widget.NestedScrollView scroll = new androidx.core.widget.NestedScrollView(activity);
        scroll.setVerticalScrollBarEnabled(false); scroll.setNestedScrollingEnabled(false);
        scroll.addView(content, new FrameLayout.LayoutParams(-1, -2));
        BottomSheet sheet = new BottomSheet.Builder(activity, false, getResourceProvider()).setCustomView(scroll).create();
        sheet.setOriGramDragHandle(true); sheet.setOriGramModalHostRequested(true);
        sheet.setApplyBottomPadding(false); sheet.setOriGramNavigationScroll(scroll);
        boolean requested = org.telegram.messenger.OriGramSystemFonts.requested(activity);
        for (boolean system : new boolean[] {false, true}) {
            addLocalEmojiButton(activity, content, (requested == system ? "✓  " : "")
                    + ogText(system ? "system_font_android" : "system_font_telegram"), () -> {
                org.telegram.messenger.OriGramSystemFonts.request(activity, system);
                if (listAdapter != null && systemFontRow >= 0) listAdapter.notifyItemChanged(systemFontRow);
                sheet.dismiss();
            });
        }
        showDialog(sheet);
    }

    private void showLocalEmojiChoices() {
        Activity activity = getParentActivity();
        if (activity == null || activity.isFinishing() || localEmojiBusy) return;
        if (!org.telegram.messenger.OriGramLocalEmoji.supported()) {
            showLocalEmojiMessage(ogText("local_emoji_unsupported"));
            return;
        }
        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(12), dp(12), dp(12), dp(8));
        TextView title = new TextView(activity);
        title.setText(ogText("local_emoji_title"));
        title.setTextSize(17); title.setTypeface(AndroidUtilities.bold()); title.setGravity(Gravity.CENTER);
        ThemeBind.textColor(title, Theme.key_dialogTextBlack, getResourceProvider());
        content.addView(title, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 8));
        TextView subtitle = new TextView(activity);
        subtitle.setText(ogText("local_emoji_info")); subtitle.setTextSize(13); subtitle.setGravity(Gravity.CENTER);
        ThemeBind.textColor(subtitle, Theme.key_dialogTextGray2, getResourceProvider());
        content.addView(subtitle, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 12));
        androidx.core.widget.NestedScrollView scroll = new androidx.core.widget.NestedScrollView(activity);
        scroll.setVerticalScrollBarEnabled(false); scroll.setNestedScrollingEnabled(false);
        scroll.addView(content, new FrameLayout.LayoutParams(-1, -2));
        BottomSheet sheet = new BottomSheet.Builder(activity, false, getResourceProvider()).setCustomView(scroll).create();
        sheet.setOriGramDragHandle(true); sheet.setOriGramModalHostRequested(true);
        sheet.setApplyBottomPadding(false); sheet.setOriGramNavigationScroll(scroll);
        addLocalEmojiButton(activity, content, ogText("local_emoji_import"), () -> {
            sheet.dismiss();
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE); intent.setType("*/*");
            try { startActivityForResult(intent, REQUEST_LOCAL_EMOJI_FONT); }
            catch (Exception e) { FileLog.e(e); showLocalEmojiMessage(ogText("local_emoji_failed")); }
        });
        if (!org.telegram.messenger.OriGramLocalEmoji.requestedName(activity).isEmpty()) {
            addLocalEmojiButton(activity, content, ogText("local_emoji_reset"), () -> {
                sheet.dismiss(); changeLocalEmoji(null);
            });
        }
        showDialog(sheet);
    }

    private void addLocalEmojiButton(Activity activity, LinearLayout content, String label, Runnable action) {
        TextView button = new org.telegram.ui.Components.OriGramPressMotion.Text(activity);
        button.setText(label); button.setTextSize(15); button.setTypeface(AndroidUtilities.bold());
        button.setGravity(Gravity.CENTER); button.setMinimumHeight(dp(48)); button.setPadding(dp(8),dp(8),dp(8),dp(8));
        ThemeBind.textColor(button, Theme.key_dialogTextBlack, getResourceProvider());
        int normal = getThemedColor(Theme.key_windowBackgroundWhite);
        if (normal == getThemedColor(Theme.key_dialogBackground)) normal = getThemedColor(Theme.key_windowBackgroundGray);
        button.setBackground(Theme.createSimpleSelectorRoundRectDrawable(dp(16), normal,
                getThemedColor(Theme.key_listSelector), 0xff000000));
        content.addView(button, LayoutHelper.createLinear(-1,-2,0,0,0,6));
        button.setOnClickListener(v -> action.run());
    }

    private interface LocalEmojiChange {
        boolean run(Context app) throws Exception;
    }

    private void changeLocalEmoji(android.net.Uri uri) {
        runLocalEmojiChange(app -> {
            if (uri == null) return org.telegram.messenger.OriGramLocalEmoji.reset(app);
            org.telegram.messenger.OriGramLocalEmoji.install(app, uri);
            return true;
        });
    }

    private void selectLocalEmoji(String id) {
        runLocalEmojiChange(app -> org.telegram.messenger.OriGramLocalEmoji.select(app, id));
    }

    private void runLocalEmojiChange(LocalEmojiChange change) {
        Activity activity = getParentActivity();
        if (activity == null || activity.isFinishing() || localEmojiBusy) return;
        Context app = activity.getApplicationContext();
        localEmojiBusy = true;
        if (appearanceAssetsEditor != null) appearanceAssetsEditor.refreshControls();
        new Thread(() -> {
            boolean success = false;
            try { success = change.run(app); }
            catch (Exception e) { FileLog.e(e); }
            final boolean saved = success;
            AndroidUtilities.runOnUIThread(() -> {
                if (saved) {
                    org.telegram.messenger.OriGramLocalEmoji.applyRequested(app, ok -> {
                        localEmojiBusy = false;
                        if (getParentActivity() != activity || activity.isFinishing()) return;
                        refreshLocalEmojiRow();
                        if (!ok) showLocalEmojiMessage(fontText(
                                "Не удалось применить набор сразу. Попробуйте перезапустить приложение.",
                                "Could not apply the set immediately. Try restarting the app."));
                    });
                } else {
                    localEmojiBusy = false;
                    if (getParentActivity() != activity || activity.isFinishing()) return;
                    refreshLocalEmojiRow();
                    showLocalEmojiMessage(ogText("local_emoji_failed"));
                }
            });
        }, "OriGramEmojiFont").start();
    }

    private void showLocalEmojiMessage(String message) {
        Activity activity = getParentActivity();
        if (activity == null || activity.isFinishing()) return;
        showDialog(new AlertDialog.Builder(activity).setTitle(ogText("local_emoji_title")).setMessage(message)
                .setPositiveButton(getString(R.string.OK), null).create());
    }

    private void showCustomIconMessage(int res) {
        Activity activity = getParentActivity();
        if (activity == null || activity.isFinishing()) return;
        showDialog(new AlertDialog.Builder(activity)
                .setTitle(OriGramSystemIconInstaller.text(R.string.OriGramCustomIcon))
                .setMessage(OriGramSystemIconInstaller.text(res))
                .setPositiveButton(getString(R.string.OK), null).create());
    }

    public final static int THEME_TYPE_BASIC = 0;
    public final static int THEME_TYPE_NIGHT = 1;
    public final static int THEME_TYPE_OTHER = 2;
    public final static int THEME_TYPE_THEMES_BROWSER = 3;
    public final static int THEME_TYPE_LOGIC = 4;
    public final static int THEME_TYPE_UTILITIES = 5;

    private ListAdapter listAdapter;
    private RecyclerListView listView;
    @SuppressWarnings("FieldCanBeLocal")
    private LinearLayoutManager layoutManager;
    private ThemesHorizontalListCell themesHorizontalListCell;

    private ArrayList<Theme.ThemeInfo> darkThemes = new ArrayList<>();
    private ArrayList<Theme.ThemeInfo> defaultThemes = new ArrayList<>();
    private int currentType;
    private String settingsTitleOverride;

    private Theme.ThemeInfo sharingTheme;
    private Theme.ThemeAccent sharingAccent;
    private AlertDialog sharingProgressDialog;
    private ActionBarMenuItem menuItem;
    private ActionBarMenuItem chatWallpaperSearch;

    boolean hasThemeAccents;

    @Keep
    private int backgroundRow;
    private int textSizeHeaderRow;
    @Keep
    private int textSizeRow;
    private int chatAppearancePreviewRow;
    private int chatHeaderPreviewRow, chatHeaderPreviewGap, composerPreviewRow, composerPreviewGap;
    private int messageMenuEditorRow;
    private int messageMenuInfoRow;
    private int iconPackRow;
    private int showSecondsRow;
    private ChatAppearanceEditor chatAppearanceEditor;
    private org.telegram.ui.Components.OriGramChatListEditor chatListEditor;
    private boolean chatListEditorClosing;
    private org.telegram.ui.Components.OriGramMessageMenuEditor messageMenuEditor;
    private boolean messageMenuEditorClosing;
    // Session only: survive fragment recreation, never persist across process restarts.
    private static final android.util.SparseIntArray messageMenuPreviewSections = new android.util.SparseIntArray();

    private int getMessageMenuPreviewSection() {
        return messageMenuPreviewSections.get(currentAccount, 0);
    }

    private void setMessageMenuPreviewSection(int section) {
        messageMenuPreviewSections.put(currentAccount, section);
    }
    private PreviewSettingsBackground previewSettingsBackground;
    private int settingsRow;
    private int directShareRow;
    @Keep
    private int raiseToSpeakRow;
    @Keep
    private int raiseToListenRow;
    private int nextMediaTapRow, videoSeekIntervalRow;
    private final android.util.SparseArray<MessageOption> messageOptions = new android.util.SparseArray<>();
    private int textToolsHeaderRow, textToolsSectionRow;
    private int predictiveBackStyleRow = -1, glassModeRow = -1;
    private int hidingHeaderRow, hidingSectionRow;

    private int displayHeaderRow, displaySectionRow, pollsHeaderRow, pollsSectionRow;
    private int messagesHeaderRow, messagesSectionRow, commentAfterForwardRow;
    private int sendByEnterRow;
    private int saveToGalleryOption1Row;
    private int saveToGalleryOption2Row;
    private int saveToGallerySectionRow;
    private int distanceRow;
    private int searchEngineRow;
    private int bluetoothScoRow;
    private int enableAnimationsRow;
    private int settings2Row;
    @Keep
    private int changeUserColor;

    private int contactsReimportRow;
    private int contactsSortRow;

    @Keep
    private int nightThemeRow;
    @Keep
    private int browserRow;
    private int nightDisabledRow;
    private int nightScheduledRow;
    private int nightAutomaticRow;
    private int nightSystemDefaultRow;
    private int nightTypeInfoRow;
    private int scheduleHeaderRow;
    private int scheduleLocationRow;
    private int scheduleUpdateLocationRow;
    private int scheduleLocationInfoRow;
    private int scheduleFromRow;
    private int scheduleToRow;
    private int scheduleFromToInfoRow;
    private int automaticHeaderRow;
    private int automaticBrightnessRow;
    private int automaticBrightnessInfoRow;
    private int preferedHeaderRow;
    private int newThemeInfoRow;
    private int themeHeaderRow;
    private int bubbleRadiusHeaderRow;
    @Keep
    private int bubbleRadiusRow;
    private int bubbleRadiusInfoRow;
    private int chatListHeaderRow;
    private int chatListRow;
    private int chatListInfoRow;
    private int themeListRow;
    private int themeListRow2;
    private int themeAccentListRow;
    private int themeInfoRow;
    @Keep
    private int pauseOnRecordRow;
    @Keep
    private int pauseOnMediaRow;

    private int swipeGestureHeaderRow;
    private int swipeGestureRow;
    private int swipeGestureInfoRow;

    private int selectThemeHeaderRow;
    private int themePreviewRow;
    private int editThemeRow;
    @Keep
    private int createNewThemeRow;
    private int lastShadowRow;
    @Keep
    private int stickersRow;
    private int speechRow;
    private int stickersInfoRow;
    private int stickersSectionRow, mediaSoundSectionRow, otherSectionRow;
    private int mediaSoundHeaderRow, otherHeaderRow;
    private int cameraEditorRow, drawerEditorRow, mainTabsEditorRow, chatListHeaderEditorRow;
    private int headerOverviewGap, tabsOverviewGap, drawerOverviewGap, cameraOverviewGap;
    private int mediaPickerEditorRow, mediaPickerOverviewGap;
    private int selectionEditorRow, selectionOverviewGap;
    @Keep
    private int liteModeRow;
    private int liteModeInfoRow;

    private int appIconHeaderRow;
    @Keep
    private int appIconSelectorRow;
    private int appIconShadowRow;
    private int appIconSystemRow;


    private int rowCount;

    private boolean updatingLocation;

    private int previousUpdatedType;
    private boolean previousByLocation;

    private boolean updateRecordViaSco;
    private boolean updateDistance;
    private boolean updateSearchEngine;

    private GpsLocationListener gpsLocationListener = new GpsLocationListener();
    private GpsLocationListener networkLocationListener = new GpsLocationListener();

    private final static int create_theme = 1;
    private final static int share_theme = 2;
    private final static int edit_theme = 3;
    private final static int reset_settings = 4;
    private final static int day_night_switch = 5;

    private RLottieDrawable sunDrawable;

    public PrivacySettingsActivity highlightSensitiveRow() {
        return new PrivacySettingsActivity().highlightSensitiveRow();
    }

    private class GpsLocationListener implements LocationListener {

        @Override
        public void onLocationChanged(Location location) {
            if (location == null) {
                return;
            }
            stopLocationUpdate();
            if (autoThemePanel != null && autoThemePanel.awaitingLocationFix) {
                autoThemePanel.acceptAutomaticLocation(location);
            } else {
                updateSunTime(location, false);
            }
        }

        @Override
        public void onStatusChanged(String provider, int status, Bundle extras) {

        }

        @Override
        public void onProviderEnabled(String provider) {

        }

        @Override
        public void onProviderDisabled(String provider) {

        }
    }

    public interface SizeChooseViewDelegate {
        void onSizeChanged();
    }

    /** A filled, step-based OriGram capsule, matching the recent sessions control. */
    private class AppearanceSlider extends LinearLayout implements Theme.Colorable {
        private final int min, max;
        private final boolean font, brightness;
        private final org.telegram.ui.Components.OriGramCapsuleSlider slider;
        private boolean shouldRefreshAmbient() {
            return brightness && isAttachedToWindow() && isShown()
                    && getWindowVisibility() == View.VISIBLE;
        }

        private final Runnable ambientRefresh = new Runnable() {
            @Override public void run() {
                if (!shouldRefreshAmbient()) return;
                reload();
                postDelayed(this, 500);
            }
        };

        private void updateAmbientRefresh() {
            if (ambientRefresh == null) return;
            removeCallbacks(ambientRefresh);
            if (shouldRefreshAmbient()) post(ambientRefresh);
        }

        AppearanceSlider(Context context, boolean font) {
            this(context, font, false);
        }

        AppearanceSlider(Context context, boolean font, boolean brightness) {
            super(context);
            this.font = font;
            this.brightness = brightness;
            min = font ? 12 : 0;
            max = brightness ? 100 : font ? 30 : 32;
            String title = getString(brightness ? R.string.OriGramAutoThemeBrightnessThreshold : font ? R.string.TextSizeHeader : R.string.BubbleRadius);
            setOrientation(VERTICAL);
            slider = new org.telegram.ui.Components.OriGramCapsuleSlider(context, getResourceProvider(), title,
                    this::formatValue, this::change, true, true);
            slider.setLabelIcon(brightness ? R.drawable.msg_brightness_high : font ? R.drawable.origram_control_text : R.drawable.origram_control_roundness);
            addView(slider, new LinearLayout.LayoutParams(-1, -2));
            reload();
        }

        private CharSequence formatValue(int value) {
            if (!brightness) return Integer.toString(value);
            int ambient = Theme.getAutoThemeAmbientPercent();
            return value + "% · " + getString(R.string.OriGramAutoThemeAmbientNow) + ": " + (ambient < 0 ? "—" : ambient + "%");
        }

        boolean isDragging() { return slider.isDragging(); }

        int current() {
            return Math.max(min, Math.min(max, brightness ? Math.round(Theme.autoNightBrighnessThreshold * 100f) : font ? SharedConfig.fontSize : SharedConfig.bubbleRadius));
        }

        void change(int requested) {
            int value = Math.max(min, Math.min(max, requested));
            if (value != current()) {
                if (brightness) {
                    Theme.autoNightBrighnessThreshold = value / 100f;
                    Theme.checkAutoNightThemeConditions(true);
                } else if (font) setFontSize(value);
                else setBubbleRadius(value, false);
            }
            reload();
        }

        void reload() {
            if (slider == null) return;
            slider.setState(min, max, current());
            if (brightness) {
                int ambient = Theme.getAutoThemeAmbientPercent();
                slider.setMarker(ambient < 0 ? -1f : ambient / 100f);
            }
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            updateAmbientRefresh();
        }

        @Override protected void onVisibilityChanged(View changedView, int visibility) {
            super.onVisibilityChanged(changedView, visibility);
            updateAmbientRefresh();
        }

        @Override protected void onWindowVisibilityChanged(int visibility) {
            super.onWindowVisibilityChanged(visibility);
            updateAmbientRefresh();
        }

        @Override protected void onDetachedFromWindow() {
            removeCallbacks(ambientRefresh);
            super.onDetachedFromWindow();
        }

        @Override public void updateColors() { if (slider != null) slider.updateColors(); }
        @Override public void addColorKeys(HashSet<Integer> colors) { if (slider != null) slider.addColorKeys(colors); }
    }

    private class TextSizeCell extends LinearLayout implements Theme.Colorable {
        private final AppearanceSlider control;
        private final OriGramToggleButton compactModeCell;

        TextSizeCell(Context context) {
            super(context);
            setOrientation(VERTICAL);
            control = new AppearanceSlider(context, true);
            addView(control, LayoutHelper.createLinear(-1, -2));
            if (SharedConfig.isOriGramDeveloperMode()) {
                compactModeCell = new OriGramToggleButton(context, getResourceProvider(), getString(R.string.CompactMode));
                compactModeCell.setLabelIcon(R.drawable.msg_message);
                compactModeCell.setChecked(SharedConfig.compactMode);
                compactModeCell.setOnClickListener(v -> {
                    int[] location = new int[2];
                    v.getLocationInWindow(location);
                    onMessageStyleSelected(SharedConfig.compactMode ? SharedConfig.MESSAGE_STYLE_BUBBLES
                            : SharedConfig.MESSAGE_STYLE_PLAIN, location[0] + v.getWidth() / 2f);
                    compactModeCell.setChecked(SharedConfig.compactMode);
                });
                addView(compactModeCell, LayoutHelper.createLinear(-1, -2, 0, OriGramSettingsCapsules.ROW_SIDE_DP, 0, 0));
            } else {
                compactModeCell = null;
            }
        }

        void reload() {
            control.reload();
            if (compactModeCell != null) compactModeCell.setChecked(SharedConfig.compactMode);
        }

        @Override public void invalidate() {
            super.invalidate();
            if (control != null) control.reload();
        }

        @Override public void updateColors() {
            control.updateColors();
            if (compactModeCell != null) compactModeCell.updateColors();
        }
        @Override public void addColorKeys(HashSet<Integer> colors) {
            control.addColorKeys(colors);
            if (compactModeCell != null) compactModeCell.addColorKeys(colors);
        }
    }

    private class BubbleRadiusCell extends AppearanceSlider {
        BubbleRadiusCell(Context context) {
            super(context, false);
        }

        @Override public void invalidate() {
            super.invalidate();
            // The control's value is also refreshed explicitly on reset/bind.
        }
    }

    private static class ThemedBrightnessControlCell extends BrightnessControlCell implements Theme.Colorable {

        private int themedOuterColor;

        public ThemedBrightnessControlCell(Context context, int type) {
            super(context, type);
        }

        @Override
        public void updateColors() {
            try {
                if (seekBarView == null) {
                    return;
                }
                final int color = Theme.getColor(Theme.key_player_progress);
                if (color != themedOuterColor) {
                    themedOuterColor = color;
                    seekBarView.setOuterColor(color);
                    seekBarView.invalidate();
                }
            } catch (Exception e) {
                FileLog.e(e);
            }
        }

        @Override
        public void addColorKeys(HashSet<Integer> colors) {
            colors.add(Theme.key_player_progress);
        }
    }

    public ThemeActivity(int type) {
        super();
        currentType = type;
        updateRows(true);
    }

    public ThemeActivity withSettingsTitle(String title) {
        settingsTitleOverride = title;
        return this;
    }

    private void beginChatGeometryTransition(boolean font) {
        ChatAppearanceEditor editor = chatAppearanceEditor;
        if (editor == null || editor.closing || editor.standaloneChatUi || editor.bodyMorph != null) return;
        if (editor.selectedTab != 0 || editor.preview == null) return;
        ChatAppearancePreview visible = editor.preview;
        boolean dragging = font ? editor.fontSize.control.isDragging() : editor.bubbleRadius.isDragging();
        if (dragging) visible.finishGeometryTransition();
        else visible.beginGeometryTransition();
    }

    private void onMessageStyleSelected(int style, float originXInWindow) {
        final int old = SharedConfig.getMessageStyle();
        if (old == style) {
            return;
        }
        View preview = chatAppearanceEditor != null ? chatAppearanceEditor.preview :
                listView != null && chatAppearancePreviewRow >= 0
                        ? previewContent(listView.findViewHolderForAdapterPosition(chatAppearancePreviewRow)) : null;
        if (preview instanceof ChatAppearancePreview) {
            ((ChatAppearancePreview) preview).animateMessageStyle(originXInWindow);
        }
        SharedConfig.setMessageStyle(style);
        Theme.applyChatTheme(false, false);
        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.didSetNewWallpapper);
        refreshChatAppearancePreview();
    }

    private boolean setBubbleRadius(int size, boolean layout) {
        if (size != SharedConfig.bubbleRadius) {
            beginChatGeometryTransition(false);
            SharedConfig.bubbleRadius = size;
            SharedPreferences preferences = MessagesController.getGlobalMainSettings();
            SharedPreferences.Editor editor = preferences.edit();
            editor.putInt("bubbleRadius", SharedConfig.bubbleRadius);
            editor.apply();

            refreshChatAppearancePreview();

            RecyclerView.ViewHolder holder = bubbleRadiusRow < 0 ? null : listView.findViewHolderForAdapterPosition(bubbleRadiusRow);
            if (holder != null && holder.itemView instanceof BubbleRadiusCell) {
                BubbleRadiusCell cell = (BubbleRadiusCell) holder.itemView;
                cell.reload();
                if (layout) {
                    cell.requestLayout();
                } else {
                    cell.invalidate();
                }
            }

            updateMenuItem();
            return true;
        }
        return false;
    }

    private boolean setFontSize(int size) {
        if (size != SharedConfig.fontSize) {
            beginChatGeometryTransition(true);
            SharedConfig.fontSize = size;
            SharedConfig.fontSizeIsDefault = false;
            SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("mainconfig", Activity.MODE_PRIVATE);
            if (preferences == null) {
                return false;
            }
            SharedPreferences.Editor editor = preferences.edit();
            editor.putInt("fons_size", SharedConfig.fontSize);
            editor.apply();

            Theme.createCommonMessageResources();

            refreshChatAppearancePreview();
            RecyclerView.ViewHolder holder = textSizeRow < 0 ? null : listView.findViewHolderForAdapterPosition(textSizeRow);
            if (holder != null) {
                holder.itemView.invalidate();
            }
            updateMenuItem();
            return true;
        }
        return false;
    }

    private void refreshChatAppearancePreview() {
        refreshChatListPreview();
        if (chatAppearanceEditor != null) {
            refreshChatPreviewCell(chatAppearanceEditor.preview);
            chatAppearanceEditor.refreshMediaPreview();
            chatAppearanceEditor.refreshChatUiPreview();
            chatAppearanceEditor.refreshSharedAppearanceControls(false);
        }
        if (listView == null || chatAppearancePreviewRow < 0 || !listView.isAttachedToWindow()) {
            return;
        }
        RecyclerView.ViewHolder holder = listView.findViewHolderForAdapterPosition(chatAppearancePreviewRow);
        View preview = previewContent(holder);
        if (preview instanceof ThemePreviewMessagesCell) {
            refreshChatPreviewCell((ThemePreviewMessagesCell) preview);
        }
        for (int row : new int[]{chatHeaderPreviewRow, composerPreviewRow}) {
            if (row < 0) continue;
            View sample = previewContent(listView.findViewHolderForAdapterPosition(row));
            if (sample instanceof ChatUiOverviewSample) ((ChatUiOverviewSample) sample).refresh();
        }
    }

    private void refreshChatPreviewCell(ThemePreviewMessagesCell preview) {
        if (preview instanceof ChatAppearancePreview) {
            ((ChatAppearancePreview) preview).refreshAppearance();
        }
    }

    /** Shared transition for native message samples inside the appearance editor. */
    private class AnimatedAppearancePreview extends ThemePreviewMessagesCell {
        AnimatedAppearancePreview(Context context, int type, Theme.ResourcesProvider provider, boolean appearance) {
            super(context, ThemeActivity.this.parentLayout, type, 0, provider, appearance);
        }

        private Bitmap geometryFrame;
        private final Rect geometryFrameBounds = new Rect();
        private final Paint geometryFramePaint = new Paint(Paint.FILTER_BITMAP_FLAG);
        private ValueAnimator geometryAnimator;
        private androidx.core.view.OneShotPreDrawListener geometryStart;
        private int geometryWidth;
        private float geometryFrameAlpha;
        private boolean capturingGeometryFrame;

        void beginGeometryTransition() {
            beginGeometryTransition(null);
        }

        void beginGeometryTransition(Rect affected) {
            if (Build.VERSION.SDK_INT >= 26 && !ValueAnimator.areAnimatorsEnabled()) {
                finishGeometryTransition();
                return;
            }
            if (!isAttachedToWindow() || !isShown() || !isHardwareAccelerated()
                    || getWindowVisibility() != View.VISIBLE || getWidth() <= 0 || getHeight() <= 0) return;
            Rect visible = new Rect();
            if (!getLocalVisibleRect(visible) || visible.isEmpty()) return;
            if (affected != null && !visible.intersect(affected)) return;
            if (geometryFrame != null) {
                // A burst of changes to the same visible area shares one old
                // frame. A different area must not be obscured by stale artwork.
                if (geometryFrameBounds.contains(visible)) return;
                finishGeometryTransition();
            }
            if (isLayoutRequested()) return;
            // Keep at most one bounded frame of the real preview, not a second
            // message tree. Continuous slider drags update the live layout directly.
            final float scale = Math.min(1f, (float) Math.sqrt(1000000.0 /
                    ((double) visible.width() * visible.height())));
            final int width = Math.max(1, (int) (visible.width() * scale));
            final int height = Math.max(1, (int) (visible.height() * scale));
            Bitmap frame = null;
            try {
                frame = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
                Canvas capture = new Canvas(frame);
                capture.scale(width / (float) visible.width(), height / (float) visible.height());
                capture.translate(-visible.left, -visible.top);
                capturingGeometryFrame = true;
                draw(capture);
            } catch (RuntimeException | OutOfMemoryError ignored) {
                // Some native media requires a hardware canvas; keep the live
                // renderer usable when this optional transition cannot be captured.
                // This frame was never submitted to a hardware display list.
                if (frame != null) frame.recycle();
                return;
            } finally {
                capturingGeometryFrame = false;
            }
            geometryFrame = frame;
            geometryFrameBounds.set(visible);
            geometryWidth = getWidth();
            geometryFrameAlpha = 1f;
            // Do not spend animation time while the new native cells are still
            // waiting for measure/layout. Begin at the first drawable frame.
            geometryStart = androidx.core.view.OneShotPreDrawListener.add(this, () -> {
                geometryStart = null;
                if (geometryFrame == null || !isShown() || getWindowVisibility() != View.VISIBLE
                        || geometryWidth != getWidth()) {
                    finishGeometryTransition();
                    return;
                }
                startGeometryFade();
            });
            postInvalidateOnAnimation();
        }

        private void startGeometryFade() {
            ValueAnimator animator = OriGramPreviewTransition.contentAnimator(0f, 1f);
            geometryAnimator = animator;
            animator.addUpdateListener(a -> {
                if (geometryAnimator != a) return;
                geometryFrameAlpha = 1f - (float) a.getAnimatedValue();
                postInvalidateOnAnimation();
            });
            animator.addListener(new AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(Animator animation) {
                    if (geometryAnimator == animation) finishGeometryTransition();
                }
            });
            animator.start();
        }

        void finishGeometryTransition() {
            if (geometryFrame == null && geometryAnimator == null && geometryStart == null) return;
            if (geometryStart != null) {
                geometryStart.removeListener();
                geometryStart = null;
            }
            ValueAnimator old = geometryAnimator;
            geometryAnimator = null;
            if (old != null) old.cancel();
            // The previous hardware display list may still reference the bitmap.
            // Release our reference rather than recycling an in-flight image.
            geometryFrame = null;
            geometryFrameAlpha = 0f;
            postInvalidateOnAnimation();
        }

        @Override public void draw(Canvas canvas) {
            if (geometryFrame != null && geometryWidth != getWidth()) finishGeometryTransition();
            super.draw(canvas);
            if (canvas.isHardwareAccelerated() && !capturingGeometryFrame && geometryFrame != null && geometryFrameAlpha > 0f) {
                geometryFramePaint.setAlpha(Math.round(255f * geometryFrameAlpha));
                canvas.drawBitmap(geometryFrame, null, geometryFrameBounds, geometryFramePaint);
            }
        }

        @Override protected boolean isPassiveAppearancePreview() { return true; }

        @Override protected void onVisibilityChanged(View changedView, int visibility) {
            super.onVisibilityChanged(changedView, visibility);
            if (visibility != VISIBLE) finishGeometryTransition();
        }

        @Override protected void onWindowVisibilityChanged(int visibility) {
            super.onWindowVisibilityChanged(visibility);
            if (visibility != VISIBLE) finishGeometryTransition();
        }

        @Override protected void onDetachedFromWindow() {
            finishGeometryTransition();
            super.onDetachedFromWindow();
        }
    }

    private class ChatAppearancePreview extends AnimatedAppearancePreview {
        private int lastFontSize = SharedConfig.fontSize;
        private int lastRadius = SharedConfig.bubbleRadius;
        private int lastPostOptions = postCounterOptions();
        private boolean lastExactCounts = MessageOption.EXACT_COUNTS.enabled();
        private boolean lastSeconds = SharedConfig.oriGramChatSeconds;
        private boolean lastEditedIcon = MessageOption.EDITED_ICON.enabled();
        private boolean lastTail = MessageOption.NO_TAILS.enabled();
        private boolean lastRevealText = MessageOption.REVEAL_TEXT_SPOILERS.enabled();
        private int lastInlineActions = SharedConfig.inlineActionMask();
        private final org.telegram.ui.Components.OriGramInlineActionPopup inlinePreviewPopup = new org.telegram.ui.Components.OriGramInlineActionPopup();
        private boolean lastRevealMedia = MessageOption.REVEAL_MEDIA_SPOILERS.enabled();
        private int lastStickerSize = SharedConfig.oriGramStickerSize();
        private int lastStickerRadius = SharedConfig.oriGramStickerRadius();
        private boolean lastForwardDate = MessageOption.FORWARD_DATE.enabled();
        private boolean lastReverseHistory;
        private boolean lastCompact = SharedConfig.compactMode;
        private boolean last24Hour = LocaleController.is24HourFormat;
        private Theme.ThemeInfo lastTheme = Theme.getCurrentTheme();
        private int lastAccent = lastTheme == null ? -1 : lastTheme.currentAccentId;
        private int naturalWidth = -1;
        private int naturalHeight = -1;
        void beginMetadataTransition(MessageOption option) {
            if (option == null || option == MessageOption.NO_TAILS) {
                beginGeometryTransition();
                return;
            }
            Rect affected = new Rect();
            for (ChatMessageCell cell : getCells()) {
                if (cell == null || cell.getMessageObject() == null) continue;
                MessageObject message = cell.getMessageObject();
                if (option == MessageOption.EDITED_ICON && message.messageOwner.edit_date != 0) {
                    affected.union(0, cell.getTop(), getWidth(), cell.getBottom());
                } else if (option == MessageOption.REVEAL_TEXT_SPOILERS && message.messageOwner.entities != null) {
                    for (TLRPC.MessageEntity entity : message.messageOwner.entities) {
                        if (entity instanceof TLRPC.TL_messageEntitySpoiler) {
                            affected.union(0, cell.getTop(), getWidth(), cell.getBottom());
                            break;
                        }
                    }
                } else if (option == MessageOption.FORWARD_DATE && message.messageOwner.fwd_from != null) {
                    // Forward metadata may reflow the message and everything below it.
                    affected.union(0, cell.getTop(), getWidth(), getHeight());
                }
            }
            if (!affected.isEmpty()) beginGeometryTransition(affected);
        }

        private ChatMessageCell gestureCell, lastTapCell, indicatorCell;
        private Runnable pendingSampleTap, pendingSampleHold;
        private org.telegram.ui.ActionBar.ActionBarPopupWindow sampleMenu;

        private void cancelSampleTap() {
            if (pendingSampleTap != null) removeCallbacks(pendingSampleTap);
            pendingSampleTap = null;
        }

        private void cancelSampleHold() {
            if (pendingSampleHold != null) removeCallbacks(pendingSampleHold);
            pendingSampleHold = null;
        }

        private void openSampleMenu(ChatMessageCell cell) {
            if (!isAttachedToWindow() || !isShown() || cell == null || !cell.isShown()) return;
            if (sampleMenu != null) sampleMenu.dismiss();
            sampleMenu = OriGramMessageMenuEditor.showMessageSample(cell, ThemeActivity.this, ThemeActivity.this.getResourceProvider(), cell.getMessageObject().messageOwner.post);
        }

        private org.telegram.ui.Components.OriGramInlineActionSpan pressedPreviewInline;
        private ReactionsLayoutInBubble.VisibleReaction pressedPreviewReaction;
        private float gestureX, gestureY, lastTapX, lastTapY, indicatorX, indicatorY, indicatorAlpha;
        private long lastTapTime;
        private int gestureDirection;
        private boolean gestureRejected;
        private String gestureAction;
        private Drawable gestureIcon;
        private ValueAnimator gestureAnimator;
        private final OriGramGestureFollow messageGestureFollow = new OriGramGestureFollow(0f, .5f, offset -> {
            if (indicatorCell != null) indicatorCell.setSlidingOffset(offset);
            invalidate();
        });
        private final Paint gesturePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int indicatorDirection;
        private final ServiceFill swipeFill = new ServiceFill(ThemeActivity.this.getResourceProvider());
        private final OriGramMessageSwipeIndicator swipeIndicator = new OriGramMessageSwipeIndicator(this::invalidate);

        private void resetSwipeIndicator() {
            swipeIndicator.reset();
        }

        ChatAppearancePreview(Context context) {
            super(context, 0, null, true);
            updateHistoryPreviewOrder();
        }


        private ValueAnimator styleAnimator;

        private void animateMessageStyle(float originXInWindow) {
            if (styleAnimator != null) styleAnimator.cancel();
            if (!isShown() || !isAttachedToWindow() || getHeight() <= 0 ||
                    !MessagesController.getGlobalMainSettings().getBoolean("view_animations", true)) return;
            if (Build.VERSION.SDK_INT >= 29 && ValueAnimator.areAnimatorsEnabled() &&
                    SharedConfig.getDevicePerformanceClass() != SharedConfig.PERFORMANCE_CLASS_LOW) {
                int[] location = new int[2];
                getLocationInWindow(location);
                if (beginStyleMorph(originXInWindow - location[0])) {
                    styleAnimator = ValueAnimator.ofFloat(0f, 1f);
                    styleAnimator.setDuration(MessageStylePickerView.DURATION);
                    styleAnimator.setInterpolator(MessageStylePickerView.CURVE);
                    styleAnimator.addUpdateListener(a -> setStyleMorphProgress((float) a.getAnimatedValue()));
                    styleAnimator.addListener(new android.animation.AnimatorListenerAdapter() {
                        @Override public void onAnimationEnd(android.animation.Animator animator) {
                            endStyleMorph();
                            styleAnimator = null;
                        }
                    });
                    styleAnimator.start();
                    return;
                }
            }
            beginGeometryTransition();
        }

        private void updateHistoryPreviewOrder() {
            boolean reverse = MessageOption.REVERSE_MESSAGE_HISTORY.enabled();
            if (reverse == lastReverseHistory) return;
            lastReverseHistory = reverse;
            // Keep each native message cell and its state, only rearrange the views.
            ChatMessageCell[] cells = getCells();
            for (int i = 0; i < cells.length; i++) {
                ChatMessageCell cell = cells[reverse ? cells.length - 1 - i : i];
                if (cell != null && cell.getParent() == this) bringChildToFront(cell);
            }
            naturalHeight = -1;
            requestLayout();
            invalidate();
        }

        private static final int POST_FORWARDS = 1, POST_TOTAL = 2, POST_PAID = 4, POST_MULTIPLE = 8;

        private int postCounterOptions() {
            return (MessageOption.POST_FORWARD_COUNT.enabled() ? POST_FORWARDS : 0)
                    | (MessageOption.POST_REACTION_TOTAL.enabled() ? POST_TOTAL : 0)
                    | (MessageOption.POST_REACTION_PAID.enabled() ? POST_PAID : 0)
                    | (MessageOption.POST_REACTION_MULTIPLE_TYPES.enabled() ? POST_MULTIPLE : 0);
        }

        private long visiblePostReactionTotal(MessageObject message, int options) {
            return (options & POST_TOTAL) == 0 ? 0 : ChatMessageCell.getOriGramPostReactionTotal(
                    message, (options & POST_PAID) != 0, (options & POST_MULTIPLE) != 0);
        }

        void beginPostCounterTransition(int nextOptions) {
            int current = postCounterOptions();
            if (current == nextOptions) return;
            Rect affected = new Rect();
            for (ChatMessageCell cell : getCells()) {
                if (cell == null || cell.getMessageObject() == null) continue;
                MessageObject message = cell.getMessageObject();
                if (message.messageOwner == null || !message.messageOwner.post) continue;
                boolean forwardsChanged = ((current ^ nextOptions) & POST_FORWARDS) != 0
                        && message.messageOwner.forwards > 0;
                boolean reactionsChanged = visiblePostReactionTotal(message, current)
                        != visiblePostReactionTotal(message, nextOptions);
                if (forwardsChanged || reactionsChanged) {
                    // Timestamp width can change the last line and move later posts.
                    affected.union(0, cell.getTop(), getWidth(), getHeight());
                }
            }
            if (!affected.isEmpty()) beginGeometryTransition(affected);
        }

        @Override
        protected boolean isPassiveAppearancePreview() {
            return true;
        }

        private boolean hasTextSpoiler(MessageObject message) {
            if (message.messageOwner == null || message.messageOwner.entities == null) return false;
            for (TLRPC.MessageEntity entity : message.messageOwner.entities) {
                if (entity instanceof TLRPC.TL_messageEntitySpoiler) return true;
            }
            return false;
        }

        void refreshAppearance() {
            updateHistoryPreviewOrder();
            Theme.ThemeInfo theme = Theme.getCurrentTheme();
            int accent = theme == null ? -1 : theme.currentAccentId;
            int stickerSize = SharedConfig.oriGramStickerSize(), stickerRadius = SharedConfig.oriGramStickerRadius();
            int fontSize = SharedConfig.fontSize, radius = SharedConfig.bubbleRadius;
            int postOptions = postCounterOptions(), previousPostOptions = lastPostOptions;
            boolean exactCounts = MessageOption.EXACT_COUNTS.enabled();
            boolean tail = MessageOption.NO_TAILS.enabled();
            boolean revealText = MessageOption.REVEAL_TEXT_SPOILERS.enabled();
            boolean revealMedia = MessageOption.REVEAL_MEDIA_SPOILERS.enabled();
            boolean forwardDate = MessageOption.FORWARD_DATE.enabled();
            boolean seconds = SharedConfig.oriGramChatSeconds;
            boolean editedIcon = MessageOption.EDITED_ICON.enabled();
            boolean compact = SharedConfig.compactMode;
            boolean hour24 = LocaleController.is24HourFormat;

            // Global geometry/format changes still use the full native layout.
            // Local changes only rebind messages which can actually display them.
            boolean all = lastFontSize != fontSize || lastRadius != radius
                    || lastExactCounts != exactCounts || lastTail != tail
                    || lastSeconds != seconds || lastCompact != compact
                    || last24Hour != hour24 || lastTheme != theme || lastAccent != accent;
            boolean stickers = lastStickerSize != stickerSize || lastStickerRadius != stickerRadius;
            boolean textSpoilers = lastRevealText != revealText;
            boolean inlineActions = lastInlineActions != SharedConfig.inlineActionMask();
            lastInlineActions = SharedConfig.inlineActionMask();
            if (inlineActions) inlinePreviewPopup.dismiss();
            boolean mediaSpoilers = lastRevealMedia != revealMedia;
            boolean forwarded = lastForwardDate != forwardDate;
            boolean edited = lastEditedIcon != editedIcon;
            boolean counters = previousPostOptions != postOptions;

            lastStickerSize = stickerSize;
            lastStickerRadius = stickerRadius;
            lastFontSize = fontSize;
            lastRadius = radius;
            lastPostOptions = postOptions;
            lastExactCounts = exactCounts;
            lastTail = tail;
            lastRevealText = revealText;
            lastRevealMedia = revealMedia;
            lastForwardDate = forwardDate;
            lastSeconds = seconds;
            lastEditedIcon = editedIcon;
            lastCompact = compact;
            last24Hour = hour24;
            lastTheme = theme;
            lastAccent = accent;

            if (all || stickers || textSpoilers || mediaSpoilers || forwarded || edited || counters || inlineActions) {
                boolean layoutChanged = false;
                for (ChatMessageCell cell : getCells()) {
                    if (cell == null || cell.getMessageObject() == null) continue;
                    MessageObject message = cell.getMessageObject();
                    boolean affected = all || stickers && (message.type == MessageObject.TYPE_STICKER
                            || message.type == MessageObject.TYPE_ANIMATED_STICKER)
                            || textSpoilers && hasTextSpoiler(message)
                            || inlineActions && message.messageOwner != null
                            && (!org.telegram.messenger.OriGramCurrencyText.find(message.messageOwner.message).isEmpty()
                            || !org.telegram.messenger.OriGramUnitText.find(message.messageOwner.message).isEmpty()
                            || !org.telegram.ui.Components.OriGramMathText.find(message.messageOwner.message).isEmpty()
                            || !org.telegram.ui.Components.OriGramTimeZoneText.find(message.messageOwner.message).isEmpty());
                    if (!affected && message.messageOwner != null) {
                        if (mediaSpoilers) {
                            TLRPC.MessageMedia media = MessageObject.getMedia(message.messageOwner);
                            affected = media != null && media.spoiler;
                        }
                        if (!affected) affected = forwarded && message.messageOwner.fwd_from != null
                                || edited && message.messageOwner.edit_date != 0;
                        if (!affected && counters && message.messageOwner.post) {
                            affected = ((previousPostOptions ^ postOptions) & POST_FORWARDS) != 0
                                    && message.messageOwner.forwards > 0
                                    || visiblePostReactionTotal(message, previousPostOptions)
                                    != visiblePostReactionTotal(message, postOptions);
                        }
                    }
                    if (!affected) continue;
                    message.resetLayout();
                    cell.forceResetMessageObject();
                    cell.requestLayout();
                    layoutChanged = true;
                }
                if (layoutChanged) {
                    naturalHeight = -1;
                    requestLayout();
                }
            }
            // Wallpaper/emoji changes still redraw the original renderer, without
            // rebuilding both message layouts when the geometry is unchanged.
            invalidate();
        }


        private String actionFor(ChatMessageCell cell, int gesture) {
            return OriGramMessageMenuEditor.gestureAction(false, cell.getMessageObject().isOutOwner()
                    || cell.getMessageObject().isOut(), gesture);
        }

        private boolean customGesture(String action) {
            return !OriGramMessageMenuEditor.GESTURE_NATIVE.equals(action)
                    && !OriGramMessageMenuEditor.GESTURE_NONE.equals(action);
        }

        private ChatMessageCell bubbleAt(float x, float y) {
            for (ChatMessageCell cell : getCells()) {
                if (cell == null || cell.getMessageObject() == null) continue;
                float cx = x - cell.getX(), cy = y - cell.getY();
                if (cx >= cell.getBackgroundDrawableLeft() && cx <= cell.getBackgroundDrawableRight()
                        && cy >= Math.max(0, cell.getBackgroundDrawableTop())
                        && cy < cell.getHeight()) return cell;
            }
            return null;
        }

        private TLRPC.Reaction previewReactionAt(ChatMessageCell cell, float x, float y) {
            final ReactionsLayoutInBubble layout = cell.reactionsLayoutInBubble;
            final float rx = x - cell.getX() - layout.x;
            final float ry = y - cell.getY() - cell.getPaddingTop() - layout.y;
            for (ReactionsLayoutInBubble.ReactionButton button : layout.reactionButtons) {
                if (!button.paid && button.reaction != null && rx >= button.x && rx < button.x + button.width
                        && ry >= button.y && ry < button.y + button.height) {
                    return button.reaction;
                }
            }
            return null;
        }

        private void clearGestureAnimation() {
            messageGestureFollow.stop();
            if (gestureAnimator != null) {
                gestureAnimator.cancel();
                gestureAnimator = null;
            }
            if (indicatorCell != null) indicatorCell.setSlidingOffset(0f);
            indicatorCell = null;
            indicatorDirection = 0;
            resetSwipeIndicator();
            indicatorAlpha = 0f;
            gestureIcon = null;
            invalidate();
        }

        private void setGestureIcon(String action) {
            int icon = OriGramMessageMenuEditor.gestureIcon(false, action);
            gestureIcon = icon == 0 ? null : getContext().getDrawable(icon);
            if (gestureIcon != null) {
                gestureIcon = gestureIcon.mutate();
                gestureIcon.setTint(Theme.getColor(Theme.key_chat_serviceText));
            }
        }

        private void togglePreviewReaction(ChatMessageCell cell) {
            // The preview has synthetic peer IDs. Never apply actual chat reaction
            // restrictions or send a request for these sample messages.
            final String reaction = MediaDataController.getInstance(UserConfig.selectedAccount).getDoubleTapReaction();
            if (reaction == null || reaction.isEmpty()) return;
            togglePreviewReaction(cell, ReactionsLayoutInBubble.VisibleReaction.fromEmojicon(reaction));
        }

        private void togglePreviewReaction(ChatMessageCell cell, ReactionsLayoutInBubble.VisibleReaction visible) {
            final MessageObject message = cell.getMessageObject();
            final int account = UserConfig.selectedAccount;
            if (message == null || visible == null) return;
            if (message.messageOwner.reactions == null) {
                message.messageOwner.reactions = new TLGen_MessageReactions_messageReactions();
                message.messageOwner.reactions.can_see_list = true;
            }
            final TLGen_MessageReactions reactions = message.messageOwner.reactions;
            final long self = UserConfig.getInstance(account).getClientUserId();
            TLRPC.ReactionCount target = null;
            int chosenCount = 0;
            int maxOrder = 0;
            for (TLRPC.ReactionCount count : reactions.results) {
                if (ReactionsUtils.compare(count.reaction, visible)) target = count;
                if (count.chosen && !(count.reaction instanceof TLRPC.TL_reactionPaid)) {
                    chosenCount++;
                    maxOrder = Math.max(maxOrder, count.chosen_order);
                }
            }
            final boolean added = target == null || !target.chosen;
            if (!added) {
                target.chosen = false;
                if (--target.count <= 0) reactions.results.remove(target);
                reactions.recent_reactions.removeIf(peer -> MessageObject.getPeerId(peer.peer_id) == self
                        && ReactionsUtils.compare(peer.reaction, visible));
            } else {
                final int limit = Math.max(1, MessagesController.getInstance(account).getMaxUserReactionsCount());
                while (chosenCount >= limit) {
                    TLRPC.ReactionCount oldest = null;
                    for (TLRPC.ReactionCount count : reactions.results) {
                        if (count.chosen && !(count.reaction instanceof TLRPC.TL_reactionPaid)
                                && (oldest == null || count.chosen_order < oldest.chosen_order)) oldest = count;
                    }
                    if (oldest == null) break;
                    final ReactionsLayoutInBubble.VisibleReaction removed = ReactionsLayoutInBubble.VisibleReaction.fromTL(oldest.reaction);
                    oldest.chosen = false;
                    if (--oldest.count <= 0) reactions.results.remove(oldest);
                    reactions.recent_reactions.removeIf(peer -> MessageObject.getPeerId(peer.peer_id) == self
                            && ReactionsUtils.compare(peer.reaction, removed));
                    chosenCount--;
                }
                if (target == null) {
                    target = new TLRPC.TL_reactionCount();
                    target.reaction = visible.toTLReaction();
                    reactions.results.add(target);
                }
                target.chosen = true;
                target.count++;
                target.chosen_order = maxOrder + 1;
                TLGen_MessagePeerReaction recent = new TLGen_MessagePeerReaction_messagePeerReaction();
                recent.peer_id = new TLGen_Peer_peerUser();
                recent.peer_id.user_id = self;
                recent.reaction = visible.toTLReaction();
                reactions.recent_reactions.add(0, recent);
            }
            message.messageOwner.flags |= 1 << 20;
            message.reactionsChanged = true;
            // The preview mutates its existing MessageObject. ChatMessageCell
            // only consumes reactionsChanged inside its content-rebuild branch;
            // rebinding the same object without forceUpdate skips that branch.
            message.forceUpdate = true;
            cell.setMessageObject(message, null, false, false, false);
            cell.requestLayout();
            cell.invalidate();
            naturalHeight = -1;
            requestLayout();
            ReactionsEffectOverlay.removeCurrent(false);
            if (added && cell.isAttachedToWindow()) {
                ReactionsEffectOverlay.show(ThemeActivity.this, null, cell, null,
                        cell.getWidth() / 2f, cell.getHeight() / 2f, visible, account,
                        ReactionsEffectOverlay.ownReactionAnimation(ReactionsEffectOverlay.SHORT_ANIMATION));
                ReactionsEffectOverlay.startAnimation();
            }
            cell.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
                @Override public boolean onPreDraw() {
                    cell.getViewTreeObserver().removeOnPreDrawListener(this);
                    if (!cell.isAttachedToWindow()) return true;
                    cell.getTransitionParams().resetAnimation();
                    cell.getTransitionParams().animateChange();
                    cell.getTransitionParams().animateChange = true;
                    cell.getTransitionParams().animateChangeProgress = 0f;
                    ValueAnimator animator = ValueAnimator.ofFloat(0f, 1f);
                    animator.addUpdateListener(value -> {
                        cell.getTransitionParams().animateChangeProgress = (float) value.getAnimatedValue();
                        cell.invalidate();
                    });
                    animator.addListener(new AnimatorListenerAdapter() {
                        @Override public void onAnimationEnd(Animator animation) {
                            cell.getTransitionParams().resetAnimation();
                            cell.getTransitionParams().animateChange = false;
                            cell.getTransitionParams().animateChangeProgress = 1f;
                            cell.invalidate();
                        }
                    });
                    animator.start();
                    return false;
                }
            });
        }

        private void settleGesture(ChatMessageCell cell, boolean commit) {
            messageGestureFollow.stop();
            final float from = cell.getSlidingOffsetX();
            if (commit && OriGramMessageMenuEditor.GESTURE_REACTION.equals(gestureAction)) {
                togglePreviewReaction(cell);
            }
            final float peak = OriGramMessageSwipeIndicator.releasePeak(from, indicatorDirection, commit);
            final int duration = OriGramMessageSwipeIndicator.releaseDuration(peak);
            gestureAnimator = ValueAnimator.ofFloat(0f, duration);
            gestureAnimator.setDuration(duration);
            gestureAnimator.setInterpolator(new android.view.animation.LinearInterpolator());
            gestureAnimator.addUpdateListener(a -> {
                cell.setSlidingOffset(OriGramMessageSwipeIndicator.releaseOffset(from, peak, (float) a.getAnimatedValue()));
                invalidate();
            });
            gestureAnimator.addListener(new AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(Animator animation) {
                    cell.setSlidingOffset(0f);
                    indicatorCell = null;
                    indicatorDirection = 0;
                    resetSwipeIndicator();
                    invalidate();
                }
            });
            gestureAnimator.start();
        }

        private void previewDoubleTap(ChatMessageCell cell, float x, float y) {
            String action = actionFor(cell, OriGramMessageMenuEditor.GESTURE_DOUBLE_TAP);
            if (OriGramMessageMenuEditor.GESTURE_NONE.equals(action)) return;
            if (OriGramMessageMenuEditor.GESTURE_NATIVE.equals(action)
                    || OriGramMessageMenuEditor.GESTURE_REACTION.equals(action)) {
                togglePreviewReaction(cell);
                return;
            }
            indicatorCell = cell;
            indicatorX = x;
            indicatorY = y;
            setGestureIcon(action);
            gestureAnimator = ValueAnimator.ofFloat(1f, 0f);
            gestureAnimator.setDuration(360);
            gestureAnimator.addUpdateListener(a -> {
                indicatorAlpha = (float) a.getAnimatedValue();
                invalidate();
            });
            gestureAnimator.start();
        }

        @Override
        public boolean dispatchTouchEvent(MotionEvent event) {
            // The samples never invoke actual chat actions. Posts can open their
            // configured menu too, without toggling synthetic paid reactions.
            final int action = event.getActionMasked();
            final float x = event.getX(), y = event.getY();
            final int slop = ViewConfiguration.get(getContext()).getScaledTouchSlop();
            if (action == MotionEvent.ACTION_DOWN) {
                cancelSampleTap();
                cancelSampleHold();
                clearGestureAnimation();
                pressedPreviewReaction = null;
                pressedPreviewInline = null;
                gestureCell = null;
                for (ChatMessageCell cell : getCells()) {
                    if (cell == null || cell.getMessageObject() == null) continue;
                    final TLRPC.Reaction reaction = previewReactionAt(cell, x, y);
                    if (reaction != null) {
                        gestureCell = cell;
                        pressedPreviewReaction = ReactionsLayoutInBubble.VisibleReaction.fromTL(reaction);
                        lastTapCell = null;
                        break;
                    }
                }
                if (gestureCell == null) gestureCell = bubbleAt(x, y);
                if (gestureCell != null && pressedPreviewReaction == null) {
                    pressedPreviewInline = gestureCell.oriGramInlineActionAt(x - gestureCell.getX(), y - gestureCell.getY());
                    if (pressedPreviewInline != null) lastTapCell = null;
                }
                gestureX = x;
                gestureY = y;
                gestureDirection = 0;
                gestureRejected = false;
                gestureAction = null;
                if (gestureCell == null || gestureCell != lastTapCell
                        || event.getEventTime() - lastTapTime > ViewConfiguration.getDoubleTapTimeout()) lastTapCell = null;
                if (gestureCell != null && pressedPreviewReaction == null && pressedPreviewInline == null) {
                    ChatMessageCell target = gestureCell;
                    pendingSampleHold = () -> {
                        pendingSampleHold = null;
                        if (gestureCell != target || gestureRejected || gestureDirection != 0) return;
                        gestureRejected = true;
                        lastTapCell = null;
                        openSampleMenu(target);
                    };
                    postDelayed(pendingSampleHold, ViewConfiguration.getLongPressTimeout());
                }
                return gestureCell != null;
            }
            if (gestureCell == null) return false;
            final float dx = x - gestureX, dy = y - gestureY;
            if (action != MotionEvent.ACTION_MOVE || Math.abs(dx) > slop || Math.abs(dy) > slop) cancelSampleHold();
            if (pressedPreviewInline != null) {
                if (action == MotionEvent.ACTION_MOVE) {
                    if (Math.abs(dx) > slop || Math.abs(dy) > slop) gestureRejected = true;
                } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL
                        || action == MotionEvent.ACTION_POINTER_DOWN) {
                    ChatMessageCell cell = gestureCell;
                    org.telegram.ui.Components.OriGramInlineActionSpan span = pressedPreviewInline;
                    pressedPreviewInline = null;
                    gestureCell = null;
                    lastTapCell = null;
                    if (action == MotionEvent.ACTION_UP && !gestureRejected
                            && Math.abs(dx) <= slop && Math.abs(dy) <= slop
                            && cell.oriGramInlineActionAt(x - cell.getX(), y - cell.getY()) == span) {
                        if (sampleMenu != null) { sampleMenu.dismiss(); sampleMenu = null; }
                        inlinePreviewPopup.show(cell, x - cell.getX(), y - cell.getY(), span, ThemeActivity.this.getResourceProvider());
                    }
                }
                return true;
            }
            if (pressedPreviewReaction != null) {
                // A reaction pill is an independent single-tap target.
                if (action == MotionEvent.ACTION_MOVE) {
                    if (Math.abs(dx) > slop || Math.abs(dy) > slop) gestureRejected = true;
                } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL
                        || action == MotionEvent.ACTION_POINTER_DOWN) {
                    final ChatMessageCell cell = gestureCell;
                    final ReactionsLayoutInBubble.VisibleReaction reaction = pressedPreviewReaction;
                    pressedPreviewReaction = null;
                    gestureCell = null;
                    lastTapCell = null;
                    final TLRPC.Reaction released = previewReactionAt(cell, x, y);
                    if (action == MotionEvent.ACTION_UP && !gestureRejected
                            && Math.abs(dx) <= slop && Math.abs(dy) <= slop
                            && event.getEventTime() - event.getDownTime() < ViewConfiguration.getLongPressTimeout()
                            && released != null && ReactionsUtils.compare(released, reaction)) {
                        togglePreviewReaction(cell, reaction);
                    }
                }
                return true;
            }
            if (action == MotionEvent.ACTION_MOVE) {
                if (gestureDirection == 0 && !gestureRejected) {
                    if (Math.abs(dy) > slop && Math.abs(dy) >= Math.abs(dx)) {
                        gestureRejected = true;
                        lastTapCell = null;
                    } else if (Math.abs(dx) >= slop && Math.abs(dx) > Math.abs(dy) * 1.5f) {
                        String configured = actionFor(gestureCell, dx < 0
                                ? OriGramMessageMenuEditor.GESTURE_LEFT : OriGramMessageMenuEditor.GESTURE_RIGHT);
                        boolean allowed = dx < 0 ? !OriGramMessageMenuEditor.GESTURE_NONE.equals(configured)
                                : customGesture(configured);
                        lastTapCell = null;
                        if (allowed) {
                            gestureDirection = dx < 0 ? -1 : 1;
                            indicatorDirection = gestureDirection;
                            gestureAction = configured;
                            gestureX += gestureDirection * slop;
                            indicatorCell = gestureCell;
                            messageGestureFollow.snap(0f);
                            indicatorY = gestureCell.getTop() + gestureCell.getHeight() / 2f;
                            setGestureIcon(configured);
                            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                        } else gestureRejected = true;
                    }
                }
                if (gestureDirection != 0) {
                    float raw = x - gestureX;
                    float offset = OriGramMessageSwipeIndicator.clampOffset(raw, gestureDirection);
                    if (raw != offset) gestureX = x - offset;
                    messageGestureFollow.setTarget(swipeIndicator.updateDrag(offset, gestureDirection, this));
                }
                return true;
            }
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL || action == MotionEvent.ACTION_POINTER_DOWN) {
                ChatMessageCell cell = gestureCell;
                gestureCell = null;
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
                if (gestureDirection != 0) {
                    if (action == MotionEvent.ACTION_UP) {
                        float offset = OriGramMessageSwipeIndicator.clampOffset(dx, gestureDirection);
                        swipeIndicator.updateDrag(offset, gestureDirection, this);
                    }
                    boolean commit = action == MotionEvent.ACTION_UP && swipeIndicator.isDragComplete();
                    if (!commit) swipeIndicator.cancelPendingPulse();
                    settleGesture(cell, commit);
                } else if (action == MotionEvent.ACTION_UP && !gestureRejected
                        && Math.abs(dx) <= slop && Math.abs(dy) <= slop
                        && event.getEventTime() - event.getDownTime() < ViewConfiguration.getLongPressTimeout()) {
                    org.telegram.ui.Components.OriGramInlineActionSpan inlineAction = cell.oriGramInlineActionAt(x - cell.getX(), y - cell.getY());
                    if (inlineAction != null && cell.oriGramInlineActionAt(gestureX - cell.getX(), gestureY - cell.getY()) == inlineAction) {
                        lastTapCell = null;
                        inlinePreviewPopup.show(cell, x - cell.getX(), y - cell.getY(), inlineAction, ThemeActivity.this.getResourceProvider());
                    } else if (lastTapCell == cell && event.getDownTime() - lastTapTime <= ViewConfiguration.getDoubleTapTimeout()
                            && Math.hypot(x - lastTapX, y - lastTapY) <= ViewConfiguration.get(getContext()).getScaledDoubleTapSlop()) {
                        lastTapCell = null;
                        previewDoubleTap(cell, x, y);
                    } else {
                        lastTapCell = cell;
                        lastTapTime = event.getEventTime();
                        lastTapX = x;
                        lastTapY = y;
                        pendingSampleTap = () -> {
                            pendingSampleTap = null;
                            lastTapCell = null;
                            openSampleMenu(cell);
                        };
                        postDelayed(pendingSampleTap, ViewConfiguration.getDoubleTapTimeout());
                    }
                } else lastTapCell = null;
                gestureDirection = 0;
                return true;
            }
            return true;
        }

        @Override
        protected void dispatchDraw(Canvas canvas) {
            if (indicatorDirection != 0) drawSwipeIndicator(canvas);
            super.dispatchDraw(canvas);
            if (indicatorDirection != 0 || gestureIcon == null || indicatorAlpha <= 0f) return;
            final float radius = dp(16) * Math.min(1f, indicatorAlpha * 1.5f);
            gesturePaint.setColor(Theme.getColor(Theme.key_chat_serviceBackground));
            gesturePaint.setAlpha(Math.round(255 * indicatorAlpha));
            canvas.drawCircle(indicatorX, indicatorY, radius, gesturePaint);
            int size = Math.round(radius * .65f);
            gestureIcon.setBounds(Math.round(indicatorX) - size, Math.round(indicatorY) - size,
                    Math.round(indicatorX) + size, Math.round(indicatorY) + size);
            gestureIcon.setAlpha(Math.round(255 * indicatorAlpha));
            gestureIcon.draw(canvas);
        }

        private void drawSwipeIndicator(Canvas canvas) {
            if (indicatorCell == null || Thread.currentThread() != Looper.getMainLooper().getThread()) return;
            MessageObject message = indicatorCell.getMessageObject();
            swipeFill.setPosition(getMeasuredWidth(), getHeight(), 0, getY());
            swipeIndicator.draw(canvas, indicatorCell.getSlidingOffsetX(), indicatorDirection,
                    message != null && message.isOut(), getMeasuredWidth(),
                    indicatorCell.getTop() + indicatorCell.getMeasuredHeight() / 2f,
                    swipeFill,
                    gestureIcon != null ? gestureIcon : ThemeActivity.this.getThemedDrawable(Theme.key_drawable_replyIcon));
        }

        @Override
        protected void onDetachedFromWindow() {
            cancelSampleTap();
            cancelSampleHold();
            inlinePreviewPopup.dismiss();
            if (sampleMenu != null) { sampleMenu.dismiss(); sampleMenu = null; }
            if (styleAnimator != null) styleAnimator.cancel();
            clearGestureAnimation();
            lastTapCell = gestureCell = null;
            super.onDetachedFromWindow();
        }

        int getNaturalHeight(int width) {
            if (naturalHeight < 0 || naturalWidth != width || isLayoutRequested()) {
                measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
                naturalWidth = width;
                naturalHeight = getMeasuredHeight();
            }
            return naturalHeight;
        }
    }

    private CharSequence getPersonalizationTitle() {
        return settingsTitleOverride != null ? settingsTitleOverride : getString(R.string.ChatSettings);
    }

    private void refreshChatListPreview() {
        if (listView == null || chatListRow < 0 || currentType != THEME_TYPE_BASIC) return;
        RecyclerView.ViewHolder holder = listView.findViewHolderForAdapterPosition(chatListRow);
        View preview = previewContent(holder);
        if (preview instanceof org.telegram.ui.Components.OriGramChatListEditor.PassivePreview) {
            ((org.telegram.ui.Components.OriGramChatListEditor.PassivePreview) preview).refresh();
        }
    }

    private int previewRowY(FrameLayout root, int row) {
        RecyclerView.ViewHolder holder = listView.findViewHolderForAdapterPosition(row);
        View preview = previewAnchor(holder);
        if (preview == null || !preview.isAttachedToWindow()) return -1;
        int[] source = new int[2], parent = new int[2];
        preview.getLocationOnScreen(source);
        root.getLocationOnScreen(parent);
        return source[1] - parent[1];
    }

    private int previewNavigationInset(View editor) {
        View decor = getParentActivity() == null ? null : getParentActivity().getWindow().getDecorView();
        return OriGramPreviewLayout.bottomInset(editor, decor, getBottomInset());
    }

    private void updateChatListEditorInsets() {
        if (chatListEditor == null) return;
        int top = OriGramPreviewLayout.topInset(listView, simpleActionBar != null);
        chatListEditor.updateInsets(top, previewNavigationInset(chatListEditor));
    }

    private String appearanceAssetsTitle() {
        return "ru".equals(org.telegram.messenger.OriGramSettingsStrings.language())
                ? "Иконки, шрифты и эмодзи" : "Icons, fonts and emoji";
    }

    private void refreshAppearanceAssets() {
        if (listView != null && iconPackRow >= 0) {
            View preview = previewContent(listView.findViewHolderForAdapterPosition(iconPackRow));
            if (preview instanceof AppearanceAssetsPreview) ((AppearanceAssetsPreview) preview).refresh(false);
        }
        if (appearanceAssetsEditor != null && !appearanceAssetsEditor.closing) {
            appearanceAssetsEditor.refreshControls();
            appearanceAssetsEditor.preview.refresh(false);
        } else if (appearanceApplyAfterExit) {
            applyAppearanceAssetsOnExit();
        }
    }

    /** Compact appearance samples, shared by the collapsed row and editor. */
    private final class AppearanceAssetsPreview extends LinearLayout {
        final ImageView[] icons = new ImageView[org.telegram.messenger.OriGramAppearanceSamples.iconCount()];
        final ImageView[] emojis = new ImageView[org.telegram.messenger.OriGramAppearanceSamples.emojiCount()];
        final TextView sampleTitle, sampleText, sampleBold, sampleItalic;
        final ImageView launcherIcon;
        String iconKey, emojiKey, fontKey;
        volatile int iconRevision, emojiRevision, fontRevision;
        int launcherResource = -1;
        private final boolean overview;
        private boolean sampleColorsInitialized;
        private int sampleSurfaceColor, sampleInkColor, sampleTileColor;
        final OriGramPreviewSampleSection[] sections = new OriGramPreviewSampleSection[4];

        AppearanceAssetsPreview(Context context, boolean overview) {
            super(context);
            this.overview = overview;
            setOrientation(VERTICAL);
            setGravity(Gravity.CENTER_HORIZONTAL);
            // The common overview card supplies the backing plate. Leave an
            // even inset around the individual sample capsules, like the composer.
            setPadding(dp(6), dp(6), dp(6), dp(6));
            if (!overview) setClipToOutline(true);

            LinearLayout top = new LinearLayout(context);
            top.setGravity(Gravity.CENTER_VERTICAL);
            addView(top, new LinearLayout.LayoutParams(-1, -2));
            LinearLayout app = sections[0] = sampleSection(context);
            launcherIcon = new ImageView(context);
            launcherIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            launcherIcon.setPadding(dp(2), dp(2), dp(2), dp(2));
            launcherIcon.setContentDescription(fontText("Иконка приложения", "App icon"));
            app.addView(launcherIcon, new LinearLayout.LayoutParams(dp(46), dp(46)));
            // A match-parent height follows the typography during measurement
            // and can be shorter than the icon plus the section's padding.
            top.addView(app, new LinearLayout.LayoutParams(dp(62), -2));
            LinearLayout typography = sections[1] = sampleSection(context);
            LinearLayout.LayoutParams fontParams = new LinearLayout.LayoutParams(0, -2, 1f);
            fontParams.leftMargin = dp(6);
            top.addView(typography, fontParams);

            sampleTitle = sampleLabel(context, "Aa Бб 0123", 20);
            typography.addView(sampleTitle, new LinearLayout.LayoutParams(-1, -2));
            LinearLayout styles = new LinearLayout(context);
            styles.setGravity(Gravity.CENTER);
            sampleText = sampleLabel(context, fontText("Обычный", "Regular"), 12);
            sampleBold = sampleLabel(context, fontText("Жирный", "Bold"), 12);
            sampleItalic = sampleLabel(context, fontText("Курсив", "Italic"), 12);
            for (TextView label : new TextView[]{sampleText, sampleBold, sampleItalic}) {
                styles.addView(label, new LinearLayout.LayoutParams(0, -2, 1f));
            }
            LinearLayout.LayoutParams stylesParams = new LinearLayout.LayoutParams(-1, -2);
            stylesParams.topMargin = dp(4);
            typography.addView(styles, stylesParams);

            LinearLayout iconSection = sections[2] = sampleSection(context);
            LinearLayout iconRow = new LinearLayout(context);
            iconRow.setGravity(Gravity.CENTER);
            for (int i = 0; i < icons.length; i++) {
                ImageView image = new ImageView(context);
                image.setScaleType(ImageView.ScaleType.FIT_CENTER);
                image.setPadding(dp(3), dp(3), dp(3), dp(3));
                image.setImageResource(org.telegram.messenger.OriGramAppearanceSamples.iconId(i));
                iconRow.addView(image, new LinearLayout.LayoutParams(0, dp(28), 1f));
                icons[i] = image;
            }
            iconSection.addView(iconRow, new LinearLayout.LayoutParams(-1, -2));
            addSampleSection(iconSection);

            LinearLayout emojiSection = sections[3] = sampleSection(context);
            LinearLayout emojiRow = new LinearLayout(context);
            emojiRow.setGravity(Gravity.CENTER);
            for (int i = 0; i < emojis.length; i++) {
                ImageView image = new ImageView(context);
                image.setScaleType(ImageView.ScaleType.FIT_CENTER);
                image.setPadding(dp(3), dp(2), dp(3), dp(2));
                image.setImageDrawable(org.telegram.messenger.Emoji.getEmojiDrawable(
                        org.telegram.messenger.OriGramAppearanceSamples.emoji(i)));
                emojiRow.addView(image, new LinearLayout.LayoutParams(0, dp(31), 1f));
                emojis[i] = image;
            }
            emojiSection.addView(emojiRow, new LinearLayout.LayoutParams(-1, -2));
            addSampleSection(emojiSection);
            updateSampleColors();
            refreshLauncherIcon();
        }

        private OriGramPreviewSampleSection sampleSection(Context context) {
            OriGramPreviewSampleSection section = new OriGramPreviewSampleSection(context);
            section.setOrientation(VERTICAL);
            section.setGravity(Gravity.CENTER);
            section.setPadding(dp(5), dp(5), dp(5), dp(5));
            return section;
        }

        private void addSampleSection(LinearLayout section) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = dp(5);
            addView(section, lp);
        }

        private TextView sampleLabel(Context context, CharSequence text, int size) {
            TextView label = new TextView(context);
            label.setText(text);
            label.setTextSize(size);
            label.setGravity(Gravity.CENTER);
            label.setIncludeFontPadding(false);
            label.setMaxLines(2);
            label.setEllipsize(android.text.TextUtils.TruncateAt.END);
            return label;
        }

        private void refreshLauncherIcon() {
            Context app = getContext().getApplicationContext();
            int resource = app.getApplicationInfo().icon;
            if (resource == launcherResource && launcherIcon.getDrawable() != null) return;
            sections[0].beginContentChange();
            try {
                launcherIcon.setImageDrawable(app.getPackageManager().getApplicationIcon(app.getApplicationInfo()));
                launcherResource = resource;
            } catch (RuntimeException e) {
                FileLog.e(e);
                try {
                    launcherIcon.setImageResource(resource);
                    launcherResource = resource;
                } catch (RuntimeException ignored) {
                    launcherIcon.setImageDrawable(null);
                }
            }
        }

        private void updateSampleColors() {
            int surface = getThemedColor(Theme.key_windowBackgroundWhite);
            int text = getThemedColor(Theme.key_windowBackgroundWhiteBlackText);
            // Match the native composer surface in the passive overview.
            // Fullscreen asset editing retains its existing two-surface style.
            int tile = getThemedColor(overview ? Theme.key_chat_messagePanelBackground : Theme.key_windowBackgroundGray);
            if (sampleColorsInitialized && sampleSurfaceColor == surface
                    && sampleInkColor == text && sampleTileColor == tile) return;
            // Do not fade an old theme over the new colors or recreate the
            // backgrounds on every asynchronous font/icon/emoji refresh.
            for (OriGramPreviewSampleSection section : sections) section.finishContentChange();
            if (!overview && (!sampleColorsInitialized || sampleSurfaceColor != surface))
                setBackground(Theme.createRoundRectDrawable(dp(16), surface));
            if (!sampleColorsInitialized || sampleInkColor != text) {
                sampleTitle.setTextColor(text);
                sampleText.setTextColor(text);
                sampleBold.setTextColor(text);
                sampleItalic.setTextColor(text);
                for (ImageView icon : icons) icon.setColorFilter(text);
            }
            if (!sampleColorsInitialized || sampleTileColor != tile) {
                for (LinearLayout section : sections) section.setBackground(Theme.createRoundRectDrawable(dp(12), tile));
            }
            sampleSurfaceColor = surface;
            sampleInkColor = text;
            sampleTileColor = tile;
            sampleColorsInitialized = true;
        }

        private void applySampleFonts(android.graphics.Typeface[] faces) {
            if (sampleText.getTypeface() == faces[0] && sampleTitle.getTypeface() == faces[1]
                    && sampleBold.getTypeface() == faces[2] && sampleItalic.getTypeface() == faces[3]) return;
            sections[1].beginContentChange();
            sampleText.setTypeface(faces[0]);
            sampleTitle.setTypeface(faces[1]);
            sampleBold.setTypeface(faces[2]);
            sampleItalic.setTypeface(faces[3]);
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            refresh(false);
        }

        @Override protected void onDetachedFromWindow() {
            iconRevision++;
            emojiRevision++;
            fontRevision++;
            iconKey = emojiKey = fontKey = null;
            super.onDetachedFromWindow();
        }

        void refresh(boolean force) {
            updateSampleColors();
            refreshLauncherIcon();
            final Context app = getContext().getApplicationContext();
            final boolean system = org.telegram.messenger.OriGramSystemFonts.requested(app);
            final String fontId = org.telegram.messenger.OriGramSystemFonts.requestedId(app);
            org.telegram.messenger.OriGramSystemFonts.Variation variation =
                    org.telegram.messenger.OriGramSystemFonts.variation(app, fontId);
            String nextFont = org.telegram.messenger.OriGramAppearanceSamples.fontKey(fontId, system, variation);
            if (!nextFont.equals(fontKey)) {
                fontKey = nextFont;
                int revision = ++fontRevision;
                java.lang.ref.WeakReference<AppearanceAssetsPreview> target = new java.lang.ref.WeakReference<>(this);
                org.telegram.messenger.OriGramAppearanceSamples.fonts(app, fontId, system, variation, () -> {
                    AppearanceAssetsPreview view = target.get();
                    return view != null && revision == view.fontRevision;
                }, faces -> {
                    AppearanceAssetsPreview view = target.get();
                    if (view == null || revision != view.fontRevision) return;
                    if (faces != null) view.applySampleFonts(faces);
                    else view.fontKey = null;
                });
            }

            String nextIcons = org.telegram.messenger.OriGramAppearanceSamples.iconKey();
            if (!nextIcons.equals(iconKey)) {
                iconKey = nextIcons;
                int revision = ++iconRevision;
                java.lang.ref.WeakReference<AppearanceAssetsPreview> target = new java.lang.ref.WeakReference<>(this);
                org.telegram.messenger.OriGramAppearanceSamples.icons(app, nextIcons, () -> {
                    AppearanceAssetsPreview view = target.get();
                    return view != null && revision == view.iconRevision;
                }, result -> {
                    AppearanceAssetsPreview view = target.get();
                    if (view == null || revision != view.iconRevision) return;
                    if (result == null) { view.iconKey = null; return; }
                    view.sections[2].beginContentChange();
                    for (int i = 0; i < view.icons.length; i++) {
                        if (result[i] != null) view.icons[i].setImageBitmap(result[i]);
                        else view.icons[i].setImageResource(org.telegram.messenger.OriGramAppearanceSamples.iconId(i));
                    }
                });
            }

            String nextEmoji = org.telegram.messenger.OriGramLocalEmoji.requestedId(app);
            if (!nextEmoji.equals(emojiKey)) {
                emojiKey = nextEmoji;
                int revision = ++emojiRevision;
                java.lang.ref.WeakReference<AppearanceAssetsPreview> target = new java.lang.ref.WeakReference<>(this);
                org.telegram.messenger.OriGramAppearanceSamples.emojis(app, nextEmoji, () -> {
                    AppearanceAssetsPreview view = target.get();
                    return view != null && revision == view.emojiRevision;
                }, result -> {
                    AppearanceAssetsPreview view = target.get();
                    if (view == null || revision != view.emojiRevision) return;
                    if (result == null) { view.emojiKey = null; return; }
                    view.sections[3].beginContentChange();
                    for (int i = 0; i < view.emojis.length; i++) {
                        if (result[i] != null) view.emojis[i].setImageBitmap(result[i]);
                        else view.emojis[i].setImageDrawable(org.telegram.messenger.Emoji.getEmojiDrawable(
                                org.telegram.messenger.OriGramAppearanceSamples.emoji(i)));
                    }
                });
            }
        }
    }

    private void openSimplePreviewEditor(int kind) {
        if (previewSettingsBackground != null || simplePreviewEditor != null || getParentActivity() == null
                || !(fragmentView instanceof FrameLayout) || listView == null || listView.getParent() != fragmentView) return;
        FrameLayout root = (FrameLayout) fragmentView;
        PreviewSettingsBackground background = new PreviewSettingsBackground(root);
        previewSettingsBackground = background;
        Runnable close = () -> closeSimplePreviewEditor(true);
        OriGramPreviewLayout.SinglePage editor;
        if (kind == 0) {
            OriGramChatListHeaderSettingsActivity source = new OriGramChatListHeaderSettingsActivity();
            source.setCurrentAccount(currentAccount);
            source.setResourceProvider(getResourceProvider());
            editor = source.createInline(root.getContext(), this, close, getSimpleMenuOverlay());
            simplePreviewSourceRow = chatListHeaderEditorRow;
        } else if (kind == 1) {
            OriGramMainTabsSettingsActivity source = new OriGramMainTabsSettingsActivity();
            source.setCurrentAccount(currentAccount);
            source.setResourceProvider(getResourceProvider());
            editor = source.createInline(root.getContext(), close);
            simplePreviewSourceRow = mainTabsEditorRow;
        } else if (kind == 2) {
            OriGramDrawerSettingsActivity source = new OriGramDrawerSettingsActivity();
            source.setCurrentAccount(currentAccount);
            source.setResourceProvider(getResourceProvider());
            editor = source.createInline(root.getContext(), this, close, getSimpleMenuOverlay());
            simplePreviewSourceRow = drawerEditorRow;
        } else if (kind == 3) {
            OriGramCameraSettingsActivity source = new OriGramCameraSettingsActivity();
            source.setCurrentAccount(currentAccount);
            source.setResourceProvider(getResourceProvider());
            editor = source.createInline(root.getContext(), close, getSimpleMenuOverlay());
            simplePreviewSourceRow = cameraEditorRow;
        } else if (kind == 4) {
            editor = new OriGramMediaPickerEditor(root.getContext(), getResourceProvider(), close, getSimpleMenuOverlay());
            simplePreviewSourceRow = mediaPickerEditorRow;
        } else {
            editor = new OriGramSelectionEditor(root.getContext(), getResourceProvider(), close, getSimpleMenuOverlay());
            simplePreviewSourceRow = selectionEditorRow;
        }
        simplePreviewEditor = editor;
        int sourceY = previewRowY(root, simplePreviewSourceRow);
        editor.cover.setAlpha(0);
        root.addView(editor, root.indexOfChild(listView) + 1, LayoutHelper.createFrame(-1, -1));
        updateSimplePreviewEditorInsets();
        editor.resumeEditor();
        background.coverHeader(editor);
        OriGramPreviewTransition.open(editor, editor.panel, editor.preview, editor.cover, sourceY, background,
                () -> simplePreviewEditor == editor && !editor.closing, () -> {
                    background.hideHeader(editor);
                    background.detach();
                });
    }

    private void updateSimplePreviewEditorInsets() {
        if (simplePreviewEditor == null) return;
        simplePreviewEditor.updateInsets(OriGramPreviewLayout.topInset(listView, simpleActionBar != null),
                previewNavigationInset(simplePreviewEditor));
    }

    private void closeSimplePreviewEditor(boolean animated) {
        OriGramPreviewLayout.SinglePage editor = simplePreviewEditor;
        if (editor == null || editor.closing && animated) return;
        editor.closing = true;
        editor.dispose();
        PreviewSettingsBackground background = previewSettingsBackground;
        if (background != null) {
            background.cancelFade();
            background.coverHeader(editor);
            background.restore();
        }
        Runnable finish = () -> {
            if (simplePreviewEditor != editor) return;
            if (editor.getParent() instanceof ViewGroup) ((ViewGroup) editor.getParent()).removeView(editor);
            simplePreviewEditor = null;
            if (background != null) background.finish();
            int row = simplePreviewSourceRow;
            simplePreviewSourceRow = -1;
            if (animated && listAdapter != null && row >= 0) listAdapter.notifyItemChanged(row);
        };
        if (animated && background != null && editor.isAttachedToWindow() && editor.getParent() instanceof FrameLayout) {
            OriGramPreviewTransition.close(editor, editor.panel, editor.preview, editor.cover,
                    previewRowY((FrameLayout) editor.getParent(), simplePreviewSourceRow), background, finish);
        } else finish.run();
    }

    private void openAppearanceAssets() {
        if (simplePreviewEditor != null || appearanceAssetsEditor != null || chatAppearanceEditor != null || chatListEditor != null || messageMenuEditor != null
                || applyingLocalFont || applyingIconPack || getParentActivity() == null || !(fragmentView instanceof FrameLayout)
                || listView == null || listView.getParent() != fragmentView) return;
        FrameLayout root = (FrameLayout) fragmentView;
        PreviewSettingsBackground background = new PreviewSettingsBackground(root);
        previewSettingsBackground = background;
        AppearanceAssetsEditor editor = new AppearanceAssetsEditor(root.getContext());
        appearanceAssetsEditor = editor;
        int startY = previewRowY(root, iconPackRow);
        editor.cover.setAlpha(0);
        root.addView(editor, root.indexOfChild(listView) + 1, LayoutHelper.createFrame(-1, -1));
        editor.updateInsets();
        background.coverHeader(editor);
        OriGramPreviewTransition.open(editor, editor.panel, editor.previewViewport, editor.cover, startY, background,
                () -> appearanceAssetsEditor == editor && !editor.closing, () -> {
                    background.hideHeader(editor);
                    background.detach();
                });
    }

    private void closeAppearanceAssets(boolean animated) {
        AppearanceAssetsEditor editor = appearanceAssetsEditor;
        if (editor == null || editor.closing && animated) return;
        editor.closing = true;
        editor.removeCallbacks(editor.refreshFontVariation);
        if (animated) appearanceApplyAfterExit = true;
        PreviewSettingsBackground background = previewSettingsBackground;
        if (background != null) {
            background.cancelFade();
            background.coverHeader(editor);
            background.restore();
        }
        Runnable finish = () -> {
            if (appearanceAssetsEditor != editor) return;
            if (editor.getParent() instanceof ViewGroup) ((ViewGroup) editor.getParent()).removeView(editor);
            appearanceAssetsEditor = null;
            if (background != null) background.finish();
            if (animated && listAdapter != null && iconPackRow >= 0) listAdapter.notifyItemChanged(iconPackRow);
            if (animated) applyAppearanceAssetsOnExit();
        };
        if (animated && background != null && editor.isAttachedToWindow() && editor.getParent() instanceof FrameLayout) {
            FrameLayout root = (FrameLayout) editor.getParent();
            OriGramPreviewTransition.close(editor, editor.panel, editor.previewViewport, editor.cover,
                    previewRowY(root, iconPackRow), background, finish);
        } else finish.run();
    }

    private final class AppearanceAssetsEditor extends OriGramPreviewLayout.Host {
        final AppearanceAssetsPreview preview;
        final ScrollView previewViewport;
        final OriGramPreviewEditor.Panel panel;
        final OriGramSheetMotion.AnimatedScrollView scroll;
        final LinearLayout controls;
        final OriGramPreviewEditor.TitleView title;
        final android.graphics.drawable.ColorDrawable cover;
        int controlsRevision;
        boolean launcherExpanded;
        LinearLayout axesHost;
        boolean closing;
        private final Runnable refreshFontVariation = this::refreshVariableSample;

        AppearanceAssetsEditor(Context context) {
            super(context);
            cover = new android.graphics.drawable.ColorDrawable(OriGramPreviewLayout.previewBackdropColor(getResourceProvider()));
            setBackground(cover);
            setClickable(true);
            preview = new AppearanceAssetsPreview(context, false);
            previewViewport = new ScrollView(context);
            previewViewport.setVerticalScrollBarEnabled(false);
            previewViewport.setOverScrollMode(View.OVER_SCROLL_NEVER);
            previewViewport.setBackground(Theme.createRoundRectDrawable(dp(16), getThemedColor(Theme.key_windowBackgroundWhite)));
            previewViewport.setClipToOutline(true);
            previewViewport.addView(preview, new ScrollView.LayoutParams(-1, -2));
            addView(previewViewport, LayoutHelper.createLinear(-1, -2, OriGramPreviewLayout.PREVIEW_SIDE_DP,
                    OriGramPreviewLayout.PREVIEW_TOP_DP, OriGramPreviewLayout.PREVIEW_SIDE_DP, OriGramPreviewLayout.PREVIEW_BOTTOM_DP));
            panel = new OriGramPreviewEditor.Panel(context, () -> closeAppearanceAssets(true), () -> closing);
            panel.setBackground(OriGramPreviewLayout.panelSurface(getResourceProvider()));
            addView(panel, new LinearLayout.LayoutParams(-1, 0, 1f));
            View handle = new View(context) {
                final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
                @Override protected void onDraw(Canvas canvas) {
                    OriGramSheetMotion.drawPanelHandle(canvas, paint, panel, getWidth() / 2f, dp(5),
                            getThemedColor(Theme.key_dialogTextGray2), getThemedColor(Theme.key_featuredStickers_addButton));
                }
            };
            handle.setContentDescription(getString(R.string.Close));
            handle.setOnClickListener(v -> closeAppearanceAssets(true));
            panel.addView(handle, LayoutHelper.createLinear(-1, OriGramPreviewLayout.HANDLE_DP));
            title = new OriGramPreviewEditor.TitleView(context);
            title.setGravity(Gravity.CENTER);
            title.setTextSize(20);
            title.setTypeface(AndroidUtilities.bold());
            title.setTextColor(getThemedColor(Theme.key_dialogTextBlack));
            title.setCapsuleStyle(getResourceProvider());
            panel.addView(title, LayoutHelper.createLinear(-1, 40, 52, 4, 52, 4));
            title.setText(appearanceAssetsTitle());
            scroll = new OriGramSheetMotion.AnimatedScrollView(context);
            scroll.setVerticalScrollBarEnabled(false);
            scroll.setClipToPadding(true);
            controls = new LinearLayout(context);
            controls.setOrientation(VERTICAL);
            controls.setPadding(dp(12), 0, dp(12), 0);
            scroll.addView(controls, new ScrollView.LayoutParams(-1, -2));
            panel.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
            panel.floatHeaderAboveScroll(title, scroll, dp(OriGramPreviewLayout.HEADER_DP));
            panel.installHeaderGlass(getResourceProvider());
            refreshControls();
            preview.refresh(false);
        }

        void updateInsets() {
            setPadding(0, OriGramPreviewLayout.topInset(listView, simpleActionBar != null), 0, 0);
            OriGramPreviewLayout.setBottomPadding(scroll, OriGramPreviewLayout.contentBottom(previewNavigationInset(this)));
        }

        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            int height = OriGramPreviewLayout.availableHeight(heightSpec, this);
            int width = Math.max(1, MeasureSpec.getSize(widthSpec) - getPaddingLeft() - getPaddingRight()
                    - dp(2 * OriGramPreviewLayout.PREVIEW_SIDE_DP));
            preview.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
            int cap = OriGramPreviewLayout.fitPreview(height, height,
                    dp(OriGramPreviewLayout.HANDLE_DP + OriGramPreviewLayout.HEADER_DP),
                    scroll.getPaddingBottom() + dp(48));
            int previewHeight = smoothPreviewHeight(widthSpec, cap, preview.getMeasuredHeight());
            if (previewViewport.getLayoutParams().height != previewHeight) {
                previewViewport.getLayoutParams().height = previewHeight;
                previewViewport.forceLayout();
                panel.forceLayout();
            }
            super.onMeasure(widthSpec, heightSpec);
        }

        private OriGramDropdown dropdown(String title, String[] choices, java.util.function.IntPredicate selected,
                                         java.util.function.IntConsumer choose, int icon) {
            OriGramDropdown row = new OriGramDropdown(getContext(), getResourceProvider(), title,
                    choices, selected, choose, false, null);
            row.setStandaloneOverlay(getSimpleMenuOverlay());
            row.setMenuMaxHeightDp(360);
            row.setLabelIcon(icon);
            return row;
        }

        private void addGroup(View... rows) {
            for (View row : rows) controls.addView(row, new LinearLayout.LayoutParams(-1, -2));
            OriGramSettingsCapsules.wrap(controls, getResourceProvider(), null, rows);
        }

        private void importFile(int request) {
            if (getParentActivity() == null) return;
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            try { startActivityForResult(intent, request); }
            catch (Exception e) {
                FileLog.e(e);
                if (request == REQUEST_LOCAL_EMOJI_FONT) showLocalEmojiMessage(ogText("local_emoji_failed"));
                else if (request == REQUEST_LOCAL_TEXT_FONT) {
                    Activity activity = getParentActivity();
                    if (activity != null) showDialog(new AlertDialog.Builder(activity).setTitle(ogText("system_font_title"))
                            .setMessage(fontText("Не удалось открыть выбор файла.", "Could not open the file picker."))
                            .setPositiveButton(getString(R.string.OK), null).create());
                } else showCustomUiIconPackResult(ogText("icon_pack_import_failed"));
            }
        }

        private void refreshVariableSample() {
            if (!closing) {
                preview.refresh(false);
            }
        }

        private String axisTitle(String tag) {
            switch (tag) {
                case "wght": return fontText("Жирность", "Weight");
                case "wdth": return fontText("Ширина", "Width");
                case "slnt": return fontText("Наклон", "Slant");
                case "ital": return fontText("Курсив", "Italic");
                case "opsz": return fontText("Оптический размер", "Optical size");
                case "GRAD": return fontText("Насыщенность", "Grade");
                default: return tag;
            }
        }

        private CharSequence axisValue(org.telegram.messenger.OriGramFontAxes.Axis axis, int position) {
            float value = axis.value(position);
            String label = value == Math.rint(value) ? Integer.toString(Math.round(value))
                    : String.format(java.util.Locale.getDefault(), "%.2f", value);
            if ("wdth".equals(axis.tag)) label += "%";
            if ("slnt".equals(axis.tag)) label += "°";
            if (Float.compare(value, axis.normal) == 0) label += " · " + fontText("по умолчанию", "default");
            return label;
        }

        private void loadVariableControls(String id, int revision) {
            Context app = getContext().getApplicationContext();
            java.lang.ref.WeakReference<AppearanceAssetsEditor> target = new java.lang.ref.WeakReference<>(this);
            new Thread(() -> {
                java.util.List<org.telegram.messenger.OriGramFontAxes.Axis> axes =
                        org.telegram.messenger.OriGramSystemFonts.axes(app, id);
                AndroidUtilities.runOnUIThread(() -> {
                    AppearanceAssetsEditor editor = target.get();
                    if (editor == null || editor.closing
                            || revision != editor.controlsRevision
                            || !id.equals(org.telegram.messenger.OriGramSystemFonts.requestedId(app))
                            || axes.isEmpty()) return;
                    editor.addVariableControls(id, axes);
                });
            }, "OriGramFontAxes").start();
        }

        private void addVariableControls(String id, java.util.List<org.telegram.messenger.OriGramFontAxes.Axis> axes) {
            Context context = getContext();
            org.telegram.messenger.OriGramSystemFonts.Variation variation =
                    org.telegram.messenger.OriGramSystemFonts.variation(context, id);
            LinearLayout section = new LinearLayout(context);
            section.setOrientation(VERTICAL);
            java.util.ArrayList<org.telegram.ui.Components.OriGramCapsuleSlider> sliders = new java.util.ArrayList<>();
            for (org.telegram.messenger.OriGramFontAxes.Axis axis : axes) {
                final int steps = "ital".equals(axis.tag) && axis.min == 0f && axis.max == 1f
                        ? 1 : org.telegram.messenger.OriGramFontAxes.STEPS;
                org.telegram.ui.Components.OriGramCapsuleSlider slider =
                        new org.telegram.ui.Components.OriGramCapsuleSlider(context, getResourceProvider(), axisTitle(axis.tag),
                                pos -> axisValue(axis, pos * org.telegram.messenger.OriGramFontAxes.STEPS / steps),
                                pos -> {
                                    if (closing || localTextFontBusy || !id.equals(
                                            org.telegram.messenger.OriGramSystemFonts.requestedId(context))) return;
                                    float value = axis.value(pos * org.telegram.messenger.OriGramFontAxes.STEPS / steps);
                                    org.telegram.messenger.OriGramSystemFonts.setAxis(context, id, axis, value);
                                    removeCallbacks(refreshFontVariation);
                                    postDelayed(refreshFontVariation, 80);
                                }, true, true);
                slider.setLabelIcon(R.drawable.origram_control_text);
                slider.setState(0, steps, Math.round(axis.position(variation.value(axis)) * steps
                        / (float) org.telegram.messenger.OriGramFontAxes.STEPS));
                slider.setMarker(axis.position(axis.normal) / (float) org.telegram.messenger.OriGramFontAxes.STEPS);
                slider.setEnabled(!localTextFontBusy);
                sliders.add(slider);
                section.addView(slider, new LinearLayout.LayoutParams(-1, -2));
            }
            OriGramActionButton reset = new OriGramActionButton(context, getResourceProvider(),
                    OriGramActionButton.Kind.ACTION, fontText("Сбросить параметры", "Reset axes"));
            org.telegram.ui.Components.OriGramInlineLabelIcon.apply(reset, R.drawable.msg_reset);
            reset.setOnClickListener(v -> {
                if (closing || localTextFontBusy || !id.equals(org.telegram.messenger.OriGramSystemFonts.requestedId(context))) return;
                org.telegram.messenger.OriGramSystemFonts.resetAxes(context, id);
                refreshAxes();
                preview.refresh(false);
            });
            section.addView(reset, new LinearLayout.LayoutParams(-1, -2));
            section.addView(OriGramSettingsCapsules.heading(context, getResourceProvider(),
                    fontText("Параметры шрифта", "Font axes")), 0, new LinearLayout.LayoutParams(-1, -2));
            for (int i = 1; i < section.getChildCount(); i++) {
                LinearLayout.LayoutParams row = (LinearLayout.LayoutParams) section.getChildAt(i).getLayoutParams();
                row.topMargin = dp(OriGramSettingsCapsules.ROW_SIDE_DP);
            }
            if (axesHost != null) {
                axesHost.removeAllViews();
                axesHost.addView(section, new LinearLayout.LayoutParams(-1, -2));
                axesHost.setVisibility(View.VISIBLE);
            }
        }

        @Override protected void onDetachedFromWindow() {
            removeCallbacks(refreshFontVariation);
            controlsRevision++;
            super.onDetachedFromWindow();
        }

        private void refreshAxes() {
            if (axesHost == null) return;
            axesHost.removeAllViews();
            axesHost.setVisibility(View.GONE);
            int revision = ++controlsRevision;
            String id = org.telegram.messenger.OriGramSystemFonts.requestedId(getContext());
            if (!id.isEmpty()) loadVariableControls(id, revision);
        }

        private void manageFontEntries(boolean emoji) {
            Context context = getContext();
            ArrayList<String> names = new ArrayList<>();
            ArrayList<String> ids = new ArrayList<>();
            ArrayList<Runnable> removals = new ArrayList<>();
            if (emoji) {
                for (org.telegram.messenger.OriGramLocalEmoji.Entry entry : org.telegram.messenger.OriGramLocalEmoji.entries(context)) {
                    names.add(entry.name); ids.add(entry.id); removals.add(() -> removeLocalEmoji(entry));
                }
            } else {
                for (org.telegram.messenger.OriGramSystemFonts.Entry entry : org.telegram.messenger.OriGramSystemFonts.entries(context)) {
                    names.add(entry.name); ids.add(entry.id); removals.add(() -> removeTextFont(entry));
                }
            }
            Activity activity = getParentActivity();
            if (activity == null || names.isEmpty()) return;
            showDialog(new AlertDialog.Builder(activity)
                    .setTitle(emoji ? fontText("Свои наборы эмодзи", "Custom emoji sets") : fontText("Свои шрифты", "Custom fonts"))
                    .setItems(names.toArray(new CharSequence[0]), (dialog, which) ->
                            AndroidUtilities.runOnUIThread(() -> showLocalFontActions(ids.get(which), names.get(which), emoji, removals.get(which))))
                    .create());
        }

        void refreshControls() {
            controlsRevision++;
            controls.removeAllViews();
            Context context = getContext();

            int[] packs = {org.telegram.messenger.OriGramIconPacks.NATIVE,
                    org.telegram.messenger.OriGramIconPacks.TABLER, org.telegram.messenger.OriGramIconPacks.SOLAR};
            java.util.List<org.telegram.messenger.OriGramIconStack.Layer> layers =
                    org.telegram.messenger.OriGramCustomIconPack.getRequestedLayers();
            ArrayList<String> iconChoices = new ArrayList<>();
            for (int pack : packs) iconChoices.add(iconPackName(pack));
            for (org.telegram.messenger.OriGramIconStack.Layer layer : layers) {
                iconChoices.add(layer.name + " · " + ogText(layer.enabled ? "icon_pack_enabled" : "icon_pack_disabled"));
            }
            int create = iconChoices.size();
            iconChoices.add(ogText("icon_pack_create"));
            int importIcon = iconChoices.size();
            iconChoices.add(ogText("icon_pack_import"));
            OriGramDropdown icons = dropdown(ogText("icon_pack_title"), iconChoices.toArray(new String[0]),
                    i -> i < packs.length && org.telegram.messenger.OriGramIconPacks.getRequestedPack() == packs[i],
                    i -> {
                        if (customUiIconPackBusy) return;
                        if (i < packs.length) {
                            org.telegram.messenger.OriGramIconPacks.setSelectedPack(context, packs[i]);
                            preview.refresh(false);
                        } else if (i < create) {
                            int index = i - packs.length;
                            AndroidUtilities.runOnUIThread(() -> showCustomUiIconPackActions(layers.get(index), index, layers.size()));
                        } else if (i == create) {
                            AndroidUtilities.runOnUIThread(ThemeActivity.this::createCustomUiIconPack);
                        } else if (i == importIcon) {
                            AndroidUtilities.runOnUIThread(() -> importFile(REQUEST_CUSTOM_UI_ICON_PACK));
                        }
                    }, R.drawable.msg_palette);
            icons.setEnabled(!customUiIconPackBusy);
            controls.addView(icons, new LinearLayout.LayoutParams(-1, -2));

            java.util.List<org.telegram.messenger.OriGramSystemFonts.Entry> fonts =
                    org.telegram.messenger.OriGramSystemFonts.entries(context);
            ArrayList<String> fontChoices = new ArrayList<>();
            fontChoices.add(ogText("system_font_telegram"));
            fontChoices.add(ogText("system_font_android"));
            for (org.telegram.messenger.OriGramSystemFonts.Entry entry : fonts) fontChoices.add(entry.name);
            int importFont = fontChoices.size();
            if (org.telegram.messenger.OriGramSystemFonts.supported())
                fontChoices.add(fontText("Импортировать шрифт", "Import font"));
            int manageFont = fontChoices.size();
            if (!fonts.isEmpty()) fontChoices.add(fontText("Управление шрифтами", "Manage fonts"));
            OriGramDropdown font = dropdown(ogText("system_font_title"), fontChoices.toArray(new String[0]),
                    i -> {
                        String id = org.telegram.messenger.OriGramSystemFonts.requestedId(context);
                        if (i < 2) return id.isEmpty() && org.telegram.messenger.OriGramSystemFonts.requested(context) == (i == 1);
                        return i < 2 + fonts.size() && fonts.get(i - 2).id.equals(id);
                    }, i -> {
                        if (localTextFontBusy) return;
                        if (i < 2) {
                            org.telegram.messenger.OriGramSystemFonts.request(context, i == 1);
                        } else if (i < 2 + fonts.size()) {
                            if (!org.telegram.messenger.OriGramSystemFonts.select(context, fonts.get(i - 2).id)) return;
                        } else {
                            if (i == manageFont && !fonts.isEmpty()) AndroidUtilities.runOnUIThread(() -> manageFontEntries(false));
                            else if (i == importFont && org.telegram.messenger.OriGramSystemFonts.supported())
                                AndroidUtilities.runOnUIThread(() -> importFile(REQUEST_LOCAL_TEXT_FONT));
                            return;
                        }
                        preview.refresh(false);
                        refreshAxes();
                    }, R.drawable.origram_control_text);
            font.setEnabled(!localTextFontBusy);
            controls.addView(font, new LinearLayout.LayoutParams(-1, -2));
            axesHost = new LinearLayout(context);
            axesHost.setOrientation(VERTICAL);
            axesHost.setVisibility(View.GONE);
            controls.addView(axesHost, new LinearLayout.LayoutParams(-1, -2));

            java.util.List<org.telegram.messenger.OriGramLocalEmoji.Entry> emojiPacks =
                    org.telegram.messenger.OriGramLocalEmoji.entries(context);
            ArrayList<String> emojiChoices = new ArrayList<>();
            emojiChoices.add(ogText("local_emoji_native"));
            for (org.telegram.messenger.OriGramLocalEmoji.Entry entry : emojiPacks) emojiChoices.add(entry.name);
            int importEmoji = emojiChoices.size();
            if (org.telegram.messenger.OriGramLocalEmoji.supported())
                emojiChoices.add(fontText("Импортировать набор эмодзи", "Import emoji set"));
            int manageEmoji = emojiChoices.size();
            if (!emojiPacks.isEmpty()) emojiChoices.add(fontText("Управление наборами", "Manage sets"));
            OriGramDropdown emoji = dropdown(ogText("local_emoji_title"), emojiChoices.toArray(new String[0]),
                    i -> {
                        String id = org.telegram.messenger.OriGramLocalEmoji.requestedId(context);
                        return i == 0 ? id.isEmpty() : i <= emojiPacks.size() && emojiPacks.get(i - 1).id.equals(id);
                    }, i -> {
                        if (localEmojiBusy) return;
                        if (i == 0) {
                            if (!org.telegram.messenger.OriGramLocalEmoji.requestedId(context).isEmpty())
                                AndroidUtilities.runOnUIThread(() -> changeLocalEmoji(null));
                        } else if (i <= emojiPacks.size()) {
                            AndroidUtilities.runOnUIThread(() -> selectLocalEmoji(emojiPacks.get(i - 1).id));
                        } else if (i == manageEmoji && !emojiPacks.isEmpty()) {
                            AndroidUtilities.runOnUIThread(() -> manageFontEntries(true));
                        } else if (i == importEmoji && org.telegram.messenger.OriGramLocalEmoji.supported()) {
                            AndroidUtilities.runOnUIThread(() -> importFile(REQUEST_LOCAL_EMOJI_FONT));
                        }
                    }, R.drawable.input_smile);
            emoji.setEnabled(!localEmojiBusy);
            controls.addView(emoji, new LinearLayout.LayoutParams(-1, -2));

            OriGramActionButton launcher = new OriGramActionButton(context, getResourceProvider(),
                    OriGramActionButton.Kind.EXPAND, fontText("Иконка приложения", "App icon"));
            org.telegram.ui.Components.OriGramInlineLabelIcon.apply(launcher, R.drawable.msg_newphone);
            launcher.setExpanded(launcherExpanded);
            AppIconsSelectorCell selector = new AppIconsSelectorCell(context, ThemeActivity.this, currentAccount);
            controls.addView(launcher, new LinearLayout.LayoutParams(-1, -2));
            controls.addView(selector, new LinearLayout.LayoutParams(-1, -2));
            OriGramSettingsCapsules.Group group = OriGramSettingsCapsules.wrap(controls, getResourceProvider(), null,
                    icons, font, axesHost, emoji, launcher, selector);
            refreshAxes();
            OriGramSettingsCapsules.Dependency dependency = OriGramSettingsCapsules.dependentRows(group, launcher, selector);
            dependency.setExpanded(launcherExpanded, false);
            launcher.setOnClickListener(view -> {
                launcherExpanded = !launcherExpanded;
                launcher.setExpanded(launcherExpanded);
                dependency.setExpanded(launcherExpanded, true);
            });
        }
    }

    private final class PreviewSettingsBackground extends org.telegram.ui.Components.OriGramPreviewBackground {
        PreviewSettingsBackground(FrameLayout root) {
            super(root, listView, simpleActionBar, menuItem);
        }

        @Override public boolean detach() {
            return previewSettingsBackground == this && super.detach();
        }

        @Override public void finish() {
            super.finish();
            if (previewSettingsBackground == this) previewSettingsBackground = null;
        }
    }

    private void openChatListEditor() {
        openChatListEditor(1);
    }

    private void openChatListEditor(int page) {
        if (simplePreviewEditor != null || appearanceAssetsEditor != null || chatListEditor != null || chatAppearanceEditor != null || messageMenuEditor != null || getParentActivity() == null
                || !(fragmentView instanceof FrameLayout) || listView == null || listView.getParent() != fragmentView) return;
        FrameLayout root = (FrameLayout) fragmentView;
        int startY = previewRowY(root, chatListRow);
        PreviewSettingsBackground background = new PreviewSettingsBackground(root);
        previewSettingsBackground = background;
        chatListEditorClosing = false;
        chatListEditor = new org.telegram.ui.Components.OriGramChatListEditor(root.getContext(), currentAccount,
                getResourceProvider(), () -> closeChatListEditor(true));
        org.telegram.ui.Components.OriGramChatListEditor editor = chatListEditor;
        editor.getBackground().setAlpha(0);
        root.addView(editor, root.indexOfChild(listView) + 1, LayoutHelper.createFrame(-1, -1));
        editor.openPreviewSection(page);
        background.coverHeader(editor);
        updateChatListEditorInsets();
        editor.animateOpen(startY, background, () -> chatListEditor == editor && !chatListEditorClosing, () -> {
            if (chatListEditor == editor && !chatListEditorClosing) {
                background.hideHeader(editor);
                background.detach();
            }
        });
    }

    private void closeChatListEditor(boolean animated) {
        org.telegram.ui.Components.OriGramChatListEditor editor = chatListEditor;
        if (editor == null || chatListEditorClosing && animated) return;
        chatListEditorClosing = true;
        PreviewSettingsBackground background = previewSettingsBackground;
        if (background != null) {
            background.cancelFade();
            background.coverHeader(editor);
            background.restore();
        }
        Runnable finish = () -> {
            if (chatListEditor != editor) return;
            editor.animate().cancel();
            if (editor.getParent() instanceof ViewGroup) ((ViewGroup) editor.getParent()).removeView(editor);
            chatListEditor = null;
            chatListEditorClosing = false;
            if (background != null) background.finish();
            if (simpleActionBar != null) simpleActionBar.setTitle(getPersonalizationTitle());
            refreshChatListPreview();
            refreshChatAppearancePreview();
        };
        if (!animated || !(editor.getParent() instanceof FrameLayout) || !editor.isAttachedToWindow()) {
            finish.run();
            return;
        }
        FrameLayout root = (FrameLayout) editor.getParent();
        if (background == null) {
            finish.run();
            return;
        }
        background.awaitClosingLayout(editor, 4,
                () -> chatListEditor != editor || !listView.isLayoutRequested(), () -> {
                    if (chatListEditor != editor) return;
                    refreshChatListPreview();
                    refreshChatAppearancePreview();
                    editor.animateClose(previewRowY(root, chatListRow), background, finish);
                });
    }

    private void openMessageMenuEditor() {
        openMessageMenuEditor(getMessageMenuPreviewSection());
    }

    private void openMessageMenuEditor(int initialSection) {
        if (simplePreviewEditor != null || appearanceAssetsEditor != null || messageMenuEditor != null || chatAppearanceEditor != null || chatListEditor != null
                || getParentActivity() == null || !(fragmentView instanceof FrameLayout)
                || listView == null || listView.getParent() != fragmentView) return;
        FrameLayout root = (FrameLayout) fragmentView;
        PreviewSettingsBackground background = new PreviewSettingsBackground(root);
        org.telegram.ui.Components.OriGramMessageMenuEditor editor =
                new org.telegram.ui.Components.OriGramMessageMenuEditor(getParentActivity(), getResourceProvider(), true);
        editor.setInitialSection(initialSection);
        setMessageMenuPreviewSection(editor.getSelectedSection());
        messageMenuEditor = editor;
        messageMenuEditorClosing = false;
        previewSettingsBackground = background;
        View content = editor.attachToSettings(() -> {
            syncMessageMenuPreview(editor);
            background.cancelFade();
            background.restore();
        }, () -> closeMessageMenuEditor(true));
        int startY = previewRowY(root, messageMenuEditorRow);
        root.addView(content, root.indexOfChild(listView) + 1, LayoutHelper.createFrame(-1, -1));
        background.coverHeader(content);
        updateMessageMenuEditorInsets();
        editor.animateSettingsOpen(startY, background, () -> messageMenuEditor == editor && !messageMenuEditorClosing, () -> {
            if (messageMenuEditor == editor && !messageMenuEditorClosing) {
                background.hideHeader(content);
                background.detach();
            }
        });
    }

    private void updateMessageMenuEditorInsets() {
        if (messageMenuEditor == null) return;
        int top = OriGramPreviewLayout.topInset(listView, simpleActionBar != null);
        messageMenuEditor.updateSettingsInsets(listView == null ? 0 : listView.getPaddingLeft(),
                top, listView == null ? 0 : listView.getPaddingRight(), previewNavigationInset(messageMenuEditor.getSettingsView()));
    }

    private void syncMessageMenuPreview(org.telegram.ui.Components.OriGramMessageMenuEditor editor) {
        setMessageMenuPreviewSection(editor.getSelectedSection());
        if (listView == null || messageMenuEditorRow < 0) return;
        RecyclerView.ViewHolder holder = listView.findViewHolderForAdapterPosition(messageMenuEditorRow);
        View content = previewContent(holder);
        if (content instanceof org.telegram.ui.Components.OriGramMessageMenuEditor.PassivePreview) {
            org.telegram.ui.Components.OriGramMessageMenuEditor.PassivePreview preview =
                    (org.telegram.ui.Components.OriGramMessageMenuEditor.PassivePreview) content;
            preview.setSelectedSection(getMessageMenuPreviewSection());
            preview.refresh();
        }
    }

    private void closeMessageMenuEditor(boolean animated) {
        org.telegram.ui.Components.OriGramMessageMenuEditor editor = messageMenuEditor;
        if (editor == null || messageMenuEditorClosing && animated) return;
        messageMenuEditorClosing = true;
        syncMessageMenuPreview(editor);
        PreviewSettingsBackground background = previewSettingsBackground;
        if (background != null) {
            background.cancelFade();
            background.restore();
        }
        View content = editor.getSettingsView();
        if (background != null) background.coverHeader(content);
        Runnable finish = () -> {
            if (messageMenuEditor != editor) return;
            editor.disposeSettingsView();
            if (content.getParent() instanceof ViewGroup) ((ViewGroup) content.getParent()).removeView(content);
            messageMenuEditor = null;
            messageMenuEditorClosing = false;
            if (background != null) background.finish();
            RecyclerView.ViewHolder holder = listView.findViewHolderForAdapterPosition(messageMenuEditorRow);
            View passive = previewContent(holder);
            if (passive instanceof org.telegram.ui.Components.OriGramMessageMenuEditor.PassivePreview) {
                org.telegram.ui.Components.OriGramMessageMenuEditor.PassivePreview preview =
                        (org.telegram.ui.Components.OriGramMessageMenuEditor.PassivePreview) passive;
                preview.setSelectedSection(getMessageMenuPreviewSection());
                preview.refresh();
            }
        };
        if (!animated || background == null || !content.isAttachedToWindow()) finish.run();
        else {
            FrameLayout root = (FrameLayout) content.getParent();
            background.awaitClosingLayout(content, 4,
                    () -> messageMenuEditor != editor || !listView.isLayoutRequested(), () -> {
                        if (messageMenuEditor == editor && content.getParent() == root)
                            editor.animateSettingsClose(previewRowY(root, messageMenuEditorRow), background, finish);
                    });
        }
    }

    private void toggleChatAppearance() { openChatAppearance(0, chatAppearancePreviewRow); }

    private void openChatHeaderAppearance() { openChatAppearance(ChatAppearanceEditor.HEADER_TAB, chatHeaderPreviewRow); }

    private void openComposerAppearance() { openChatAppearance(ChatAppearanceEditor.COMPOSER_TAB, composerPreviewRow); }

    private void openChatAppearance(int initialTab, int sourceRow) {
        if (getParentActivity() == null || simplePreviewEditor != null || appearanceAssetsEditor != null || chatAppearanceEditor != null || chatListEditor != null || messageMenuEditor != null
                || !(fragmentView instanceof FrameLayout) || listView == null
                || listView.getParent() != fragmentView) return;
        FrameLayout root = (FrameLayout) fragmentView;
        int startY = previewRowY(root, sourceRow);
        PreviewSettingsBackground background = new PreviewSettingsBackground(root);
        int listIndex = root.indexOfChild(listView);
        ChatAppearanceEditor editor = null;
        try {
            editor = new ChatAppearanceEditor(root.getContext(), initialTab, sourceRow);
            chatAppearanceEditor = editor;
            previewSettingsBackground = background;
            editor.updateInsets();
            editor.editorBackground.setAlpha(0);
            root.addView(editor, listIndex + 1, LayoutHelper.createFrame(-1, -1));
            background.coverHeader(editor);
            editor.animateOpen(startY, background);
        } catch (RuntimeException error) {
            FileLog.e(error);
            if (editor != null) {
                editor.closing = true;
                editor.destroyQuickReactionEditor();
                if (editor.getParent() == root) root.removeView(editor);
            }
            chatAppearanceEditor = null;
            background.finish();
            listView.setAlpha(1f);
            if (simpleActionBar != null) simpleActionBar.setAlpha(1f);
        }
    }

    private void restoreChatAppearanceBackground(ChatAppearanceEditor editor) {
        if (!(editor.getParent() instanceof FrameLayout)) return;
        PreviewSettingsBackground background = previewSettingsBackground;
        if (background != null && background.restore()) {
            listView.setAlpha(1f);
            listAdapter.notifyDataSetChanged();
        }
    }

    private void closeChatAppearance(boolean animated) {
        ChatAppearanceEditor editor = chatAppearanceEditor;
        if (editor == null || editor.closing && animated) return;
        editor.closing = true;
        editor.flushStickerNotification();
        editor.cancelPreviewScrollRestore();
        if (editor.preview != null) editor.preview.finishGeometryTransition();
        for (ChatAppearancePreview sample : new ChatAppearancePreview[]{editor.preview}) {
            if (sample == null) continue;
            for (ChatMessageCell cell : sample.getCells()) {
                if (cell != null && cell.getMessageObject() != null && cell.getMessageObject().type == MessageObject.TYPE_PHOTO)
                    cell.setOriGramMediaSizePreviewEnabled(MessageOption.SHOW_MEDIA_SIZE.enabled(), false);
            }
        }
        editor.resetMenuOverlay.dispose();
        editor.cancelTabTransition();
        editor.destroyWallpaperBrowser();
        editor.destroyNameColorEditor();
        editor.destroyQuickReactionEditor();
        if (chatWallpaperSearch != null) {
            if (simpleActionBar != null && simpleActionBar.isSearchFieldVisible()) simpleActionBar.closeSearchField();
            chatWallpaperSearch.setVisibility(View.GONE);
        }
        if (previewSettingsBackground != null) previewSettingsBackground.cancelFade();
        editor.animate().cancel();
        editor.panel.animate().cancel();
        editor.previewViewport.animate().cancel();

        PreviewSettingsBackground background = previewSettingsBackground;
        if (!(editor.getParent() instanceof FrameLayout)) {
            chatAppearanceEditor = null;
            if (background != null) background.finish();
            return;
        }
        FrameLayout root = (FrameLayout) editor.getParent();
        Runnable restoreList = () -> restoreChatAppearanceBackground(editor);
        Runnable finish = () -> {
            listView.setAlpha(1f);
            if (simpleActionBar != null) simpleActionBar.setAlpha(1f);
            if (editor.getParent() == root) root.removeView(editor);
            if (chatAppearanceEditor == editor) {
                chatAppearanceEditor = null;
                if (background != null) background.finish();
            }
        };
        if (!animated || !root.isAttachedToWindow()) {
            restoreList.run();
            if (simpleActionBar != null) {
                simpleActionBar.setVisibility(View.VISIBLE);
                simpleActionBar.setTitle(getPersonalizationTitle());
            }
            if (menuItem != null) menuItem.setVisibility(View.VISIBLE);
            finish.run();
            return;
        }

        // Keep the current opacity even if opening was interrupted. The restored
        // destination must be drawable underneath the editor throughout the return.
        restoreList.run();
        listView.setAlpha(1f);

        // Wait for the restored RecyclerView to settle. On a first attachment,
        // its section decoration / measured row sizes may need another pass.
        Runnable startClose = () -> {
            if (chatAppearanceEditor != editor || editor.getParent() != root) return;
            int targetY = previewRowY(root, editor.sourceRow);
            if (simpleActionBar != null) {
                simpleActionBar.setTitle(getPersonalizationTitle());
                if (background != null) background.coverHeader(editor);
                simpleActionBar.setAlpha(1f);
                simpleActionBar.setVisibility(View.VISIBLE);
                if (menuItem != null) menuItem.setVisibility(View.VISIBLE);
            }
            if (background != null) {
                OriGramPreviewTransition.close(editor, editor.panel, editor.previewViewport,
                        editor.editorBackground, targetY, background, finish);
            } else finish.run();
        };
        if (background == null) startClose.run();
        else background.awaitClosingLayout(editor, 5, new java.util.function.BooleanSupplier() {
            float lastTarget = Float.NaN;

            @Override public boolean getAsBoolean() {
                if (chatAppearanceEditor != editor || editor.getParent() != root) return true;
                if (listView.getItemAnimator() != null) listView.getItemAnimator().endAnimations();
                RecyclerView.ViewHolder holder = listView.findViewHolderForAdapterPosition(editor.sourceRow);
                View destinationView = previewAnchor(holder);
                boolean ready = destinationView != null && !listView.isLayoutRequested() && !listView.hasPendingAdapterUpdates();
                float target = Float.NaN;
                if (ready) {
                    int[] destination = new int[2];
                    int[] source = new int[2];
                    destinationView.getLocationOnScreen(destination);
                    editor.previewViewport.getLocationOnScreen(source);
                    target = editor.previewViewport.getTranslationY() + destination[1] - source[1];
                }
                boolean stable = ready && !Float.isNaN(lastTarget) && Math.abs(lastTarget - target) < 1f;
                lastTarget = target;
                return stable;
            }
        }, startClose);
    }

    @Override
    public OriGramSheetMotion.BackMotion createOriGramBackMotion() {
        if (hasShownSheet()) return super.createOriGramBackMotion();
        if (closeOpenMenuOverlay(false)) return null;
        if (simplePreviewEditor != null) {
            if (simplePreviewEditor.closing || simplePreviewEditor.handleBack(false)) return null;
            OriGramSheetMotion.BackMotion motion = OriGramPreviewTransition.beginBack(simplePreviewEditor.panel,
                    previewSettingsBackground, () -> { closeSimplePreviewEditor(true); return true; });
            if (motion != null) preparePreviewSettingsBack(motion);
            return motion;
        }
        if (appearanceAssetsEditor != null) {
            AppearanceAssetsEditor editor = appearanceAssetsEditor;
            if (editor.closing) return null;
            OriGramSheetMotion.BackMotion motion = OriGramPreviewTransition.beginBack(editor.panel, previewSettingsBackground, () -> {
                closeAppearanceAssets(true);
                return true;
            });
            if (motion != null) {
                PreviewSettingsBackground background = previewSettingsBackground;
                if (background != null) background.prepareBack(motion, background::restore, () -> {
                    if (appearanceAssetsEditor == editor && !editor.closing && !background.isAnimating()) background.detach();
                });
            }
            return motion;
        }
        if (messageMenuEditor != null) {
            if (messageMenuEditorClosing) return null;
            OriGramSheetMotion.BackMotion motion = messageMenuEditor.createSettingsBackMotion(previewSettingsBackground);
            if (motion != null) {
                syncMessageMenuPreview(messageMenuEditor);
                preparePreviewSettingsBack(motion);
            }
            return motion;
        }
        if (chatListEditor != null) {
            if (chatListEditorClosing) return null;
            OriGramSheetMotion.BackMotion motion = chatListEditor.createOriGramBackMotion(previewSettingsBackground, () -> closeChatListEditor(true));
            if (motion != null) preparePreviewSettingsBack(motion);
            return motion;
        }
        if (chatAppearanceEditor != null) {
            ChatAppearanceEditor editor = chatAppearanceEditor;
            if (editor.closing || editor.resetMode || editor.resetMenuOverlay.isOpen()
                    || simpleActionBar != null && simpleActionBar.hasBackAction()) return null;
            OriGramSheetMotion.BackMotion motion = OriGramPreviewTransition.beginBack(editor.panel, previewSettingsBackground, () -> {
                        closeChatAppearance(true);
                        return true;
                    });
            if (motion != null) {
                PreviewSettingsBackground background = previewSettingsBackground;
                if (background != null) {
                    background.prepareBack(motion, () -> restoreChatAppearanceBackground(editor), () -> {
                        if (chatAppearanceEditor == editor && !editor.closing && editor.editorBackground.getAlpha() == 255
                                && (simpleActionBar == null || !simpleActionBar.isSearchFieldVisible())) {
                            background.detach();
                        }
                    });
                }
            }
            return motion;
        }
        return super.createOriGramBackMotion();
    }

    private void preparePreviewSettingsBack(OriGramSheetMotion.BackMotion motion) {
        PreviewSettingsBackground background = previewSettingsBackground;
        if (background == null) return;
        background.prepareBack(motion, background::restore, () -> {
            if (previewSettingsBackground == background && !background.isAnimating()
                    && !chatListEditorClosing && !messageMenuEditorClosing && (simplePreviewEditor == null || !simplePreviewEditor.closing)) background.detach();
        });
    }

    @Override
    public boolean onBackPressed(boolean invoked) {
        // The shared dropdown overlay is above every inline preview editor.
        // Consume Back before any editor can close, including predictive probes.
        if (closeOpenMenuOverlay(invoked)) return false;
        if (simplePreviewEditor != null) {
            if (simplePreviewEditor.handleBack(invoked)) return false;
            if (invoked) closeSimplePreviewEditor(true);
            return false;
        }
        if (appearanceAssetsEditor != null) {
            if (invoked) closeAppearanceAssets(true);
            return false;
        }
        if (messageMenuEditor != null) {
            if (invoked && !messageMenuEditorClosing) messageMenuEditor.onBackPressed();
            return false;
        }
        if (chatListEditor != null) {
            if (chatListEditor.handleBackOverlay(invoked)) return false;
            if (invoked) closeChatListEditor(true);
            return false;
        }
        if (chatAppearanceEditor != null) {
            if (chatAppearanceEditor.resetMenuOverlay.isOpen()) {
                if (invoked) chatAppearanceEditor.resetMenuOverlay.close(true);
                return false;
            }
            if (invoked) {
                if (simpleActionBar != null && simpleActionBar.isSearchFieldVisible()) simpleActionBar.closeSearchField();
                else if (chatAppearanceEditor.resetMode) chatAppearanceEditor.setResetMode(false);
                else closeChatAppearance(true);
            }
            return false;
        }
        return super.onBackPressed(invoked);
    }

    @Override
    public boolean isSwipeBackEnabled(MotionEvent event) {
        return simplePreviewEditor == null && appearanceAssetsEditor == null && chatAppearanceEditor == null && chatListEditor == null && messageMenuEditor == null && super.isSwipeBackEnabled(event);
    }

    @Override
    public void onInsets(int left, int top, int right, int bottom) {
        super.onInsets(left, top, right, bottom);
        if (appearanceAssetsEditor != null) appearanceAssetsEditor.updateInsets();
        if (chatAppearanceEditor != null) chatAppearanceEditor.updateInsets();
        updateChatListEditorInsets();
        updateMessageMenuEditorInsets();
        updateSimplePreviewEditorInsets();
    }

    private class ChatAppearanceEditor extends OriGramPreviewLayout.Host {
        final ChatAppearancePreview preview;
        final LinearLayout messagePreviewContent, headerPreviewContent, composerPreviewContent;
        final org.telegram.ui.Components.OriGramComposerPreview composerPreview;
        OriGramDropdown messageMenuSetting, headerMenuSetting;
        final OriGramDropdown[] gestureSettings = new OriGramDropdown[3];
        final org.telegram.ui.Components.ChatAvatarContainer userHeaderPreview, channelHeaderPreview;
        final HeaderGestureSample userHeaderGesture, channelHeaderGesture;
        private CharSequence previewUserSubtitle, previewChannelSubtitle;
        final java.util.LinkedHashMap<MessageOption, OriGramToggleButton> chatUiControls = new java.util.LinkedHashMap<>();
        private org.telegram.ui.Components.OriGramCapsuleSlider composerTextSize;
        private OriGramSettingsCapsules.Dependency headerRecentDependency, headerDownDependency;
        final int sampleSeenTime = Math.max(1, org.telegram.tgnet.ConnectionsManager.getInstance(currentAccount).getCurrentTime() - 7 * 60 - 23);
        final FrameLayout previewArea;
        final ScrollView previewViewport;
        final LinearLayout panel;
        final ScrollView settingsScroll;
        final OriGramPreviewEditor.TabStrip tabs;
        private final OriGramPreviewEditor.HeaderTabScroll headerTabs;
        private static final int HEADER_TAB = 4, COMPOSER_TAB = 5, TAB_COUNT = 6;
        final int sourceRow;
        final boolean standaloneChatUi;
        final LinearLayout[] pages = new LinearLayout[TAB_COUNT];
        final ImageView[] tabLabels = new ImageView[TAB_COUNT];
        final int[] tabTitles = {R.string.OriGramChatTabAppearance, R.string.OriGramChatTabWallpapers, R.string.OriGramChatTabColors, R.string.OriGramChatTabActions};
        final OriGramPreviewEditor.TitleView panelTitle;
        final OriGramPreviewEditor.ResetButton resetButton;
        final OriGramPreviewEditor.ResetMenu resetMenuOverlay = new OriGramPreviewEditor.ResetMenu();
        final ImageView wallpaperSearchButton;
        final FrameLayout editorContent;
        final FrameLayout wallpaperHost;
        WallpapersListActivity wallpaperBrowser;
        int selectedTab;
        int pendingTab = -1;
        OriGramControlMorph.Motion bodyMorph;
        ValueAnimator bodyAnimator;
        int bodyGeneration;
        final OriGramPreviewEditor.TitleMotion titleMotion = new OriGramPreviewEditor.TitleMotion();
        boolean resetMode;
        final int[] savedScrollY = new int[TAB_COUNT];
        final int[] savedPreviewScrollY = new int[3];
        private androidx.core.view.OneShotPreDrawListener settingsScrollRestore, bodyStart;
        private int settingsRestoreTab = -1;
        private androidx.core.view.OneShotPreDrawListener previewScrollRestore;
        private int previewRestoreSection = -1;
        private boolean stickerNotificationPending;
        ValueAnimator tabColorAnimator;
        final float[] tabFill = new float[]{1f, 0f, 0f, 0f, 0f, 0f};
        final FrameLayout colorsHost;
        PeerColorActivity nameColorEditor;
        ReactionsDoubleTapManageActivity quickReactionEditor;
        View quickReactionCell;
        final TextSizeCell fontSize;
        final BubbleRadiusCell bubbleRadius;
        final OriGramToggleButton plainMessageStyle;
        final org.telegram.ui.Components.OriGramCapsuleSlider stickerSize, stickerRadius;
        // All message samples share the native chat preview and its wallpaper.
        private boolean lastMediaPreviewReveal = MessageOption.REVEAL_MEDIA_SPOILERS.enabled();
        private boolean lastMediaPreviewSize = MessageOption.SHOW_MEDIA_SIZE.enabled();

        private void beginMediaSpoilerTransition() {
            if (standaloneChatUi || closing || selectedTab != 0 || bodyMorph != null) return;
            ChatAppearancePreview visible = preview;
            Rect affected = new Rect();
            for (ChatMessageCell cell : visible.getCells()) {
                if (cell == null || cell.getMessageObject() == null) continue;
                TLRPC.MessageMedia media = MessageObject.getMedia(cell.getMessageObject().messageOwner);
                if (media != null && media.spoiler) {
                    affected.union(0, cell.getTop(), visible.getWidth(), cell.getBottom());
                }
            }
            if (!affected.isEmpty()) visible.beginGeometryTransition(affected);
        }

        private void refreshMediaPreview() {
            boolean reveal = MessageOption.REVEAL_MEDIA_SPOILERS.enabled();
            boolean size = MessageOption.SHOW_MEDIA_SIZE.enabled();
            boolean revealChanged = reveal != lastMediaPreviewReveal;
            boolean sizeChanged = size != lastMediaPreviewSize;
            lastMediaPreviewReveal = reveal;
            lastMediaPreviewSize = size;
            if (sizeChanged) {
                for (ChatAppearancePreview sample : new ChatAppearancePreview[]{preview}) {
                    if (sample == null) continue;
                    if (!revealChanged) sample.finishGeometryTransition();
                    for (ChatMessageCell cell : sample.getCells()) {
                        if (cell != null && cell.getMessageObject() != null
                                && cell.getMessageObject().type == MessageObject.TYPE_PHOTO) {
                            cell.setOriGramMediaSizePreviewEnabled(size, !closing && !revealChanged);
                        }
                    }
                }
            }
            // refreshAppearance owns message layout updates, including spoilers.
        }

        private final Runnable notifyStickerChange = () -> {
            stickerNotificationPending = false;
            notifyEditedIconChanged();
        };

        private void flushStickerNotification() {
            AndroidUtilities.cancelRunOnUIThread(notifyStickerChange);
            if (stickerNotificationPending) notifyStickerChange.run();
        }

        private void beginStickerSettingTransition(boolean size) {
            if (preview == null || closing || selectedTab != 0 || bodyMorph != null) return;
            org.telegram.ui.Components.OriGramCapsuleSlider slider = size ? stickerSize : stickerRadius;
            if (slider == null || slider.isDragging()) {
                preview.finishGeometryTransition();
                return;
            }
            Rect affected = new Rect();
            for (ChatMessageCell cell : preview.getCells()) {
                if (cell == null || cell.getMessageObject() == null) continue;
                int type = cell.getMessageObject().type;
                if (type == MessageObject.TYPE_STICKER || type == MessageObject.TYPE_ANIMATED_STICKER) {
                    affected.union(0, cell.getTop(), preview.getWidth(),
                            size ? preview.getHeight() : cell.getBottom());
                }
            }
            if (!affected.isEmpty()) preview.beginGeometryTransition(affected);
        }

        private void onStickerSettingChanged() {
            if (preview != null) preview.refreshAppearance();
            AndroidUtilities.cancelRunOnUIThread(notifyStickerChange);
            stickerNotificationPending = true;
            AndroidUtilities.runOnUIThread(notifyStickerChange, 120);
        }
        private void beginMessageMetadataTransition(MessageOption option) {
            if (!standaloneChatUi && !closing && selectedTab == 0 && bodyMorph == null) {
                preview.beginMetadataTransition(option);
            }
        }

        final org.telegram.ui.Components.OriGramToggleButton tails, forwardDate, largeReactionEffects, revealTextSpoilers, revealMediaSpoilers, showMediaSize, reverseHistory, inlineCurrency, inlineUnits, inlineMath, inlineTimeZones;
        private OriGramToggleButton optionSwitch(Context context, CharSequence label, MessageOption option, int icon,
                                                 Runnable beforeChange, Runnable afterChange) {
            OriGramToggleButton button = new OriGramToggleButton(context, getResourceProvider(), label);
            button.setLabelIcon(icon);
            button.setChecked(option.enabled());
            button.setOnClickListener(v -> {
                if (beforeChange != null) beforeChange.run();
                option.set(!option.enabled());
                button.setChecked(option.enabled());
                afterChange.run();
            });
            return button;
        }

        private org.telegram.ui.Components.OriGramToggleButton appearanceSwitch(Context context, MessageOption option, int icon) {
            return optionSwitch(context, ogText(option.key), option, icon, () -> {
                if (option == MessageOption.NO_TAILS || option == MessageOption.FORWARD_DATE
                        || option == MessageOption.REVEAL_TEXT_SPOILERS || option == MessageOption.EDITED_ICON) {
                    beginMessageMetadataTransition(option);
                } else if (option == MessageOption.EXACT_COUNTS || option == MessageOption.REVERSE_MESSAGE_HISTORY) {
                    beginMessageMetadataTransition(null);
                } else if (option == MessageOption.REVEAL_MEDIA_SPOILERS) {
                    beginMediaSpoilerTransition();
                }
            }, () -> {
                refreshChatAppearancePreview();
                if (option == MessageOption.REVEAL_TEXT_SPOILERS || option == MessageOption.REVEAL_MEDIA_SPOILERS
                        || option == MessageOption.SHOW_MEDIA_SIZE || option == MessageOption.EDITED_ICON
                        || option == MessageOption.EXACT_COUNTS) {
                    if (option == MessageOption.EXACT_COUNTS)
                        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.dialogsNeedReload, true);
                    notifyEditedIconChanged();
                }
            });
        }
        final org.telegram.ui.Components.OriGramSecondsControl seconds;
        final org.telegram.ui.Components.OriGramToggleButton editedIcon;
        final org.telegram.ui.Components.OriGramToggleButton postForwards, postReactions, postMultipleTypes, postPaid;
        final OriGramSettingsCapsules.Dependency postReactionDependency;

        private void beginPostCounterTransition(int mask, boolean reset) {
            if (preview == null || closing || selectedTab != 0 || bodyMorph != null) return;
            int current = preview.postCounterOptions();
            preview.beginPostCounterTransition(reset ? current & ~mask : current ^ mask);
        }

        private org.telegram.ui.Components.OriGramToggleButton postSwitch(Context context, int label, MessageOption option, int icon) {
            return optionSwitch(context, getString(label), option, icon, () -> {
                int mask = option == MessageOption.POST_FORWARD_COUNT ? ChatAppearancePreview.POST_FORWARDS
                        : option == MessageOption.POST_REACTION_TOTAL ? ChatAppearancePreview.POST_TOTAL
                        : option == MessageOption.POST_REACTION_PAID ? ChatAppearancePreview.POST_PAID
                        : ChatAppearancePreview.POST_MULTIPLE;
                beginPostCounterTransition(mask, false);
            }, () -> {
                if (option == MessageOption.POST_REACTION_TOTAL) {
                    postReactionDependency.setExpanded(option.enabled(), true);
                }
                refreshChatAppearancePreview();
                notifyEditedIconChanged();
            });
        }
        final ColorDrawable editorBackground = new ColorDrawable();
        final GradientDrawable panelBackground = new GradientDrawable();
        final GradientDrawable previewBackground = new GradientDrawable();
        boolean closing;
        int maxSettingsHeight;
        int availablePanelHeight;
        int minimumPanelHeight;

        private int clampPanelHeight(int height) {
            return Math.max(minimumPanelHeight, Math.min(availablePanelHeight, height));
        }

        @Override protected void onDetachedFromWindow() {
            flushStickerNotification();
            cancelPreviewScrollRestore();
            if (closing) destroyQuickReactionEditor();
            resetMenuOverlay.dispose();
            cancelTabTransition();
            if (tabColorAnimator != null) {
                tabColorAnimator.cancel();
                tabColorAnimator = null;
            }
            super.onDetachedFromWindow();
        }

        ChatAppearanceEditor(Context context, int initialTab, int sourceRow) {
            super(context);
            this.sourceRow = sourceRow;
            standaloneChatUi = initialTab == HEADER_TAB || initialTab == COMPOSER_TAB;
            setOrientation(VERTICAL);
            setClickable(true);
            setClipChildren(false);
            setClipToPadding(false);

            previewArea = new FrameLayout(context);
            previewArea.setOnClickListener(v -> closeChatAppearance(true));
            addView(previewArea, new LinearLayout.LayoutParams(-1, 0, 1f));

            previewViewport = new ScrollView(context) {
                @Override public boolean dispatchTouchEvent(MotionEvent event) {
                    if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                        if (preview != null) preview.finishGeometryTransition();
                    }
                    return super.dispatchTouchEvent(event);
                }
            };
            previewViewport.setFillViewport(true);
            previewViewport.setVerticalScrollBarEnabled(false);
            previewViewport.setOverScrollMode(View.OVER_SCROLL_NEVER);
            previewViewport.setClipToOutline(true);
            previewBackground.setCornerRadius(dp(16));
            previewViewport.setBackground(previewBackground);
            previewViewport.setClickable(true);
            // Standalone header/composer editors must not allocate hidden message
            // trees or initialize unrelated native preview components.
            preview = standaloneChatUi ? null : new ChatAppearancePreview(context);
            messagePreviewContent = new LinearLayout(context);
            messagePreviewContent.setOrientation(VERTICAL);
            if (preview != null) {
                preview.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
                messagePreviewContent.addView(preview, LayoutHelper.createLinear(-1, -2));
                previewViewport.addView(messagePreviewContent, new ScrollView.LayoutParams(-1, -2));
            }
            headerPreviewContent = new LinearLayout(context);
            headerPreviewContent.setOrientation(VERTICAL);
            composerPreviewContent = new LinearLayout(context);
            composerPreviewContent.setOrientation(VERTICAL);
            if (initialTab == HEADER_TAB) {
                userHeaderPreview = previewHeader(context, "OriGram", 0);
                channelHeaderPreview = previewHeader(context, "OriGram News", 1);
                userHeaderGesture = new HeaderGestureSample(context, userHeaderPreview, "OriGram", 0);
                channelHeaderGesture = new HeaderGestureSample(context, channelHeaderPreview, "OriGram News", 1);
                headerPreviewContent.addView(userHeaderGesture, LayoutHelper.createLinear(-1, 56));
                headerPreviewContent.addView(channelHeaderGesture, LayoutHelper.createLinear(-1, 56));
            } else {
                userHeaderPreview = channelHeaderPreview = null;
                userHeaderGesture = channelHeaderGesture = null;
            }
            composerPreview = initialTab == COMPOSER_TAB
                    ? new org.telegram.ui.Components.OriGramComposerPreview(context, getResourceProvider()) : null;
            if (composerPreview != null) composerPreviewContent.addView(composerPreview, LayoutHelper.createLinear(-1,
                    162 + org.telegram.ui.Components.OriGramComposerPreview.DRAFT_PREVIEW_HEIGHT_DP));
            previewArea.addView(previewViewport, LayoutHelper.createFrame(-1, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL,
                    OriGramPreviewLayout.PREVIEW_SIDE_DP, OriGramPreviewLayout.PREVIEW_TOP_DP,
                    OriGramPreviewLayout.PREVIEW_SIDE_DP, OriGramPreviewLayout.PREVIEW_BOTTOM_DP));

            panel = new OriGramPreviewEditor.Panel(context, () -> closeChatAppearance(true),
                    () -> closing);
            panel.setOrientation(VERTICAL);
            panel.setClickable(true);
            OriGramPreviewLayout.updatePanelSurface(panelBackground, getResourceProvider());
            panel.setBackground(panelBackground);
            addView(panel, new LinearLayout.LayoutParams(-1, -2));

            View handle = new View(context) {
                final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
                @Override
                protected void onDraw(Canvas canvas) {
                    OriGramSheetMotion.drawPanelHandle(canvas, paint, (View) getParent(), getWidth() / 2f, dp(5),
                            Theme.getColor(Theme.key_dialogTextGray2, getResourceProvider()),
                            Theme.getColor(Theme.key_featuredStickers_addButton, getResourceProvider()));
                }
            };
            handle.setContentDescription(getString(R.string.Close));
            handle.setClickable(true);
            handle.setOnClickListener(v -> {});
            handle.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            handle.setAccessibilityDelegate(new View.AccessibilityDelegate() {
                @Override
                public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                    super.onInitializeAccessibilityNodeInfo(host, info);
                    info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_DISMISS);
                }
                @Override
                public boolean performAccessibilityAction(View host, int action, Bundle args) {
                    if (action == AccessibilityNodeInfo.AccessibilityAction.ACTION_DISMISS.getId()) {
                        closeChatAppearance(true);
                        return true;
                    }
                    return super.performAccessibilityAction(host, action, args);
                }
            });
            panel.addView(handle, LayoutHelper.createLinear(-1, 12));
            FrameLayout panelHeader = new FrameLayout(context);
            panelTitle = new OriGramPreviewEditor.TitleView(context);
            panelTitle.setText(tabTitle(initialTab));
            panelTitle.setTextSize(20);
            panelTitle.setTypeface(AndroidUtilities.bold());
            panelTitle.setGravity(Gravity.CENTER);
            panelTitle.setSingleLine(true);
            panelTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
            panelTitle.setCapsuleStyle(getResourceProvider());
            panelHeader.addView(panelTitle, LayoutHelper.createFrame(-1, 40, Gravity.CENTER, 52, 0, 52, 0));
            resetButton = new OriGramPreviewEditor.ResetButton(context, getResourceProvider());
            resetButton.setOnClickListener(v -> showChatAppearanceReset());
            resetButton.setVisibility(View.GONE);
            wallpaperSearchButton = panelIcon(context, R.drawable.outline_header_search, getString(R.string.Search));
            wallpaperSearchButton.setVisibility(INVISIBLE);
            wallpaperSearchButton.setAlpha(0f);
            wallpaperSearchButton.setScaleX(.95f);
            wallpaperSearchButton.setScaleY(.95f);
            wallpaperSearchButton.setEnabled(false);
            wallpaperSearchButton.setOnClickListener(v -> {
                if (selectedTab != 1 || pendingTab >= 0 || bodyMorph != null || closing || simpleActionBar == null) return;
                simpleActionBar.setVisibility(View.VISIBLE);
                if (!simpleActionBar.openSearchField(true, true)) updateHeaderVisibility();
            });
            OriGramPreviewEditor.styleHeaderCapsule(wallpaperSearchButton, getResourceProvider());
            panelHeader.addView(wallpaperSearchButton, LayoutHelper.createFrame(40, 40, Gravity.RIGHT | Gravity.CENTER_VERTICAL));
            panel.addView(panelHeader, LayoutHelper.createLinear(-1, editorHeaderHeight(), 12, 0, 12, 0));

            tabs = new OriGramPreviewEditor.TabStrip(context,
                    () -> OriGramSettingsCapsules.controlSurfaceColor(getResourceProvider()));
            tabs.setTabGestures(this::selectEditorTab);
            tabs.setOrientation(HORIZONTAL);
            tabs.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            tabs.setClipToOutline(true);
            tabs.setPadding(dp(3), dp(3), dp(3), dp(3));
            int[] tabIcons = {R.drawable.msg_edit, R.drawable.msg_background, R.drawable.msg_colors, R.drawable.input_smile, R.drawable.msg_contacts, R.drawable.origram_control_text};
            for (int i = 0; i < tabLabels.length; i++) {
                final int index = i;
                ImageView label = panelIcon(context, tabIcons[i], tabTitle(i));
                LinearLayout tab = OriGramPreviewEditor.headerTab(label, tabTitle(i), () -> selectEditorTab(index));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -1, 1f);
                if (i > 0) lp.leftMargin = dp(2);
                tabs.addView(tab, lp);
                if (i >= HEADER_TAB) tab.setVisibility(GONE);
                tabLabels[i] = label;
            }
            headerTabs = new OriGramPreviewEditor.HeaderTabScroll(tabs, getResourceProvider());
            panelHeader.addView(headerTabs, 0, LayoutHelper.createFrame(-1, OriGramPreviewEditor.HEADER_TAB_HEIGHT, Gravity.CENTER_VERTICAL, 0, 0, 0, 0));
            headerTabs.setVisibility(standaloneChatUi ? GONE : VISIBLE);
            panelTitle.setVisibility(standaloneChatUi ? VISIBLE : GONE);
            if (standaloneChatUi) tabs.setVisibility(GONE);
            editorContent = new FrameLayout(context) {
                @Override protected void dispatchDraw(Canvas canvas) {
                    if (bodyMorph == null) {
                        super.dispatchDraw(canvas);
                        return;
                    }
                    int save = canvas.save();
                    canvas.clipRect(0, 0, getWidth(), getHeight());
                    bodyMorph.draw(canvas);
                    canvas.restoreToCount(save);
                }
                @Override public boolean dispatchTouchEvent(MotionEvent event) {
                    if (bodyMorph != null && event.getActionMasked() != MotionEvent.ACTION_CANCEL) return true;
                    return super.dispatchTouchEvent(event);
                }
            };
            editorContent.setClipChildren(true);
            editorContent.setClipToPadding(true);
            panel.addView(editorContent, new LinearLayout.LayoutParams(-1, 0, 1f));
            ((OriGramPreviewEditor.Panel) panel).setBodyTabGestures(editorContent, tabs,
                    () -> selectedTab, this::selectEditorTab,
                    () -> !standaloneChatUi && !closing && !resetMode && pendingTab < 0 && bodyMorph == null
                            && !resetMenuOverlay.isOpen() && !simpleActionBar.isSearchFieldVisible(),
                    view -> view.getClass().getSimpleName().contains("ColorPicker")
                            || view.getClass().getSimpleName().contains("SeekBar")
                            || view.getClass().getSimpleName().contains("Slider"));

            settingsScroll = new OriGramSheetMotion.AnimatedScrollView(context) {
                float resetX, resetY;
                boolean resetMoved;
                int resetTarget = -1;
                @Override public boolean dispatchTouchEvent(MotionEvent event) {
                    if (pendingTab >= 0 && event.getActionMasked() != MotionEvent.ACTION_CANCEL) return true;
                    if (!resetMode || selectedTab != 0 && selectedTab != 3 && !isChatUiTab(selectedTab)) return super.dispatchTouchEvent(event);
                    switch (event.getActionMasked()) {
                        case MotionEvent.ACTION_DOWN:
                            resetX = event.getRawX();
                            resetY = event.getRawY();
                            resetMoved = false;
                            resetTarget = findResetControl(resetX, resetY);
                            break;
                        case MotionEvent.ACTION_MOVE:
                            if (Math.hypot(event.getRawX() - resetX, event.getRawY() - resetY)
                                    > ViewConfiguration.get(getContext()).getScaledTouchSlop()) resetMoved = true;
                            break;
                        case MotionEvent.ACTION_UP:
                            if (!resetMoved && resetTarget >= 0 && resetTarget == findResetControl(event.getRawX(), event.getRawY())) {
                                int target = resetTarget;
                                resetTarget = -1;
                                MotionEvent cancel = MotionEvent.obtain(event);
                                cancel.setAction(MotionEvent.ACTION_CANCEL);
                                super.onTouchEvent(cancel);
                                cancel.recycle();
                                resetChatControl(target);
                                return true;
                            }
                            resetTarget = -1;
                            break;
                        case MotionEvent.ACTION_CANCEL:
                        case MotionEvent.ACTION_POINTER_DOWN:
                            resetTarget = -1;
                            break;
                    }
                    super.onTouchEvent(event);
                    return true;
                }
                @Override
                protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                    int available = MeasureSpec.getSize(heightMeasureSpec);
                    int limit = maxSettingsHeight;
                    if (MeasureSpec.getMode(heightMeasureSpec) != MeasureSpec.UNSPECIFIED) {
                        limit = Math.min(available, limit);
                    }
                    super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(Math.max(0, limit), MeasureSpec.AT_MOST));
                }
            };
            ((OriGramPreviewEditor.Panel) panel).setResetHold((x, y) -> {
                if (!OriGramPreviewEditor.resetHit(settingsScroll, x, y)) return null;
                View[] controls = resetControls();
                for (int i = 0; i < controls.length; i++) {
                    if (!OriGramPreviewEditor.resetHit(controls[i], x, y)) continue;
                    final int index = i, tab = selectedTab;
                    return new OriGramPreviewEditor.ResetTarget(controls[i],
                            () -> { if (selectedTab == tab) resetChatControl(index); });
                }
                return null;
            }, target -> {
                if (getParent() instanceof FrameLayout)
                    resetMenuOverlay.showControl((FrameLayout) getParent(), target, getResourceProvider(),
                            () -> resetChatControl(-1), this::resetAllChatControls);
            }, () -> !closing && pendingTab < 0 && bodyMorph == null && !resetMenuOverlay.isOpen()
                    && (selectedTab == 0 || selectedTab == 3 || isChatUiTab(selectedTab))
                    && getParent() instanceof FrameLayout);
            settingsScroll.setVerticalScrollBarEnabled(false);
            settingsScroll.setFillViewport(false);
            settingsScroll.setClipToPadding(false);
            settingsScroll.setNestedScrollingEnabled(false);
            editorContent.addView(settingsScroll, LayoutHelper.createFrame(-1, -1));
            wallpaperHost = new FrameLayout(context);
            wallpaperHost.setVisibility(GONE);
            editorContent.addView(wallpaperHost, LayoutHelper.createFrame(-1, -1, Gravity.TOP, 12, 0, 12, 0));
            colorsHost = new FrameLayout(context);
            colorsHost.setVisibility(GONE);
            editorContent.addView(colorsHost, LayoutHelper.createFrame(-1, -1, Gravity.TOP, 12, 0, 12, 0));
            int headerOverlap = dp(editorHeaderHeight());
            ((OriGramPreviewEditor.Panel) panel).floatHeaderAboveBody(
                    panelHeader, editorContent, settingsScroll, headerOverlap);
            ((OriGramPreviewEditor.Panel) panel).installHeaderGlass(getResourceProvider());
            headerOverlap += dp(OriGramPreviewLayout.HANDLE_DP);
            // Embedded wallpaper and color pickers keep their original viewport.
            for (View embedded : new View[]{wallpaperHost, colorsHost}) {
                FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) embedded.getLayoutParams();
                lp.topMargin += headerOverlap;
                embedded.setLayoutParams(lp);
            }
            FrameLayout pageHost = new FrameLayout(context);
            pageHost.setPadding(dp(OriGramSettingsCapsules.SECTION_SIDE_DP), 0, dp(OriGramSettingsCapsules.SECTION_SIDE_DP), dp(OriGramSettingsCapsules.SECTION_GAP_DP));
            settingsScroll.addView(pageHost, new ScrollView.LayoutParams(-1, -2));
            for (int i = 0; i < pages.length; i++) {
                pages[i] = new LinearLayout(context);
                pages[i].setOrientation(VERTICAL);
                pages[i].setVisibility(i == 0 ? VISIBLE : GONE);
                pageHost.addView(pages[i], LayoutHelper.createFrame(-1, -2, Gravity.TOP));
            }
            LinearLayout content = pages[0];

            plainMessageStyle = new OriGramToggleButton(context, getResourceProvider(), getString(R.string.MessageStylePlain));
            plainMessageStyle.setText(logicLabel(getString(R.string.MessageStylePlain), getString(R.string.MessageStylePlainInfo)));
            plainMessageStyle.setMaxLines(5);
            plainMessageStyle.setLabelIcon(R.drawable.msg_message);
            plainMessageStyle.setChecked(SharedConfig.getMessageStyle() == SharedConfig.MESSAGE_STYLE_PLAIN);
            plainMessageStyle.setOnClickListener(v -> {
                int[] location = new int[2];
                v.getLocationInWindow(location);
                onMessageStyleSelected(SharedConfig.getMessageStyle() == SharedConfig.MESSAGE_STYLE_PLAIN
                        ? SharedConfig.MESSAGE_STYLE_BUBBLES : SharedConfig.MESSAGE_STYLE_PLAIN,
                        location[0] + v.getWidth() / 2f);
            });
            content.addView(plainMessageStyle, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 6));

            fontSize = new TextSizeCell(context);
            content.addView(fontSize, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 6));
            bubbleRadius = new BubbleRadiusCell(context);
            content.addView(bubbleRadius, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 6));

            stickerSize = new org.telegram.ui.Components.OriGramCapsuleSlider(context, getResourceProvider(), ogText("sticker_size"),
                    value -> value + "%", value -> {
                if (SharedConfig.oriGramStickerSize() != value) beginStickerSettingTransition(true);
                SharedConfig.setOriGramStickerSize(value);
                onStickerSettingChanged();
            }, true, true);
            stickerSize.setLabelIcon(R.drawable.ori_native_resize);
            stickerRadius = new org.telegram.ui.Components.OriGramCapsuleSlider(context, getResourceProvider(), ogText("sticker_radius"),
                    value -> Integer.toString(value), value -> {
                if (SharedConfig.oriGramStickerRadius() != value) beginStickerSettingTransition(false);
                SharedConfig.setOriGramStickerRadius(value);
                onStickerSettingChanged();
            }, true, true);
            stickerRadius.setLabelIcon(R.drawable.origram_control_roundness);
            content.addView(stickerSize, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 6));
            content.addView(stickerRadius, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 6));

            seconds = new org.telegram.ui.Components.OriGramSecondsControl(context, getResourceProvider(), SharedConfig.SECONDS_CHAT,
                    () -> beginMessageMetadataTransition(null), () -> {
                NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.dialogsNeedReload, true);
                updateSecondsButton();
                refreshChatAppearancePreview();
                for (int account = 0; account < UserConfig.MAX_ACCOUNT_COUNT; account++) {
                    if (UserConfig.getInstance(account).isClientActivated()) {
                        NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.updateInterfaces, MessagesController.UPDATE_MASK_ALL);
                    }
                }
            });
            content.addView(seconds, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 6));
            editedIcon = new org.telegram.ui.Components.OriGramToggleButton(context, getResourceProvider(), ogText(MessageOption.EDITED_ICON.key));
            editedIcon.setLabelIcon(R.drawable.msg_edit);
            editedIcon.setChecked(MessageOption.EDITED_ICON.enabled());
            editedIcon.setOnClickListener(v -> {
                beginMessageMetadataTransition(MessageOption.EDITED_ICON);
                MessageOption.EDITED_ICON.set(!MessageOption.EDITED_ICON.enabled());
                editedIcon.setChecked(MessageOption.EDITED_ICON.enabled());
                refreshChatAppearancePreview();
                notifyEditedIconChanged();
            });
            content.addView(editedIcon, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 6));
            tails = appearanceSwitch(context, MessageOption.NO_TAILS, R.drawable.msg_message);
            forwardDate = appearanceSwitch(context, MessageOption.FORWARD_DATE, R.drawable.msg_calendar);
            content.addView(tails, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 6));
            content.addView(forwardDate, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 6));
            largeReactionEffects = appearanceSwitch(context, MessageOption.LARGE_REACTION_EFFECTS, R.drawable.msg_reactions);
            content.addView(largeReactionEffects, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 6));
            revealTextSpoilers = appearanceSwitch(context, MessageOption.REVEAL_TEXT_SPOILERS, R.drawable.ori_settings_outline_spoiler_text);
            revealMediaSpoilers = appearanceSwitch(context, MessageOption.REVEAL_MEDIA_SPOILERS, R.drawable.ori_settings_outline_spoiler_media);
            content.addView(revealTextSpoilers, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 6));
            content.addView(revealMediaSpoilers, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 6));
            showMediaSize = appearanceSwitch(context, MessageOption.SHOW_MEDIA_SIZE, R.drawable.msg_sendfile);
            content.addView(showMediaSize, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 6));
            reverseHistory = appearanceSwitch(context, MessageOption.REVERSE_MESSAGE_HISTORY, R.drawable.origram_control_list);
            content.addView(reverseHistory, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 6));
            inlineCurrency = optionSwitch(context, getString(R.string.OriGramInlineCurrencySetting), MessageOption.INLINE_CURRENCY,
                    R.drawable.iv_math, null, () -> {
                refreshChatAppearancePreview();
                notifyEditedIconChanged();
            });
            content.addView(inlineCurrency, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 6));
            inlineUnits = optionSwitch(context, getString(R.string.OriGramInlineUnitsSetting), MessageOption.INLINE_UNITS,
                    R.drawable.ori_native_resize, null, () -> {
                refreshChatAppearancePreview();
                notifyEditedIconChanged();
            });
            content.addView(inlineUnits, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 6));
            inlineMath = optionSwitch(context, getString(R.string.OriGramInlineMathSetting), MessageOption.INLINE_MATH,
                    R.drawable.iv_math, null, () -> {
                refreshChatAppearancePreview();
                notifyEditedIconChanged();
            });
            content.addView(inlineMath, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 6));
            inlineTimeZones = optionSwitch(context, getString(R.string.OriGramInlineTimeZoneSetting), MessageOption.INLINE_TIME_ZONES,
                    R.drawable.msg_calendar, null, () -> {
                refreshChatAppearancePreview();
                notifyEditedIconChanged();
            });
            content.addView(inlineTimeZones, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 6));
            if (!standaloneChatUi) {
                quickReactionEditor = new ReactionsDoubleTapManageActivity();
                quickReactionEditor.setCurrentAccount(currentAccount);
                quickReactionEditor.setParentLayout(parentLayout);
                quickReactionCell = quickReactionEditor.createEmbeddedReactionCell(context, ThemeActivity.this);
                pages[3].addView(quickReactionCell, LayoutHelper.createLinear(-1, -2));
                OriGramSettingsCapsules.wrap(pages[3], getResourceProvider(), null, quickReactionCell);
            }
            messageMenuSetting = OriGramMessageMenuEditor.compactMenu(context, getResourceProvider(), false, getSimpleMenuOverlay());
            pages[3].addView(messageMenuSetting, LayoutHelper.createLinear(-1, -2));
            OriGramSettingsCapsules.wrap(pages[3], getResourceProvider(), null, messageMenuSetting);
            for (int gesture = 0; gesture < gestureSettings.length; gesture++) {
                gestureSettings[gesture] = OriGramMessageMenuEditor.compactGesture(context, getResourceProvider(), gesture, getSimpleMenuOverlay());
                pages[3].addView(gestureSettings[gesture], LayoutHelper.createLinear(-1, -2));
            }
            OriGramSettingsCapsules.wrap(pages[3], getResourceProvider(), null, gestureSettings);
            postForwards = postSwitch(context, R.string.OriGramPostForwardCount, MessageOption.POST_FORWARD_COUNT, R.drawable.msg_forward);
            postReactions = postSwitch(context, R.string.OriGramPostReactionTotal, MessageOption.POST_REACTION_TOTAL, R.drawable.msg_reactions);
            postMultipleTypes = postSwitch(context, R.string.OriGramPostReactionMultipleTypes, MessageOption.POST_REACTION_MULTIPLE_TYPES, R.drawable.msg_reactions);
            postPaid = postSwitch(context, R.string.OriGramPostReactionPaid, MessageOption.POST_REACTION_PAID, R.drawable.settings_stars);
            for (View control : new View[]{postForwards, postReactions, postMultipleTypes, postPaid}) {
                content.addView(control, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 6));
            }
            OriGramSettingsCapsules.wrap(content, getResourceProvider(),
                    OriGramSettingsCapsules.heading(context, getResourceProvider(), getString(R.string.MessagesSettings)),
                    plainMessageStyle, fontSize, bubbleRadius, tails, reverseHistory);
            OriGramSettingsCapsules.wrap(content, getResourceProvider(),
                    OriGramSettingsCapsules.heading(context, getResourceProvider(), getString(R.string.OriGramChatTabAppearance)),
                    seconds, editedIcon, forwardDate, largeReactionEffects);
            OriGramSettingsCapsules.wrap(content, getResourceProvider(),
                    OriGramSettingsCapsules.heading(context, getResourceProvider(), ogText("spoilers_section")),
                    revealTextSpoilers, revealMediaSpoilers, showMediaSize);
            OriGramSettingsCapsules.wrap(content, getResourceProvider(),
                    OriGramSettingsCapsules.heading(context, getResourceProvider(), getString(R.string.OriGramInlineActionsSettings)),
                    inlineCurrency, inlineUnits, inlineMath, inlineTimeZones);
            OriGramSettingsCapsules.wrap(content, getResourceProvider(),
                    OriGramSettingsCapsules.heading(context, getResourceProvider(), getString(R.string.StickersName)),
                    stickerSize, stickerRadius);
            OriGramSettingsCapsules.wrap(content, getResourceProvider(), null, postForwards);
            OriGramSettingsCapsules.Group reactionGroup = OriGramSettingsCapsules.wrap(content, getResourceProvider(),
                    OriGramSettingsCapsules.heading(context, getResourceProvider(), getString(R.string.NotificationReactions)),
                    postReactions, postMultipleTypes, postPaid);
            postReactionDependency = OriGramSettingsCapsules.dependentRows(reactionGroup, postReactions, postMultipleTypes, postPaid);
            postReactionDependency.setExpanded(postReactions.isChecked(), false);
            buildChatUiControls(context);
            if (standaloneChatUi) {
                pages[0].setVisibility(GONE);
                selectedTab = initialTab;
                pages[selectedTab].setVisibility(VISIBLE);
                java.util.Arrays.fill(tabFill, 0f);
                tabFill[selectedTab] = 1f;
                previewViewport.removeAllViews();
                previewViewport.addView(selectedTab == HEADER_TAB ? headerPreviewContent : composerPreviewContent,
                        new ScrollView.LayoutParams(-1, -2));
            }
            updateEditorColors();
        }

        private CharSequence tabTitle(int index) {
            if (index == HEADER_TAB) return ogText("chat_header_title");
            if (index == COMPOSER_TAB) return ogText("composer_settings_title");
            return getString(tabTitles[index]);
        }

        /** Gesture surface around the existing native header; no real chat is opened. */
        private class HeaderGestureSample extends FrameLayout {
            private final org.telegram.ui.Components.ChatAvatarContainer header;
            private final String baseTitle;
            private final int baseAvatar;
            private final FrameLayout movingContent;
            private final TextView unreadBadge;
            private final ImageView moreButton;
            private org.telegram.ui.ActionBar.ActionBarPopupWindow sampleMenu;
            private final java.util.List<Integer> sampleOrder = java.util.Arrays.asList(0, 1, 2, 3, 4);
            private final org.telegram.messenger.OriGramQuickSwipe.SampleVisits sampleVisits =
                    new org.telegram.messenger.OriGramQuickSwipe.SampleVisits(java.util.Arrays.asList(2, 4, 0, 3, 1));
            private boolean recentOrder = MessageOption.HEADER_SWIPE_RECENT.enabled();
            private final int[] sampleUnread = {4, 0, 0, 0, 7};
            private int sampleIndex = 2, renderedSampleIndex = 2;
            private float downX, downY;
            private boolean tracking, claimed, reversed, unreadOnly;
            private boolean horizontalEnabled, downEnabled, downSearch;
            private int claimedDirection;
            private boolean screenMode;
            private int screenTarget = -1, screenDirection;
            private VelocityTracker screenVelocity;
            private final org.telegram.ui.Components.OriGramHeaderSwipePreview[] screenPages =
                    new org.telegram.ui.Components.OriGramHeaderSwipePreview[5];
            private ValueAnimator settle;
            private final int slop;

            HeaderGestureSample(Context context, org.telegram.ui.Components.ChatAvatarContainer header,
                    String baseTitle, int baseAvatar) {
                super(context);
                this.header = header;
                this.baseTitle = baseTitle;
                this.baseAvatar = baseAvatar;
                slop = Math.max(dp(12), ViewConfiguration.get(context).getScaledTouchSlop());
                setClipChildren(true);
                setWillNotDraw(false);
                movingContent = new FrameLayout(context) {
                    @Override protected void dispatchDraw(Canvas canvas) {
                        if (screenMode && screenPages[renderedSampleIndex] != null) {
                            int save = canvas.save();
                            canvas.clipRect(0, dp(56), getWidth(), getHeight());
                            screenPages[renderedSampleIndex].draw(canvas, getWidth(), getHeight(), dp(56));
                            canvas.restoreToCount(save);
                        }
                        super.dispatchDraw(canvas);
                    }
                };
                addView(movingContent, LayoutHelper.createFrame(-1, -1));
                movingContent.addView(header, LayoutHelper.createFrame(-1, 56, Gravity.TOP | Gravity.LEFT, 0, 0, 76, 0));
                unreadBadge = new TextView(context);
                unreadBadge.setTextSize(12);
                unreadBadge.setTypeface(AndroidUtilities.bold());
                unreadBadge.setGravity(Gravity.CENTER);
                unreadBadge.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                movingContent.addView(unreadBadge, LayoutHelper.createFrame(24, 22, Gravity.RIGHT | Gravity.TOP, 0, 17, 44, 0));
                moreButton = new ImageView(context);
                moreButton.setImageResource(R.drawable.msg_actions);
                moreButton.setScaleType(ImageView.ScaleType.CENTER);
                moreButton.setColorFilter(getThemedColor(Theme.key_actionBarDefaultIcon));
                moreButton.setContentDescription(OriGramMessageMenuEditor.headerMenuLabel());
                moreButton.setOnClickListener(v -> {
                    if (sampleMenu != null) sampleMenu.dismiss();
                    sampleMenu = OriGramMessageMenuEditor.showHeaderSample(moreButton, getResourceProvider(),
                            baseAvatar == 1 ? OriGramMessageMenuEditor.OVERFLOW_CHANNEL : OriGramMessageMenuEditor.OVERFLOW_PRIVATE);
                });
                movingContent.addView(moreButton, LayoutHelper.createFrame(40, 56, Gravity.RIGHT | Gravity.TOP));
                updateUnreadBadge();
                setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
                refreshDescription();
            }

            private String sampleTitle() {
                return sampleTitle(sampleIndex);
            }

            private String sampleTitle(int index) {
                return index == 2 ? baseTitle : baseTitle + " " + (index + 1);
            }

            private boolean gestureOptionsChanged() {
                return horizontalEnabled != MessageOption.HEADER_SWIPE_HORIZONTAL.enabled()
                        || downEnabled != MessageOption.HEADER_SWIPE_DOWN.enabled()
                        || downSearch != MessageOption.HEADER_SWIPE_DOWN_SEARCH.enabled()
                        || reversed != MessageOption.HEADER_SWIPE_REVERSE.enabled()
                        || unreadOnly != MessageOption.HEADER_SWIPE_UNREAD.enabled()
                        || recentOrder != MessageOption.HEADER_SWIPE_RECENT.enabled()
                        || screenMode != (MessageOption.HEADER_SWIPE_HORIZONTAL.enabled() && MessageOption.HEADER_SWIPE_SCREEN.enabled());
            }

            private void refreshDescription() {
                setContentDescription(sampleTitle() + ". " + ogText("header_swipe_sample_unread") + " "
                        + sampleUnread[sampleIndex] + (MessageOption.HEADER_SWIPE_HORIZONTAL.enabled()
                        ? ". " + ogText("header_swipe_sample_hint") : "")
                        + (MessageOption.HEADER_SWIPE_DOWN.enabled()
                        ? ". " + ogText("header_swipe_sample_down_hint") : ""));
            }

            private void updateUnreadBadge() {
                final int count = sampleUnread[renderedSampleIndex];
                unreadBadge.setVisibility(count > 0 ? VISIBLE : INVISIBLE);
                unreadBadge.setText(String.valueOf(count));
            }

            void refreshThemeAndOptions() {
                setBackgroundColor(getThemedColor(Theme.key_actionBarDefault));
                movingContent.setBackgroundColor(getThemedColor(Theme.key_actionBarDefault));
                unreadBadge.setTextColor(getThemedColor(Theme.key_chats_unreadCounterText));
                unreadBadge.setBackground(Theme.createRoundRectDrawable(dp(11), getThemedColor(Theme.key_chats_unreadCounter)));
                if (tracking && gestureOptionsChanged()) {
                    releaseParent();
                    resetMotion();
                }
                boolean nextScreen = MessageOption.HEADER_SWIPE_HORIZONTAL.enabled() && MessageOption.HEADER_SWIPE_SCREEN.enabled();
                if (screenMode != nextScreen) {
                    releaseParent();
                    resetMotion();
                    screenMode = nextScreen;
                    ViewGroup.LayoutParams lp = getLayoutParams();
                    if (lp != null) {
                        lp.height = dp(screenMode ? 168 : 56);
                        setLayoutParams(lp);
                    }
                }
                if (screenMode) {
                    for (int i = 0; i < screenPages.length; i++) {
                        screenPages[i] = new org.telegram.ui.Components.OriGramHeaderSwipePreview(sampleTitle(i), "",
                                ogText("header_swipe_demo_message_" + (i + 1)), i % 2 == 0);
                    }
                    invalidate();
                    movingContent.invalidate();
                }
                boolean nextRecent = MessageOption.HEADER_SWIPE_RECENT.enabled();
                if (nextRecent != recentOrder || !MessageOption.HEADER_SWIPE_HORIZONTAL.enabled()) {
                    sampleVisits.resetSequence();
                    recentOrder = nextRecent;
                }
                refreshDescription();
            }

            private void applySample() {
                if (renderedSampleIndex == sampleIndex) return;
                renderedSampleIndex = sampleIndex;
                header.setTitle(sampleTitle());
                header.getAvatarImageView().setImageBitmap(org.telegram.ui.Components.OriGramPreviewAvatars.bitmap(
                        getContext(), org.telegram.ui.Components.OriGramPreviewAvatars.forSample(baseAvatar + sampleIndex - 2)));
                updateUnreadBadge();
                movingContent.invalidate();
                refreshDescription();
            }

            @Override protected void onDraw(Canvas canvas) {
                super.onDraw(canvas);
                if (!screenMode || screenTarget < 0 || screenPages[screenTarget] == null) return;
                int save = canvas.save();
                canvas.translate(movingContent.getTranslationX() + screenDirection * getWidth(), 0);
                screenPages[screenTarget].draw(canvas, getWidth(), getHeight(), dp(56));
                canvas.restoreToCount(save);
            }

            private int neighborSample(int physical) {
                int direction = org.telegram.messenger.OriGramQuickSwipe.neighborDirection(physical, reversed);
                java.util.function.Predicate<Integer> eligible = index ->
                        org.telegram.messenger.OriGramQuickSwipe.matchesUnread(unreadOnly, sampleUnread[index], 0, false);
                Integer next = recentOrder ? sampleVisits.neighbor(sampleIndex, eligible, direction)
                        : org.telegram.messenger.OriGramQuickSwipe.neighbor(sampleOrder,
                                index -> index == sampleIndex, eligible, direction);
                return next == null ? -1 : next;
            }

            private void releaseParent() {
                if ((tracking || claimed) && getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
                tracking = claimed = false;
                claimedDirection = org.telegram.messenger.OriGramQuickSwipe.WAIT;
                if (screenVelocity != null) {
                    screenVelocity.recycle();
                    screenVelocity = null;
                }
            }

            private void resetMotion() {
                if (settle != null) {
                    ValueAnimator old = settle;
                    settle = null;
                    old.cancel();
                    applySample();
                }
                movingContent.setTranslationX(0f);
                movingContent.setTranslationY(0f);
                movingContent.setAlpha(1f);
                screenTarget = -1;
                invalidate();
            }

            private void finishScreenSwipe(boolean commit, float vx) {
                final float offset = movingContent.getTranslationX();
                final int target = commit ? screenTarget : sampleIndex;
                if (commit) {
                    sampleIndex = target;
                    sampleVisits.visit(target, !recentOrder);
                }
                if (offset == 0f && !commit || Build.VERSION.SDK_INT >= 26 && !ValueAnimator.areAnimatorsEnabled()
                        || !MessagesController.getGlobalMainSettings().getBoolean("view_animations", true)) {
                    applySample();
                    resetMotion();
                    return;
                }
                final float end = commit ? -screenDirection * getWidth() : 0f;
                ValueAnimator animation = ValueAnimator.ofFloat(offset, end);
                settle = animation;
                animation.setDuration(commit ? org.telegram.messenger.OriGramQuickSwipe.screenSettleDuration(
                        getWidth(), offset, Math.max(0f, -screenDirection * vx)) : 190);
                animation.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
                animation.addUpdateListener(a -> {
                    if (settle != a) return;
                    movingContent.setTranslationX((Float) a.getAnimatedValue());
                    invalidate();
                });
                animation.addListener(new AnimatorListenerAdapter() {
                    @Override public void onAnimationEnd(Animator animator) {
                        if (settle != animation) return;
                        settle = null;
                        applySample();
                        resetMotion();
                    }
                });
                animation.start();
            }

            private void finishSwipe(int target, int physicalDirection) {
                final float offset = movingContent.getTranslationX();
                final boolean changed = target != sampleIndex;
                sampleIndex = target;
                if (changed) sampleVisits.visit(target, !recentOrder);
                if (!changed && offset == 0f) return;
                if (Build.VERSION.SDK_INT >= 26 && !ValueAnimator.areAnimatorsEnabled()
                        || !MessagesController.getGlobalMainSettings().getBoolean("view_animations", true)) {
                    applySample();
                    resetMotion();
                    return;
                }
                final float edge = -physicalDirection * dp(36);
                ValueAnimator animation = ValueAnimator.ofFloat(0f, 1f);
                settle = animation;
                animation.setDuration(changed ? 220 : 160);
                animation.setInterpolator(new android.view.animation.LinearInterpolator());
                animation.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                    private boolean swapped;
                    @Override public void onAnimationUpdate(ValueAnimator a) {
                        float t = (float) a.getAnimatedValue();
                        if (!changed) {
                            movingContent.setTranslationX(offset * (1f - t));
                        } else if (t < .5f) {
                            movingContent.setTranslationX(offset + (edge - offset) * t * 2f);
                            movingContent.setAlpha(1f - t * 2f);
                        } else {
                            if (!swapped) {
                                swapped = true;
                                applySample();
                            }
                            float fraction = (t - .5f) * 2f;
                            movingContent.setTranslationX(-edge * (1f - fraction));
                            movingContent.setAlpha(fraction);
                        }
                    }
                });
                animation.addListener(new AnimatorListenerAdapter() {
                    @Override public void onAnimationEnd(Animator animator) {
                        if (settle != animation) return;
                        settle = null;
                        applySample();
                        movingContent.setTranslationX(0f);
                        movingContent.setAlpha(1f);
                    }
                });
                animation.start();
            }

            private void showDownSample() {
                Activity activity = getParentActivity();
                if (activity == null || closing || !isAttachedToWindow() || !isShown()
                        || gestureOptionsChanged()) return;
                final boolean searchOnly = downSearch;
                ArrayList<org.telegram.ui.Components.OriGramQuickChatPanel.Entry> entries = new ArrayList<>();
                String[] messages = {ogText("header_swipe_demo_message_1"), ogText("header_swipe_demo_message_2"),
                        ogText("header_swipe_demo_message_3"), ogText("header_swipe_demo_message_4"), ogText("header_swipe_demo_message_5")};
                for (int i = 0; i < sampleUnread.length; i++) {
                    entries.add(new org.telegram.ui.Components.OriGramQuickChatPanel.Entry(i, null, null,
                            searchOnly ? messages[i] : sampleTitle(i), searchOnly ? 0 : sampleUnread[i],
                            false, sampleVisits.rank(i)));
                }
                final BottomSheet[] sheet = new BottomSheet[1];
                org.telegram.ui.Components.OriGramQuickChatPanel panel = new org.telegram.ui.Components.OriGramQuickChatPanel(
                        activity, getResourceProvider(), currentAccount, entries, false, dp(260), id -> {
                    if (!searchOnly && !closing && isAttachedToWindow() && isShown()
                            && id >= 0 && id < sampleUnread.length) {
                        sampleIndex = (int) (long) id;
                        sampleVisits.visit(sampleIndex, true);
                        applySample();
                    }
                    if (sheet[0] != null) sheet[0].dismiss();
                }, true, searchOnly);
                sheet[0] = new BottomSheet.Builder(activity, true, getResourceProvider())
                        .setTitle(ogText(searchOnly ? "header_swipe_sample_search_title" : "header_swipe_sample_list_title"))
                        .setCustomView(panel).create();
                showDialog(sheet[0]);
            }

            @Override public boolean onTouchEvent(MotionEvent event) {
                int action = event.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN) {
                    releaseParent();
                    resetMotion();
                    horizontalEnabled = MessageOption.HEADER_SWIPE_HORIZONTAL.enabled();
                    downEnabled = MessageOption.HEADER_SWIPE_DOWN.enabled();
                    downSearch = MessageOption.HEADER_SWIPE_DOWN_SEARCH.enabled();
                    if (!horizontalEnabled && !downEnabled) return false;
                    downX = event.getX();
                    downY = event.getY();
                    if (downX < dp(48) || downX > getWidth() - dp(16) || downY > dp(56)) return false;
                    reversed = MessageOption.HEADER_SWIPE_REVERSE.enabled();
                    unreadOnly = MessageOption.HEADER_SWIPE_UNREAD.enabled();
                    boolean nextRecent = MessageOption.HEADER_SWIPE_RECENT.enabled();
                    if (nextRecent != recentOrder) sampleVisits.resetSequence();
                    recentOrder = nextRecent;
                    tracking = true;
                    claimed = false;
                    if (screenMode) {
                        screenVelocity = VelocityTracker.obtain();
                        screenVelocity.addMovement(event);
                    }
                    // Reserve the downward gesture until direction is known; rejected
                    // directions immediately return control to the outer ScrollView.
                    if (downEnabled && getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                    return true;
                }
                if (!tracking) return false;
                if (action == MotionEvent.ACTION_CANCEL || event.getPointerCount() != 1
                        || gestureOptionsChanged()) {
                    releaseParent();
                    resetMotion();
                    return true;
                }
                float dx = event.getX() - downX, dy = event.getY() - downY;
                if (screenVelocity != null) screenVelocity.addMovement(event);
                if (action == MotionEvent.ACTION_MOVE) {
                    if (!claimed) {
                        int direction = org.telegram.messenger.OriGramQuickSwipe.classifyHeader(dx, dy, slop,
                                event.getEventTime() - event.getDownTime(), ViewConfiguration.getLongPressTimeout(),
                                horizontalEnabled, downEnabled);
                        if (direction == org.telegram.messenger.OriGramQuickSwipe.REJECT) {
                            releaseParent();
                            return true;
                        }
                        if (direction == org.telegram.messenger.OriGramQuickSwipe.WAIT) return true;
                        claimed = true;
                        claimedDirection = direction;
                        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                    }
                    if (claimedDirection == org.telegram.messenger.OriGramQuickSwipe.DOWN) {
                        movingContent.setTranslationY(Math.max(0f, Math.min(dp(20), dy * .3f)));
                    } else if (screenMode) {
                        if (dx * claimedDirection > slop && Math.abs(dx) >= 1.8f * Math.abs(dy)) {
                            claimedDirection = -claimedDirection;
                        }
                        screenDirection = claimedDirection;
                        screenTarget = neighborSample(screenDirection);
                        movingContent.setTranslationX(screenTarget < 0 ? 0f
                                : org.telegram.messenger.OriGramQuickSwipe.screenDragOffset(screenDirection, dx, slop,
                                        getWidth(), getWidth()));
                        invalidate();
                    } else {
                        movingContent.setTranslationX(Math.max(-dp(32), Math.min(dp(32), dx * .35f)));
                    }
                } else if (action == MotionEvent.ACTION_UP) {
                    if (claimedDirection == org.telegram.messenger.OriGramQuickSwipe.DOWN) {
                        boolean commit = org.telegram.messenger.OriGramQuickSwipe.shouldCommitDown(dx, dy, Math.max(dp(48), slop));
                        releaseParent();
                        resetMotion();
                        if (commit) showDownSample();
                        return true;
                    }
                    if (screenMode && claimed) {
                        float vx = 0f, vy = 0f;
                        if (screenVelocity != null) {
                            screenVelocity.computeCurrentVelocity(1000, ViewConfiguration.get(getContext()).getScaledMaximumFlingVelocity());
                            vx = screenVelocity.getXVelocity();
                            vy = screenVelocity.getYVelocity();
                        }
                        boolean commit = screenTarget >= 0 && org.telegram.messenger.OriGramQuickSwipe.shouldCommitScreen(
                                screenDirection, dx, dy, vx, vy, getWidth(), slop, dp(48), dp(900));
                        releaseParent();
                        finishScreenSwipe(commit, vx);
                        return true;
                    }
                    int physical = dx < 0 ? org.telegram.messenger.OriGramQuickSwipe.NEXT
                            : org.telegram.messenger.OriGramQuickSwipe.PREVIOUS;
                    int target = sampleIndex;
                    if (claimed && org.telegram.messenger.OriGramQuickSwipe.shouldCommit(physical, dx, dy, Math.max(dp(48), slop))) {
                        int next = neighborSample(physical);
                        if (next >= 0) target = next;
                    }
                    releaseParent();
                    finishSwipe(target, physical);
                }
                return true;
            }

            @Override protected void onDetachedFromWindow() {
                if (sampleMenu != null) { sampleMenu.dismiss(); sampleMenu = null; }
                releaseParent();
                resetMotion();
                super.onDetachedFromWindow();
            }
        }

        private void refreshChatUiPreview() {
            if (composerPreview != null) composerPreview.refreshOptions();
            if (userHeaderPreview == null || channelHeaderPreview == null) return;
            userHeaderPreview.refreshOriGramTitleAppearance();
            channelHeaderPreview.refreshOriGramTitleAppearance();
            userHeaderPreview.setBackgroundColor(getThemedColor(Theme.key_actionBarDefault));
            channelHeaderPreview.setBackgroundColor(getThemedColor(Theme.key_actionBarDefault));
            userHeaderGesture.refreshThemeAndOptions();
            channelHeaderGesture.refreshThemeAndOptions();
            userHeaderGesture.moreButton.setColorFilter(getThemedColor(Theme.key_actionBarDefaultIcon));
            channelHeaderGesture.moreButton.setColorFilter(getThemedColor(Theme.key_actionBarDefaultIcon));
            long age = Math.max(0, org.telegram.tgnet.ConnectionsManager.getInstance(currentAccount).getCurrentTime() - (long) sampleSeenTime);
            CharSequence userSubtitle = MessageOption.RELATIVE_SEEN.enabled() && age < 86400
                    ? LocaleController.formatString(R.string.LastSeenFormatted, LocaleController.formatRelativeDate(age))
                    : LocaleController.formatDateOnline(sampleSeenTime, null, SharedConfig.SECONDS_CHAT);
            int[] rounded = new int[1];
            String count = LocaleController.formatShortNumber(12345, rounded);
            CharSequence channelSubtitle = LocaleController.formatPluralString("Subscribers", rounded[0])
                    .replace(String.format(java.util.Locale.US, "%d", rounded[0]), count);
            if (!TextUtils.equals(previewUserSubtitle, userSubtitle)) {
                boolean animate = previewUserSubtitle != null && userHeaderPreview.isAttachedToWindow()
                        && userHeaderPreview.isShown();
                previewUserSubtitle = userSubtitle;
                userHeaderPreview.setSubtitle(userSubtitle, animate);
            }
            if (!TextUtils.equals(previewChannelSubtitle, channelSubtitle)) {
                boolean animate = previewChannelSubtitle != null && channelHeaderPreview.isAttachedToWindow()
                        && channelHeaderPreview.isShown();
                previewChannelSubtitle = channelSubtitle;
                channelHeaderPreview.setSubtitle(channelSubtitle, animate);
            }
        }

        private boolean isChatUiTab(int tab) {
            return tab == HEADER_TAB || tab == COMPOSER_TAB;
        }

        private int chatUiTab(MessageOption option) {
            return option.key.startsWith("composer_") ? COMPOSER_TAB : HEADER_TAB;
        }

        private java.util.LinkedHashMap<MessageOption, OriGramToggleButton> chatUiControlsForTab(int tab) {
            java.util.LinkedHashMap<MessageOption, OriGramToggleButton> controls = new java.util.LinkedHashMap<>();
            for (java.util.Map.Entry<MessageOption, OriGramToggleButton> entry : chatUiControls.entrySet()) {
                if (chatUiTab(entry.getKey()) == tab) controls.put(entry.getKey(), entry.getValue());
            }
            return controls;
        }

        private OriGramToggleButton chatUiSwitch(Context context, MessageOption option, int icon) {
            OriGramToggleButton button = optionSwitch(context, ogText(option.key), option, icon, null, () -> {
                if (option == MessageOption.HEADER_SWIPE_HORIZONTAL && headerRecentDependency != null) {
                    headerRecentDependency.setExpanded(option.enabled(), true);
                }
                if (option == MessageOption.HEADER_SWIPE_DOWN && headerDownDependency != null) {
                    headerDownDependency.setExpanded(option.enabled(), true);
                }
                refreshChatAppearancePreview();
                if (option == MessageOption.EXACT_COUNTS || option == MessageOption.RELATIVE_SEEN) {
                    NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.dialogsNeedReload, true);
                    notifyEditedIconChanged();
                }
            });
            chatUiControls.put(option, button);
            pages[chatUiTab(option)].addView(button, LayoutHelper.createLinear(-1, -2));
            return button;
        }

        private void buildChatUiControls(Context context) {
            LinearLayout content = pages[HEADER_TAB];
            OriGramToggleButton regularTitle = chatUiSwitch(context, MessageOption.HEADER_REGULAR_TITLE, R.drawable.origram_control_text);
            OriGramToggleButton exact = chatUiSwitch(context, MessageOption.EXACT_COUNTS, R.drawable.msg_channel);
            OriGramToggleButton relative = chatUiSwitch(context, MessageOption.RELATIVE_SEEN, R.drawable.msg_calendar);
            OriGramSettingsCapsules.wrap(content, getResourceProvider(),
                    OriGramSettingsCapsules.heading(context, getResourceProvider(), ogText("chat_header_title")), regularTitle, exact, relative);
            OriGramToggleButton horizontal = chatUiSwitch(context, MessageOption.HEADER_SWIPE_HORIZONTAL, R.drawable.msg_arrowright);
            OriGramToggleButton recent = chatUiSwitch(context, MessageOption.HEADER_SWIPE_RECENT, R.drawable.msg_calendar);
            OriGramToggleButton screen = chatUiSwitch(context, MessageOption.HEADER_SWIPE_SCREEN, R.drawable.ori_native_resize);
            OriGramToggleButton reverseSwipe = chatUiSwitch(context, MessageOption.HEADER_SWIPE_REVERSE, R.drawable.msg_arrow_back);
            OriGramToggleButton unreadSwipe = chatUiSwitch(context, MessageOption.HEADER_SWIPE_UNREAD, R.drawable.msg_message);
            OriGramToggleButton down = chatUiSwitch(context, MessageOption.HEADER_SWIPE_DOWN, R.drawable.msg_go_down);
            OriGramToggleButton downSearch = chatUiSwitch(context, MessageOption.HEADER_SWIPE_DOWN_SEARCH, R.drawable.msg_search);
            OriGramSettingsCapsules.Group gestures = OriGramSettingsCapsules.wrap(content, getResourceProvider(),
                    OriGramSettingsCapsules.heading(context, getResourceProvider(), ogText("chat_header_gestures")), horizontal, recent, screen, reverseSwipe, unreadSwipe, down, downSearch);
            headerRecentDependency = OriGramSettingsCapsules.dependentRows(gestures, horizontal, recent, screen, reverseSwipe, unreadSwipe);
            headerRecentDependency.setExpanded(MessageOption.HEADER_SWIPE_HORIZONTAL.enabled(), false);
            headerDownDependency = OriGramSettingsCapsules.dependentRows(gestures, down, downSearch);
            headerDownDependency.setExpanded(MessageOption.HEADER_SWIPE_DOWN.enabled(), false);
            headerMenuSetting = OriGramMessageMenuEditor.compactMenu(context, getResourceProvider(), true, getSimpleMenuOverlay());
            content.addView(headerMenuSetting, LayoutHelper.createLinear(-1, -2));
            OriGramSettingsCapsules.wrap(content, getResourceProvider(), null, headerMenuSetting);
            content = pages[COMPOSER_TAB];
            composerTextSize = new org.telegram.ui.Components.OriGramCapsuleSlider(context, getResourceProvider(),
                    ogText("composer_text_size"), value -> Integer.toString(value), value -> {
                SharedConfig.setOriGramComposerTextSize(value);
                if (composerPreview != null) composerPreview.refreshOptions();
            }, true, true);
            composerTextSize.setLabelIcon(R.drawable.origram_control_text);
            composerTextSize.setState(SharedConfig.ORIGRAM_COMPOSER_TEXT_MIN, SharedConfig.ORIGRAM_COMPOSER_TEXT_MAX,
                    SharedConfig.oriGramComposerTextSize());
            content.addView(composerTextSize, LayoutHelper.createLinear(-1, -2));
            OriGramSettingsCapsules.wrap(content, getResourceProvider(), null, composerTextSize);
            OriGramToggleButton inertia = chatUiSwitch(context, MessageOption.COMPOSER_INERTIA, R.drawable.msg_speed);
            OriGramToggleButton caret = chatUiSwitch(context, MessageOption.COMPOSER_KEEP_CARET, R.drawable.ori_settings_outline_caret);
            OriGramToggleButton arrow = chatUiSwitch(context, MessageOption.COMPOSER_CURSOR_ARROW, R.drawable.msg_go_down);
            OriGramSettingsCapsules.wrap(content, getResourceProvider(),
                    OriGramSettingsCapsules.heading(context, getResourceProvider(), ogText("composer_settings_title")), inertia, caret, arrow);
            OriGramToggleButton undo = chatUiSwitch(context, MessageOption.COMPOSER_UNDO, R.drawable.iv_undo);
            OriGramToggleButton calc = chatUiSwitch(context, MessageOption.COMPOSER_CALCULATOR, R.drawable.iv_math);
            OriGramToggleButton quick = chatUiSwitch(context, MessageOption.COMPOSER_QUICK_MEDIA, R.drawable.msg_input_attach2);
            OriGramToggleButton floatingDrafts = chatUiSwitch(context, MessageOption.COMPOSER_FLOATING_DRAFTS,
                    R.drawable.filled_fab_compose_32);
            OriGramSettingsCapsules.wrap(content, getResourceProvider(), null, undo, calc, quick, floatingDrafts);
        }

        private ImageView panelIcon(Context context, int icon, CharSequence description) {
            ImageView view = new org.telegram.ui.Components.OriGramPressMotion.Image(context);
            org.telegram.ui.Components.OriGramInlineLabelIcon.setImage(view, icon);
            view.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            view.setPadding(dp(9), dp(9), dp(9), dp(9));
            view.setContentDescription(description);
            view.setFocusable(true);
            return view;
        }

        void updateHeaderVisibility() {
            if (closing || simpleActionBar == null) return;
            simpleActionBar.setVisibility(simpleActionBar.isSearchFieldVisible() ? View.VISIBLE : View.INVISIBLE);
            updateInsets();
        }

        private String resetText(String key) {
            return org.telegram.messenger.OriGramSettingsStrings.ogText(key);
        }

        private void updatePanelTitle() {
            int target = pendingTab >= 0 ? pendingTab : selectedTab;
            titleMotion.show(panelTitle, resetMode ? resetText("effects_reset_hint")
                    : tabTitle(target), resetMode ? 15 : 20, target);
            if (!standaloneChatUi) {
                headerTabs.setSideActions(null, false, wallpaperSearchButton, target == 1, !closing);
                applyTabColorFrame();
            }
            resetButton.setActive(resetMode);
        }

        private void setResetMode(boolean value) {
            resetMode = value && (selectedTab == 0 || selectedTab == 3 || isChatUiTab(selectedTab)) && pendingTab < 0;
            updatePanelTitle();
        }

        private void notifyEditedIconChanged() {
            for (int account = 0; account < UserConfig.MAX_ACCOUNT_COUNT; account++) {
                if (UserConfig.getInstance(account).isClientActivated()) {
                    NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.updateInterfaces, MessagesController.UPDATE_MASK_ALL);
                }
            }
        }

        private View[] chatUiResetControls(int tab) {
            java.util.ArrayList<View> controls = new java.util.ArrayList<>(chatUiControlsForTab(tab).values());
            if (tab == HEADER_TAB) controls.add(headerMenuSetting);
            if (tab == COMPOSER_TAB) controls.add(composerTextSize);
            return controls.toArray(new View[0]);
        }

        private View[] resetControls() {
            if (selectedTab == 3) return new View[]{messageMenuSetting, gestureSettings[0], gestureSettings[1], gestureSettings[2]};
            return isChatUiTab(selectedTab) ? chatUiResetControls(selectedTab)
                    : new View[]{fontSize, bubbleRadius, seconds, tails, forwardDate, largeReactionEffects, editedIcon, revealTextSpoilers, revealMediaSpoilers, showMediaSize, stickerSize, stickerRadius, reverseHistory, plainMessageStyle, postForwards, postReactions, postMultipleTypes, postPaid, inlineCurrency, inlineUnits, inlineMath, inlineTimeZones};
        }

        private int findResetControl(float x, float y) {
            View[] controls = resetControls();
            for (int i = 0; i < controls.length; i++) {
                if (OriGramPreviewEditor.resetHit(controls[i], x, y)) return i;
            }
            return -1;
        }

        private void resetAllChatControls() {
            if (standaloneChatUi) {
                resetChatControl(-1);
                return;
            }
            OriGramMessageMenuEditor.resetCompactMenu(false);
            for (int gesture = 0; gesture < gestureSettings.length; gesture++) OriGramMessageMenuEditor.resetCompactGesture(gesture);
            for (MessageOption option : new MessageOption[]{
                    MessageOption.NO_TAILS, MessageOption.FORWARD_DATE, MessageOption.EDITED_ICON,
                    MessageOption.LARGE_REACTION_EFFECTS, MessageOption.REVEAL_TEXT_SPOILERS,
                    MessageOption.REVEAL_MEDIA_SPOILERS, MessageOption.SHOW_MEDIA_SIZE,
                    MessageOption.REVERSE_MESSAGE_HISTORY, MessageOption.EXACT_COUNTS, MessageOption.POST_FORWARD_COUNT,
                    MessageOption.POST_REACTION_TOTAL, MessageOption.POST_REACTION_MULTIPLE_TYPES,
                    MessageOption.POST_REACTION_PAID, MessageOption.INLINE_CURRENCY, MessageOption.INLINE_UNITS, MessageOption.INLINE_MATH, MessageOption.INLINE_TIME_ZONES}) option.set(option.defaultEnabled());
            SharedConfig.setOriGramSeconds(SharedConfig.SECONDS_CHAT, false);
            setFontSize(AndroidUtilities.isTablet() && !AndroidUtilities.isFold() ? 18 : 16);
            setBubbleRadius(17, true);
            SharedConfig.setOriGramStickerSize(100);
            SharedConfig.setOriGramStickerRadius(0);
            onStickerSettingChanged();
            int[] location = new int[2];
            plainMessageStyle.getLocationInWindow(location);
            onMessageStyleSelected(SharedConfig.MESSAGE_STYLE_BUBBLES, location[0] + plainMessageStyle.getWidth() / 2f);
            if (headerRecentDependency != null) headerRecentDependency.setExpanded(MessageOption.HEADER_SWIPE_HORIZONTAL.enabled(), true);
            if (headerDownDependency != null) headerDownDependency.setExpanded(MessageOption.HEADER_SWIPE_DOWN.enabled(), true);
            postReactionDependency.setExpanded(MessageOption.POST_REACTION_TOTAL.enabled(), true);
            updateEditorColors();
            refreshChatAppearancePreview();
            NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.dialogsNeedReload, true);
            notifyEditedIconChanged();
        }

        private void resetChatControl(int which) {
            if (selectedTab == 3) {
                if (which == -1 || which == 0) OriGramMessageMenuEditor.resetCompactMenu(false);
                for (int gesture = 0; gesture < gestureSettings.length; gesture++) {
                    if (which == -1 || which == gesture + 1) OriGramMessageMenuEditor.resetCompactGesture(gesture);
                }
                updateEditorColors();
                return;
            }
            if (isChatUiTab(selectedTab)) {
                int index = 0;
                boolean headerChanged = false;
                for (java.util.Map.Entry<MessageOption, OriGramToggleButton> entry : chatUiControlsForTab(selectedTab).entrySet()) {
                    MessageOption option = entry.getKey();
                    if (which == -1 || which == index) {
                        boolean target = option.defaultEnabled();
                        if (option.enabled() != target) {
                            option.set(target);
                            if (option == MessageOption.EXACT_COUNTS || option == MessageOption.RELATIVE_SEEN) headerChanged = true;
                        }
                    }
                    index++;
                }
                if (selectedTab == HEADER_TAB && (which == -1 || which == index)) {
                    OriGramMessageMenuEditor.resetCompactMenu(true);
                }
                if (selectedTab == COMPOSER_TAB && (which == -1 || which == index)) {
                    SharedConfig.setOriGramComposerTextSize(SharedConfig.ORIGRAM_COMPOSER_TEXT_DEFAULT);
                }
                if (headerRecentDependency != null) headerRecentDependency.setExpanded(MessageOption.HEADER_SWIPE_HORIZONTAL.enabled(), true);
                if (headerDownDependency != null) headerDownDependency.setExpanded(MessageOption.HEADER_SWIPE_DOWN.enabled(), true);
                updateEditorColors();
                refreshChatAppearancePreview();
                if (headerChanged) {
                    NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.dialogsNeedReload, true);
                    notifyEditedIconChanged();
                }
                return;
            }
            if (which == -1 || which >= 14 && which <= 17) {
                int mask = which == -1 ? ChatAppearancePreview.POST_FORWARDS | ChatAppearancePreview.POST_TOTAL
                        | ChatAppearancePreview.POST_MULTIPLE | ChatAppearancePreview.POST_PAID
                        : which == 14 ? ChatAppearancePreview.POST_FORWARDS
                        : which == 15 ? ChatAppearancePreview.POST_TOTAL
                        : which == 16 ? ChatAppearancePreview.POST_MULTIPLE : ChatAppearancePreview.POST_PAID;
                beginPostCounterTransition(mask, true);
                if (which == -1 || which == 14) MessageOption.POST_FORWARD_COUNT.set(MessageOption.POST_FORWARD_COUNT.defaultEnabled());
                if (which == -1 || which == 15) MessageOption.POST_REACTION_TOTAL.set(MessageOption.POST_REACTION_TOTAL.defaultEnabled());
                if (which == -1 || which == 16) MessageOption.POST_REACTION_MULTIPLE_TYPES.set(MessageOption.POST_REACTION_MULTIPLE_TYPES.defaultEnabled());
                if (which == -1 || which == 17) MessageOption.POST_REACTION_PAID.set(MessageOption.POST_REACTION_PAID.defaultEnabled());
                postReactionDependency.setExpanded(MessageOption.POST_REACTION_TOTAL.enabled(), true);
                notifyEditedIconChanged();
                if (which >= 14) {
                    updateEditorColors();
                    refreshChatAppearancePreview();
                    return;
                }
            }
            if (which == -1 && (SharedConfig.oriGramChatSeconds || MessageOption.NO_TAILS.enabled()
                    || MessageOption.FORWARD_DATE.enabled() || MessageOption.EDITED_ICON.enabled()
                    || MessageOption.REVEAL_TEXT_SPOILERS.enabled())) {
                beginMessageMetadataTransition(null);
            } else if (which == 2 && SharedConfig.oriGramChatSeconds) {
                beginMessageMetadataTransition(null);
            } else if (which == 3 && MessageOption.NO_TAILS.enabled()) {
                beginMessageMetadataTransition(MessageOption.NO_TAILS);
            } else if (which == 4 && MessageOption.FORWARD_DATE.enabled()) {
                beginMessageMetadataTransition(MessageOption.FORWARD_DATE);
            } else if (which == 6 && MessageOption.EDITED_ICON.enabled()) {
                beginMessageMetadataTransition(MessageOption.EDITED_ICON);
            } else if (which == 7 && MessageOption.REVEAL_TEXT_SPOILERS.enabled()) {
                beginMessageMetadataTransition(MessageOption.REVEAL_TEXT_SPOILERS);
            }
            if ((which == -1 || which == 8) && MessageOption.REVEAL_MEDIA_SPOILERS.enabled()) {
                beginMediaSpoilerTransition();
            }
            if (which == -1 || which == 0) setFontSize(AndroidUtilities.isTablet() && !AndroidUtilities.isFold() ? 18 : 16);
            if (which == -1 || which == 1) setBubbleRadius(17, true);
            if (which == -1 || which == 3) MessageOption.NO_TAILS.set(false);
            if (which == -1 || which == 4) MessageOption.FORWARD_DATE.set(false);
            if (which == -1 || which == 5) MessageOption.LARGE_REACTION_EFFECTS.set(false);
            if (which == -1 || which == 7) MessageOption.REVEAL_TEXT_SPOILERS.set(false);
            if (which == -1 || which == 8) MessageOption.REVEAL_MEDIA_SPOILERS.set(false);
            if (which == -1 || which == 9) MessageOption.SHOW_MEDIA_SIZE.set(false);
            if (which == -1 || which == 18) {
                MessageOption.INLINE_CURRENCY.set(MessageOption.INLINE_CURRENCY.defaultEnabled());
                notifyEditedIconChanged();
            }
            if (which == -1 || which == 19) {
                MessageOption.INLINE_UNITS.set(MessageOption.INLINE_UNITS.defaultEnabled());
                notifyEditedIconChanged();
            }
            if (which == -1 || which == 20) {
                MessageOption.INLINE_MATH.set(MessageOption.INLINE_MATH.defaultEnabled());
                notifyEditedIconChanged();
            }
            if (which == -1 || which == 21) {
                MessageOption.INLINE_TIME_ZONES.set(MessageOption.INLINE_TIME_ZONES.defaultEnabled());
                notifyEditedIconChanged();
            }
            if (which == -1 || which == 12) MessageOption.REVERSE_MESSAGE_HISTORY.set(false);
            if (which == -1 || which == 13) {
                int[] location = new int[2];
                plainMessageStyle.getLocationInWindow(location);
                onMessageStyleSelected(SharedConfig.MESSAGE_STYLE_BUBBLES, location[0] + plainMessageStyle.getWidth() / 2f);
            }
            if ((which == -1 || which == 10) && SharedConfig.oriGramStickerSize() != 100) beginStickerSettingTransition(true);
            else if ((which == -1 || which == 11) && SharedConfig.oriGramStickerRadius() != 0) beginStickerSettingTransition(false);
            if (which == -1 || which == 10) SharedConfig.setOriGramStickerSize(100);
            if (which == -1 || which == 11) SharedConfig.setOriGramStickerRadius(0);
            if (which == -1 || which == 10 || which == 11) onStickerSettingChanged();
            if (which == -1 || which == 7 || which == 8 || which == 9) notifyEditedIconChanged();
            if ((which == -1 || which == 6) && MessageOption.EDITED_ICON.enabled()) {
                MessageOption.EDITED_ICON.set(false);
                notifyEditedIconChanged();
            }
            if ((which == -1 || which == 2) && SharedConfig.oriGramChatSeconds) {
                SharedConfig.setOriGramSeconds(SharedConfig.SECONDS_CHAT, false);
                NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.dialogsNeedReload, true);
                for (int account = 0; account < UserConfig.MAX_ACCOUNT_COUNT; account++) {
                    if (UserConfig.getInstance(account).isClientActivated()) {
                        NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.updateInterfaces, MessagesController.UPDATE_MASK_ALL);
                    }
                }
            }
            updateEditorColors();
            refreshChatAppearancePreview();
            requestLayout();
        }

        private void showChatAppearanceReset() {
            if (getParentActivity() == null || closing || pendingTab >= 0 || bodyMorph != null || selectedTab != 0 && selectedTab != 3 && !isChatUiTab(selectedTab)) return;
            if (resetMode) {
                setResetMode(false);
                return;
            }
            if (!(getParent() instanceof FrameLayout)) return;
            resetMenuOverlay.show((FrameLayout) getParent(), resetButton, getResourceProvider(),
                    new String[]{"effects_reset_all", "effects_reset_one"}, which -> {
                        if (which == 0) resetChatControl(-1);
                        else if (which == 1) setResetMode(true);
                    });
        }

        private View tabHost(int index) {
            return index == 1 ? wallpaperHost : index == 2 ? colorsHost : settingsScroll;
        }

        private void cancelTabTransition() {
            pendingTab = -1;
            cancelBodyMorph();
            titleMotion.cancel(panelTitle);
            updatePanelTitle();
            for (View host : new View[]{settingsScroll, wallpaperHost, colorsHost}) {
                OriGramPreviewEditor.resetPage(host);
            }
        }

        private void selectEditorTab(int index) {
            if (standaloneChatUi || closing || index < 0 || index >= HEADER_TAB) return;
            if (bodyMorph != null) {
                pendingTab = index == selectedTab ? -1 : index;
                updatePanelTitle();
                animateTabColors();
                return;
            }
            if (index == selectedTab) {
                pendingTab = -1;
                updatePanelTitle();
                animateTabColors();
                return;
            }
            resetMode = false;
            if (!isAttachedToWindow()) {
                pendingTab = -1;
                replaceEditorTab(index, false);
                return;
            }
            startBodyMorph(index);
        }

        private ArrayList<OriGramControlMorph.Tile> captureTiles() {
            if (selectedTab == 1 || selectedTab == 2) {
                View host = tabHost(selectedTab);
                return OriGramControlMorph.capture(host, editorContent, host.getLeft(), host.getTop(),
                        OriGramSettingsCapsules.sectionSurfaceColor(getResourceProvider()), view -> OriGramControlMorph.NATIVE_VIEWPORT);
            }
            return OriGramControlMorph.captureScroll(settingsScroll, editorContent,
                    OriGramSettingsCapsules.controlSurfaceColor(getResourceProvider()), view -> {
                if (view instanceof OriGramSettingsCapsules.Group) return OriGramControlMorph.SECTION_SURFACE;
                if (view instanceof org.telegram.ui.Components.OriGramToggleButton)
                    return OriGramControlMorph.LABEL_CAPSULE;
                if (view instanceof org.telegram.ui.Components.OriGramCapsuleSlider
                        || view instanceof org.telegram.ui.Components.OriGramDropdown
                        || view instanceof org.telegram.ui.Components.OriGramActionButton
                        || view == quickReactionCell)
                    return OriGramControlMorph.CAPSULE;
                return view instanceof ViewGroup && !(view instanceof TextCheckCell)
                        ? OriGramControlMorph.GROUP : OriGramControlMorph.ARTWORK;
            });
        }

        private void startBodyMorph(int index) {
            ArrayList<OriGramControlMorph.Tile> from = android.os.Build.VERSION.SDK_INT >= 26
                    && !ValueAnimator.areAnimatorsEnabled() ? null : captureTiles();
            int generation = ++bodyGeneration;
            pendingTab = -1;
            if (from != null && !from.isEmpty()) {
                bodyMorph = new OriGramControlMorph.Motion(from);
                // Native wallpaper/color viewports remain independent; only
                // settings pages share the ordered capsule-row morph.
                bodyMorph.setSectionRows(usesSettingsScroll(selectedTab) && usesSettingsScroll(index));
            }
            replaceEditorTab(index, true);
            if (bodyMorph == null) return;
            OriGramControlMorph.Motion morph = bodyMorph;
            editorContent.invalidate();
            bodyStart = androidx.core.view.OneShotPreDrawListener.add(editorContent, () -> {
                bodyStart = null;
                if (closing || generation != bodyGeneration || bodyMorph != morph || !isAttachedToWindow()) return;
                restoreSettingsScrollNow();
                ArrayList<OriGramControlMorph.Tile> to = captureTiles();
                if (to == null) {
                    finishBodyMorph(morph);
                    return;
                }
                morph.setTarget(to);
                ValueAnimator animator = OriGramControlMorph.animator();
                bodyAnimator = animator;
                animator.addUpdateListener(animation -> {
                    if (bodyAnimator != animator || bodyMorph != morph) return;
                    morph.setProgress((Float) animation.getAnimatedValue());
                    editorContent.invalidate();
                });
                animator.addListener(new android.animation.AnimatorListenerAdapter() {
                    @Override public void onAnimationEnd(android.animation.Animator animation) {
                        if (bodyAnimator != animator) return;
                        bodyAnimator = null;
                        finishBodyMorph(morph);
                    }
                });
                animator.start();
            });
        }

        private void finishBodyMorph(OriGramControlMorph.Motion morph) {
            if (bodyMorph != morph) return;
            bodyMorph = null;
            editorContent.invalidate();
            int next = pendingTab;
            pendingTab = -1;
            if (!closing && next >= 0 && next != selectedTab && isAttachedToWindow()) startBodyMorph(next);
            else if (!closing) {
                updatePanelTitle();
                animateTabColors();
            }
        }

        private void cancelBodyMorph() {
            bodyGeneration++;
            if (bodyStart != null) {
                bodyStart.removeListener();
                bodyStart = null;
            }
            cancelSettingsScrollRestore();
            ValueAnimator old = bodyAnimator;
            bodyAnimator = null;
            bodyMorph = null;
            if (old != null) old.cancel();
            editorContent.invalidate();
        }

        private int previewSection(int tab) {
            return tab == HEADER_TAB ? 1 : tab == COMPOSER_TAB ? 2 : 0;
        }

        private boolean usesSettingsScroll(int tab) { return tab != 1 && tab != 2; }

        private void cancelPreviewScrollRestore() {
            if (previewScrollRestore != null) {
                previewScrollRestore.removeListener();
                previewScrollRestore = null;
            }
            previewRestoreSection = -1;
        }

        private void restorePreviewScroll(View content, int section) {
            cancelPreviewScrollRestore();
            previewRestoreSection = section;
            previewScrollRestore = androidx.core.view.OneShotPreDrawListener.add(previewViewport, () -> {
                previewScrollRestore = null;
                previewRestoreSection = -1;
                if (!closing && previewSection(selectedTab) == section && content.getParent() == previewViewport) {
                    previewViewport.scrollTo(0, savedPreviewScrollY[section]);
                }
            });
        }

        private void cancelSettingsScrollRestore() {
            if (settingsScrollRestore != null) {
                settingsScrollRestore.removeListener();
                settingsScrollRestore = null;
            }
            settingsRestoreTab = -1;
        }

        private void restoreSettingsScrollNow() {
            int tab = settingsRestoreTab;
            cancelSettingsScrollRestore();
            if (!closing && tab >= 0 && tab == selectedTab && usesSettingsScroll(tab)) {
                settingsScroll.scrollTo(0, savedScrollY[tab]);
            }
        }

        private void replaceEditorTab(int index, boolean animate) {
            int previous = selectedTab;
            if (usesSettingsScroll(previous) && settingsRestoreTab != previous)
                savedScrollY[previous] = settingsScroll.getScrollY();
            cancelSettingsScrollRestore();
            selectedTab = index;
            int previousPreview = previewSection(previous), nextSection = previewSection(index);
            if (previousPreview != nextSection) {
                // An incoming section may not have been laid out yet. Do not
                // replace its saved position with the temporary zero offset.
                if (previewRestoreSection != previousPreview) {
                    savedPreviewScrollY[previousPreview] = previewViewport.getScrollY();
                }
                cancelPreviewScrollRestore();
                View oldPreview = previewViewport.getChildAt(0);
                if (oldPreview != null) {
                    oldPreview.animate().cancel();
                    oldPreview.setAlpha(1f);
                }
                previewViewport.removeAllViews();
                View nextPreview = index == HEADER_TAB ? headerPreviewContent
                        : index == COMPOSER_TAB ? composerPreviewContent : messagePreviewContent;
                previewViewport.addView(nextPreview, new ScrollView.LayoutParams(-1, -2));
                previewViewport.scrollTo(0, 0);
                restorePreviewScroll(nextPreview, nextSection);
                if (isChatUiTab(index)) refreshChatUiPreview();
                else if (preview != null) preview.refreshAppearance();
                nextPreview.animate().cancel();
                boolean fadePreview = animate && nextPreview.isShown()
                        && nextPreview.getWindowVisibility() == View.VISIBLE
                        && (Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled());
                nextPreview.setAlpha(fadePreview ? .65f : 1f);
                if (fadePreview) nextPreview.animate().alpha(1f)
                        .setDuration(OriGramPreviewTransition.CONTENT_DURATION)
                        .setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT).start();
            }
            if (previous == 1 && simpleActionBar.isSearchFieldVisible()) simpleActionBar.closeSearchField();
            if (index == 1) ensureWallpaperBrowser();
            if (index == 2) ensureNameColorEditor();
            settingsScroll.setVisibility(index == 1 || index == 2 ? GONE : VISIBLE);
            wallpaperHost.setVisibility(index == 1 ? VISIBLE : GONE);
            colorsHost.setVisibility(index == 2 ? VISIBLE : GONE);
            if (chatWallpaperSearch != null) chatWallpaperSearch.setVisibility(index == 1 ? VISIBLE : GONE);
            if (!animate) titleMotion.cancel(panelTitle);
            updatePanelTitle();
            updateHeaderVisibility();
            pages[previous].setVisibility(GONE);
            pages[index].setVisibility(VISIBLE);
            for (View host : new View[]{settingsScroll, wallpaperHost, colorsHost}) {
                OriGramPreviewEditor.resetPage(host);
            }
            updateTabColors();
            animateTabColors();
            if (index == 3 && quickReactionEditor != null) quickReactionEditor.refreshEmbeddedReactionCell();
            requestLayout();
            if (usesSettingsScroll(index)) {
                settingsScroll.scrollTo(0, 0);
                settingsRestoreTab = index;
                settingsScrollRestore = androidx.core.view.OneShotPreDrawListener.add(settingsScroll, this::restoreSettingsScrollNow);
            }
        }

        private void ensureWallpaperBrowser() {
            if (wallpaperBrowser != null) return;
            wallpaperBrowser = new WallpapersListActivity(WallpapersListActivity.TYPE_ALL);
            wallpaperBrowser.setCurrentAccount(currentAccount);
            wallpaperBrowser.setParentLayout(parentLayout);
            View content = wallpaperBrowser.createEmbeddedView(getContext(), ThemeActivity.this,
                    chatWallpaperSearch, this::openEditorSheet);
            wallpaperHost.addView(content, LayoutHelper.createFrame(-1, -1));
            updatePanelNavigationInset();
        }

        private void ensureNameColorEditor() {
            if (nameColorEditor != null) return;
            nameColorEditor = new PeerColorActivity(0);
            nameColorEditor.setCurrentAccount(currentAccount);
            nameColorEditor.setParentLayout(parentLayout);
            View content = nameColorEditor.createEmbeddedNameView(getContext(), ThemeActivity.this, preview,
                    () -> openEditorSheet(new PeerColorActivity(0).startOnProfile().setOnApplied(ThemeActivity.this)));
            colorsHost.addView(content, LayoutHelper.createFrame(-1, -1));
            updatePanelNavigationInset();
        }

        private void destroyQuickReactionEditor() {
            if (quickReactionEditor == null) return;
            quickReactionEditor.destroyEmbeddedReactionCell();
            quickReactionEditor = null;
        }

        private void destroyNameColorEditor() {
            if (nameColorEditor == null) return;
            nameColorEditor.destroyEmbeddedNameView();
            nameColorEditor = null;
            colorsHost.removeAllViews();
        }

        private void destroyWallpaperBrowser() {
            if (wallpaperBrowser == null) return;
            wallpaperBrowser.onPause();
            wallpaperBrowser.onFragmentDestroy();
            wallpaperBrowser = null;
            wallpaperHost.removeAllViews();
        }

        private void openEditorSheet(BaseFragment fragment) {
            fragment.setCurrentAccount(currentAccount);
            BaseFragment.BottomSheetParams params = new BaseFragment.BottomSheetParams();
            params.occupyNavigationBar = true;
            params.allowNestedScroll = false;
            params.onDismiss = () -> {
                if (chatAppearanceEditor != this || closing) return;
                if (wallpaperBrowser != null) wallpaperBrowser.onResume();
                updateEditorColors();
                refreshChatAppearancePreview();
            };
            showAsSheet(fragment, params);
        }

        private int getTabSurface() {
            return OriGramSettingsCapsules.sectionSurfaceColor(getResourceProvider());
        }

        private void applyTabColorFrame() {
            final int normalText = Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, getResourceProvider());
            final int activeText = Theme.getColor(Theme.key_featuredStickers_addButton, getResourceProvider());
            for (int i = 0; i < tabLabels.length; i++) {
                int color = ColorUtils.blendARGB(normalText, activeText, tabFill[i]);
                tabLabels[i].setColorFilter(color);
                int target = pendingTab >= 0 ? pendingTab : selectedTab;
                OriGramPreviewEditor.setHeaderTabLabel(tabLabels[i],
                        resetMode && target == i ? resetText("effects_reset_hint") : tabTitle(i), color);
            }
            tabs.invalidate();
        }

        private void animateTabColors() {
            tabs.select(pendingTab >= 0 ? pendingTab : selectedTab, true);
            final float[] from = tabFill.clone();
            final float[] to = new float[tabFill.length];
            to[pendingTab >= 0 ? pendingTab : selectedTab] = 1f;
            tabColorAnimator = OriGramPreviewEditor.selectionAnimator(tabColorAnimator, animation -> {
                float t = (Float) animation.getAnimatedValue();
                for (int i = 0; i < tabFill.length; i++) tabFill[i] = from[i] + (to[i] - from[i]) * t;
                applyTabColorFrame();
            });
            tabColorAnimator.start();
        }

        private void updateTabSelectionColors() {
            if (!standaloneChatUi && !tabs.isLaidOut()) tabs.select(selectedTab, false);
            OriGramPreviewEditor.styleHeaderCapsule(headerTabs, getResourceProvider());
            for (int i = 0; i < tabLabels.length; i++) {
                ImageView label = tabLabels[i];
                label.setSelected(i == selectedTab);
                // The animated fill is the sole visual selection state, including taps.
                // A native ripple over it would briefly mask the color interpolation.
                label.setBackground(null);
            }
            applyTabColorFrame();
        }

        private void updateTabColors() {
            updateTabSelectionColors();
            int iconColor = Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, getResourceProvider());
            panelTitle.setTextColor(iconColor);
            panelTitle.setCapsuleStyle(getResourceProvider());
            OriGramPreviewEditor.styleHeaderCapsule(wallpaperSearchButton, getResourceProvider());
            updatePanelTitle();
            wallpaperSearchButton.setColorFilter(iconColor);
        }

        void updateSecondsButton() {
            seconds.refresh();
            seconds.updateColors();
        }

        private void refreshSharedAppearanceControls(boolean colors) {
            plainMessageStyle.setChecked(SharedConfig.getMessageStyle() == SharedConfig.MESSAGE_STYLE_PLAIN);
            if (colors) plainMessageStyle.updateColors();
            fontSize.reload();
            bubbleRadius.reload();
            seconds.refresh();
            tails.setChecked(MessageOption.NO_TAILS.enabled());
            editedIcon.setChecked(MessageOption.EDITED_ICON.enabled());
            largeReactionEffects.setChecked(MessageOption.LARGE_REACTION_EFFECTS.enabled());
            revealTextSpoilers.setChecked(MessageOption.REVEAL_TEXT_SPOILERS.enabled());
            inlineCurrency.setChecked(MessageOption.INLINE_CURRENCY.enabled());
            if (colors) inlineCurrency.updateColors();
            inlineUnits.setChecked(MessageOption.INLINE_UNITS.enabled());
            if (colors) inlineUnits.updateColors();
            inlineMath.setChecked(MessageOption.INLINE_MATH.enabled());
            if (colors) inlineMath.updateColors();
            inlineTimeZones.setChecked(MessageOption.INLINE_TIME_ZONES.enabled());
            if (colors) inlineTimeZones.updateColors();
            revealMediaSpoilers.setChecked(MessageOption.REVEAL_MEDIA_SPOILERS.enabled());
            showMediaSize.setChecked(MessageOption.SHOW_MEDIA_SIZE.enabled());
            reverseHistory.setChecked(MessageOption.REVERSE_MESSAGE_HISTORY.enabled());
            if (colors) reverseHistory.updateColors();
            OriGramToggleButton exact = chatUiControls.get(MessageOption.EXACT_COUNTS);
            if (exact != null) exact.setChecked(MessageOption.EXACT_COUNTS.enabled());
        }

        void updateEditorColors() {
            resetButton.updateColors();
            for (LinearLayout page : pages) if (page != null) OriGramSettingsCapsules.refreshGroups(page);
            for (OriGramDropdown control : gestureSettings) if (control != null) { control.updateColors(); control.refresh(); }
            if (messageMenuSetting != null) { messageMenuSetting.updateColors(); messageMenuSetting.refresh(); }
            if (headerMenuSetting != null) { headerMenuSetting.updateColors(); headerMenuSetting.refresh(); }
            int alpha = editorBackground.getAlpha();
            editorBackground.setColor(OriGramPreviewLayout.previewBackdropColor(getResourceProvider()));
            editorBackground.setAlpha(alpha);
            if (getBackground() != editorBackground) setBackground(editorBackground);
            OriGramPreviewLayout.updatePanelSurface(panelBackground, getResourceProvider());
            previewBackground.setColor(Theme.getColor(Theme.key_windowBackgroundWhite, getResourceProvider()));
            if (nameColorEditor != null) nameColorEditor.refreshEmbeddedNameColors();
            if (quickReactionEditor != null) quickReactionEditor.refreshEmbeddedReactionCell();
            fontSize.reload();
            fontSize.updateColors();
            bubbleRadius.reload();
            bubbleRadius.updateColors();
            tails.setChecked(MessageOption.NO_TAILS.enabled());
            tails.updateColors();
            forwardDate.setChecked(MessageOption.FORWARD_DATE.enabled());
            forwardDate.updateColors();
            largeReactionEffects.setChecked(MessageOption.LARGE_REACTION_EFFECTS.enabled());
            largeReactionEffects.updateColors();
            editedIcon.setChecked(MessageOption.EDITED_ICON.enabled());
            editedIcon.updateColors();
            revealTextSpoilers.setChecked(MessageOption.REVEAL_TEXT_SPOILERS.enabled());
            revealTextSpoilers.updateColors();
            inlineCurrency.setChecked(MessageOption.INLINE_CURRENCY.enabled());
            inlineCurrency.updateColors();
            inlineUnits.setChecked(MessageOption.INLINE_UNITS.enabled());
            inlineUnits.updateColors();
            inlineMath.setChecked(MessageOption.INLINE_MATH.enabled());
            inlineMath.updateColors();
            inlineTimeZones.setChecked(MessageOption.INLINE_TIME_ZONES.enabled());
            inlineTimeZones.updateColors();
            revealMediaSpoilers.setChecked(MessageOption.REVEAL_MEDIA_SPOILERS.enabled());
            revealMediaSpoilers.updateColors();
            showMediaSize.setChecked(MessageOption.SHOW_MEDIA_SIZE.enabled());
            showMediaSize.updateColors();
            reverseHistory.setChecked(MessageOption.REVERSE_MESSAGE_HISTORY.enabled());
            reverseHistory.updateColors();
            refreshMediaPreview();
            stickerSize.setState(50, 100, SharedConfig.oriGramStickerSize());
            stickerSize.updateColors();
            stickerRadius.setState(0, 32, SharedConfig.oriGramStickerRadius());
            stickerRadius.updateColors();
            if (preview != null) preview.refreshAppearance();
            postForwards.setChecked(MessageOption.POST_FORWARD_COUNT.enabled());
            postForwards.updateColors();
            postReactions.setChecked(MessageOption.POST_REACTION_TOTAL.enabled());
            postReactions.updateColors();
            postMultipleTypes.setChecked(MessageOption.POST_REACTION_MULTIPLE_TYPES.enabled());
            postMultipleTypes.updateColors();
            postPaid.setChecked(MessageOption.POST_REACTION_PAID.enabled());
            postPaid.updateColors();
            postReactionDependency.setExpanded(postReactions.isChecked(), false);
            for (java.util.Map.Entry<MessageOption, OriGramToggleButton> entry : chatUiControls.entrySet()) {
                entry.getValue().setChecked(entry.getKey().enabled());
                entry.getValue().updateColors();
            }
            composerTextSize.setState(SharedConfig.ORIGRAM_COMPOSER_TEXT_MIN, SharedConfig.ORIGRAM_COMPOSER_TEXT_MAX,
                    SharedConfig.oriGramComposerTextSize());
            composerTextSize.updateColors();
            refreshChatUiPreview();
            refreshSharedAppearanceControls(true);
            updateSecondsButton();
            updateTabColors();

        }

        void updateInsets() {
            int top = OriGramPreviewLayout.topInset(listView,
                    simpleActionBar != null && !simpleActionBar.isSearchFieldVisible());
            setPadding(0, top, 0, 0);
            updatePanelNavigationInset();
        }

        private int editorHeaderHeight() {
            return standaloneChatUi ? OriGramPreviewLayout.HEADER_DP : OriGramPreviewEditor.TABBED_HEADER_HEIGHT;
        }

        private void updatePanelNavigationInset() {
            int bottom = previewNavigationInset(this);
            int padding = OriGramPreviewLayout.contentBottom(bottom);
            OriGramPreviewLayout.setBottomPadding(settingsScroll, padding);
            if (wallpaperBrowser != null) wallpaperBrowser.setEmbeddedNavigationInset(padding);
            if (nameColorEditor != null) nameColorEditor.setEmbeddedNameNavigationInset(bottom);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            updatePanelNavigationInset();
            int height = OriGramPreviewLayout.availableHeight(heightMeasureSpec, this);
            minimumPanelHeight = Math.min(height,
                    dp(OriGramPreviewLayout.HANDLE_DP + editorHeaderHeight()) + panel.getPaddingBottom());
            // Fixed header/composer editors need only their actual sample height.
            int minimumBody = settingsScroll.getPaddingBottom() + dp(44);
            int previewHeight = standaloneChatUi
                    ? OriGramPreviewLayout.fitPreview(height, dp(selectedTab == HEADER_TAB ? 112
                            : 162 + org.telegram.ui.Components.OriGramComposerPreview.DRAFT_PREVIEW_HEIGHT_DP), minimumPanelHeight, minimumBody)
                    : OriGramPreviewLayout.splitPreviewHeight(height, minimumPanelHeight, minimumBody);
            previewViewport.getLayoutParams().height = previewHeight;
            availablePanelHeight = OriGramPreviewLayout.panelHeight(height, previewHeight);
            LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) panel.getLayoutParams();
            params.height = availablePanelHeight;
            maxSettingsHeight = Math.max(0, availablePanelHeight - minimumPanelHeight)
                    + dp(OriGramPreviewLayout.HANDLE_DP + editorHeaderHeight());
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        }

        void animateOpen(int startY, PreviewSettingsBackground background) {
            OriGramPreviewTransition.open(this, panel, previewViewport, editorBackground, startY, background,
                    () -> chatAppearanceEditor == this && !closing, () -> {
                        if (simpleActionBar == null || !simpleActionBar.isSearchFieldVisible()) {
                            background.hideHeader(this);
                            updateInsets();
                            background.detach();
                        }
                    });
        }
    }

    private class PersonalizationHeaderCell extends HeaderCell {
        PersonalizationHeaderCell(Context context) {
            super(context, Theme.key_windowBackgroundWhiteBlueHeader, 20, 0, false,
                    ThemeActivity.this.getResourceProvider());
            setHeight(34);
            getTextView().setIncludeFontPadding(false);
        }
    }

    /** One settings row for the title and its passive preview. The list's
     * section decorator supplies the shared themed capsule and clips its edges. */
    private final class PersonalizationPreviewCell extends LinearLayout {
        final View preview;
        final View anchor;

        PersonalizationPreviewCell(Context context, CharSequence title, View preview, Runnable open) {
            super(context);
            this.preview = preview;
            setOrientation(VERTICAL);
            PersonalizationHeaderCell header = new PersonalizationHeaderCell(context);
            header.setText(title);
            header.getTextView().setGravity(Gravity.CENTER);
            header.setOnClickListener(v -> open.run());
            addView(header, new LinearLayout.LayoutParams(-1, dp(34)));
            if (preview instanceof org.telegram.ui.Components.OriGramMessageMenuEditor.PassivePreview) {
                // Already owns its own height cap, auto-scroll and horizontal carousel.
                anchor = preview;
                addView(preview, new LinearLayout.LayoutParams(-1, -2));
            } else {
                OriGramPreviewLayout.OverviewViewport viewport = new OriGramPreviewLayout.OverviewViewport(
                        context, () -> previewSettingsBackground == null);
                anchor = viewport;
                // The outer section and its sample must be distinct surfaces.
                // Wallpaper samples already supply their own background.
                OriGramPreviewLayout.WallpaperCard card = new OriGramPreviewLayout.WallpaperCard(context);
                if (!(preview instanceof ThemePreviewMessagesCell)) {
                    card.setBackgroundColor(OriGramSettingsCapsules.controlSurfaceColor(getResourceProvider()));
                }
                card.addView(preview, new FrameLayout.LayoutParams(-1, -2));
                viewport.addView(card, new ScrollView.LayoutParams(-1, -2));
                addView(viewport, OriGramPreviewLayout.wallpaperCardParams());
            }
        }
    }

    private org.telegram.ui.Components.ChatAvatarContainer previewHeader(Context context, String title, int sample) {
        // Use the real header renderer without a ChatActivity, real peer, or live subscriptions.
        org.telegram.ui.Components.ChatAvatarContainer header =
                new org.telegram.ui.Components.ChatAvatarContainer(context, ThemeActivity.this, false, getResourceProvider()) {
                    @Override protected boolean useAnimatedSubtitle() { return true; }
                    @Override protected boolean usesOriGramTitleAppearance() { return true; }
                    @Override public boolean dispatchTouchEvent(MotionEvent event) { return false; }
                };
        // Embedded samples have no status-bar area; the native renderer must not offset its content into it.
        header.setOccupyStatusBar(false);
        header.setTitle(title);
        View subtitle = header.getSubtitleTextView();
        if (subtitle instanceof org.telegram.ui.Components.AnimatedTextView) {
            org.telegram.ui.Components.AnimatedTextView animated = (org.telegram.ui.Components.AnimatedTextView) subtitle;
            animated.getDrawable().setHacks(false, false, false);
            animated.getDrawable().updateAll = true;
            animated.getDrawable().sequentialFade = true;
            animated.setAnimationProperties(0f, 0, 180, CubicBezierInterpolator.DEFAULT);
        }
        header.getAvatarImageView().setImageBitmap(org.telegram.ui.Components.OriGramPreviewAvatars.bitmap(context,
                org.telegram.ui.Components.OriGramPreviewAvatars.forSample(sample)));
        header.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        return header;
    }

    /** Passive cards share the same native renderers as the dedicated editors. */
    private final class ChatUiOverviewSample extends LinearLayout {
        final boolean composer;
        final org.telegram.ui.Components.OriGramComposerPreview input;
        final org.telegram.ui.Components.ChatAvatarContainer userHeader, channelHeader;
        final ImageView[] menuIcons = new ImageView[2];
        final int sampleSeenTime = Math.max(1, org.telegram.tgnet.ConnectionsManager.getInstance(currentAccount).getCurrentTime() - 7 * 60 - 23);

        ChatUiOverviewSample(Context context, boolean composer) {
            super(context);
            this.composer = composer;
            setOrientation(VERTICAL);
            setClipChildren(true);
            setClipToPadding(true);
            setDescendantFocusability(FOCUS_BLOCK_DESCENDANTS);
            setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            if (composer) {
                userHeader = channelHeader = null;
                input = new org.telegram.ui.Components.OriGramComposerPreview(context, getResourceProvider());
                addView(input, LayoutHelper.createLinear(-1,
                        162 + org.telegram.ui.Components.OriGramComposerPreview.DRAFT_PREVIEW_HEIGHT_DP));
            } else {
                input = null;
                userHeader = previewHeader(context, "OriGram", 0);
                channelHeader = previewHeader(context, "OriGram News", 1);
                org.telegram.ui.Components.ChatAvatarContainer[] headers = {userHeader, channelHeader};
                for (int i = 0; i < headers.length; i++) {
                    FrameLayout row = new FrameLayout(context);
                    row.addView(headers[i], LayoutHelper.createFrame(-1, 56, Gravity.TOP | Gravity.LEFT, 0, 0, 76, 0));
                    ImageView menu = menuIcons[i] = new ImageView(context);
                    menu.setImageResource(R.drawable.msg_actions);
                    menu.setScaleType(ImageView.ScaleType.CENTER);
                    row.addView(menu, LayoutHelper.createFrame(40, 56, Gravity.RIGHT | Gravity.TOP));
                    addView(row, LayoutHelper.createLinear(-1, 56));
                }
            }
            refresh();
        }

        @Override public boolean dispatchTouchEvent(MotionEvent event) { return false; }

        void refresh() {
            if (composer) {
                input.refreshOptions();
                return;
            }
            // Only the shared overview card paints the sample background.
            // Native header colors must not obscure the common page surface.
            setBackground(null);
            for (org.telegram.ui.Components.ChatAvatarContainer header : new org.telegram.ui.Components.ChatAvatarContainer[]{userHeader, channelHeader}) {
                header.refreshOriGramTitleAppearance();
                header.setBackground(null);
            }
            for (ImageView icon : menuIcons) icon.setColorFilter(getThemedColor(Theme.key_actionBarDefaultIcon));
            long age = Math.max(0, org.telegram.tgnet.ConnectionsManager.getInstance(currentAccount).getCurrentTime() - (long) sampleSeenTime);
            userHeader.setSubtitle(MessageOption.RELATIVE_SEEN.enabled() && age < 86400
                    ? LocaleController.formatString(R.string.LastSeenFormatted, LocaleController.formatRelativeDate(age))
                    : LocaleController.formatDateOnline(sampleSeenTime, null, SharedConfig.SECONDS_CHAT), false);
            int[] rounded = new int[1];
            String count = LocaleController.formatShortNumber(12345, rounded);
            channelHeader.setSubtitle(LocaleController.formatPluralString("Subscribers", rounded[0])
                    .replace(String.format(java.util.Locale.US, "%d", rounded[0]), count), false);
        }
    }

    /** Passive content: tapping opens the editor, never changes a setting or opens a chat. */
    private final class InterfaceOverviewSample extends LinearLayout {
        final int kind;
        InterfaceOverviewSample(Context context, int kind) {
            super(context);
            this.kind = kind;
            setOrientation(VERTICAL);
            setClipChildren(true);
            setClipToPadding(true);
            setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        }
        @Override public boolean dispatchTouchEvent(MotionEvent event) { return false; }
        void refresh() {
            removeAllViews();
            View sample;
            switch (kind) {
                case 0:
                    sample = OriGramChatListHeaderSettingsActivity.createOverviewSample(getContext(), getResourceProvider(), currentAccount);
                    break;
                case 1:
                    sample = OriGramMainTabsSettingsActivity.createOverviewSample(getContext(), getResourceProvider(), currentAccount);
                    break;
                case 2:
                    sample = OriGramDrawerSettingsActivity.createOverviewSample(getContext(), getResourceProvider(), currentAccount);
                    break;
                case 3:
                    sample = OriGramCameraSettingsActivity.createOverviewSample(getContext(), getResourceProvider(), currentAccount);
                    break;
                case 5:
                    sample = OriGramSelectionEditor.createOverviewSample(getContext(), getResourceProvider());
                    break;
                default:
                    sample = OriGramMediaPickerEditor.createOverviewSample(getContext(), getResourceProvider());
                    break;
            }
            addView(sample, new LinearLayout.LayoutParams(-1, -2));
        }
    }

    private void openInterfaceOverview(int kind) {
        switch (kind) {
            case 0:
            case 1:
            case 2:
            case 3:
            case 4:
            case 5: openSimplePreviewEditor(kind); break;
        }
    }

    private CharSequence interfaceOverviewTitle(int kind) {
        switch (kind) {
            case 0: return ogText("list_header_editor");
            case 1: return ogText("main_tabs_editor");
            case 2: return ogText("main_tabs_open_drawer");
            case 3: return getString(R.string.OriGramCameraCamera);
            case 5: return OriGramSelectionEditor.title();
            default: return OriGramMediaPickerEditor.title();
        }
    }

    /** Shared interval for the full-screen video player and the floating player. */
    private final class VideoSeekIntervalCell extends LogicCapsuleRow {
        private final int[] values = SharedConfig.videoSeekIntervals();
        private final org.telegram.ui.Components.OriGramCapsuleSlider slider;

        VideoSeekIntervalCell(Context context) {
            super(context);
            slider = new org.telegram.ui.Components.OriGramCapsuleSlider(context, getResourceProvider(),
                    ogText("video_seek_interval"), i -> LocaleController.formatPluralString("Seconds", values[i]),
                    i -> SharedConfig.setVideoSeekSeconds(values[i]), false, false);
            slider.setLabelIcon(R.drawable.msg_speed);
            addView(slider, new LinearLayout.LayoutParams(-1, -2));
        }

        void bind(int position) {
            spacing(position);
            int index = 0;
            for (int i = 0; i < values.length; i++) {
                if (values[i] == SharedConfig.videoSeekSeconds()) { index = i; break; }
            }
            slider.setState(0, values.length - 1, index);
            slider.updateColors();
        }
    }

    private View previewAnchor(RecyclerView.ViewHolder holder) {
        if (holder == null) return null;
        View row = holder.itemView;
        return row instanceof PersonalizationPreviewCell ? ((PersonalizationPreviewCell) row).anchor : row;
    }

    private View previewContent(RecyclerView.ViewHolder holder) {
        if (holder == null) return null;
        View row = holder.itemView;
        return row instanceof PersonalizationPreviewCell ? ((PersonalizationPreviewCell) row).preview : row;
    }

    private void updateRows(boolean notify) {
        int oldRowCount = rowCount;

        int prevThemeAccentListRow = themeAccentListRow;
        int prevEditThemeRow = editThemeRow;
        int prevRaiseToSpeakRow = raiseToSpeakRow;

        rowCount = 0;
        messageOptions.clear();
        textToolsHeaderRow = textToolsSectionRow = -1;
        predictiveBackStyleRow = glassModeRow = -1;
        hidingHeaderRow = hidingSectionRow = -1;
        displayHeaderRow = displaySectionRow = pollsHeaderRow = pollsSectionRow = -1;
        contactsReimportRow = -1;
        contactsSortRow = -1;
        scheduleLocationRow = -1;
        scheduleUpdateLocationRow = -1;
        scheduleLocationInfoRow = -1;
        nightDisabledRow = -1;
        nightScheduledRow = -1;
        nightAutomaticRow = -1;
        nightSystemDefaultRow = -1;
        nightTypeInfoRow = -1;
        scheduleHeaderRow = -1;
        nightThemeRow = -1;
        browserRow = -1;
        newThemeInfoRow = -1;
        scheduleFromRow = -1;
        scheduleToRow = -1;
        scheduleFromToInfoRow = -1;
        themeListRow = -1;
        themeListRow2 = -1;
        themeAccentListRow = -1;
        themeInfoRow = -1;
        preferedHeaderRow = -1;
        automaticHeaderRow = -1;
        automaticBrightnessRow = -1;
        automaticBrightnessInfoRow = -1;
        textSizeHeaderRow = -1;
        themeHeaderRow = -1;
        bubbleRadiusHeaderRow = -1;
        bubbleRadiusRow = -1;
        bubbleRadiusInfoRow = -1;
        chatListHeaderRow = -1;
        chatListRow = -1;
        chatListInfoRow = -1;
        pauseOnRecordRow = -1;
        pauseOnMediaRow = -1;
        stickersRow = -1;
        speechRow = -1;
        stickersInfoRow = -1;
        stickersSectionRow = -1;
        mediaSoundHeaderRow = -1;
        cameraEditorRow = -1;
        drawerEditorRow = -1;
        mainTabsEditorRow = -1;
        chatListHeaderEditorRow = -1;
        headerOverviewGap = tabsOverviewGap = drawerOverviewGap = cameraOverviewGap = -1;
        mediaPickerEditorRow = mediaPickerOverviewGap = -1;
        selectionEditorRow = selectionOverviewGap = -1;
        otherHeaderRow = -1;
        mediaSoundSectionRow = -1;
        otherSectionRow = -1;
        liteModeRow = -1;
        liteModeInfoRow = -1;

        textSizeRow = -1;
        chatAppearancePreviewRow = -1;
        chatHeaderPreviewRow = chatHeaderPreviewGap = composerPreviewRow = composerPreviewGap = -1;
        messageMenuEditorRow = -1;
        messageMenuInfoRow = -1;
        iconPackRow = -1;
        localEmojiRow = -1;
        systemFontRow = -1;
        showSecondsRow = -1;
        backgroundRow = -1;
        changeUserColor = -1;
        settingsRow = -1;
        directShareRow = -1;
        enableAnimationsRow = -1;
        raiseToSpeakRow = -1;
        raiseToListenRow = -1;
        nextMediaTapRow = -1;
        videoSeekIntervalRow = -1;
        messagesHeaderRow = messagesSectionRow = commentAfterForwardRow = -1;
        sendByEnterRow = -1;
        saveToGalleryOption1Row = -1;
        saveToGalleryOption2Row = -1;
        saveToGallerySectionRow = -1;
        distanceRow = -1;
        searchEngineRow = -1;
        bluetoothScoRow = -1;
        settings2Row = -1;

        swipeGestureHeaderRow = -1;
        swipeGestureRow = -1;
        swipeGestureInfoRow = -1;

        selectThemeHeaderRow = -1;
        themePreviewRow = -1;
        editThemeRow = -1;
        createNewThemeRow = -1;

        appIconSystemRow = -1;
        appIconHeaderRow = -1;
        appIconSelectorRow = -1;
        appIconShadowRow = -1;
        lastShadowRow = -1;

        defaultThemes.clear();
        darkThemes.clear();
        for (int a = 0, N = Theme.themes.size(); a < N; a++) {
            Theme.ThemeInfo themeInfo = Theme.themes.get(a);
            if (currentType != THEME_TYPE_BASIC && currentType != THEME_TYPE_THEMES_BROWSER) {
                if ((currentType != THEME_TYPE_NIGHT && themeInfo.isLight()) || themeInfo.info != null && themeInfo.info.document == null) {
                    continue;
                }
            }
            if (themeInfo.pathToFile != null) {
                darkThemes.add(themeInfo);
            } else {
                defaultThemes.add(themeInfo);
            }
        }
        Collections.sort(defaultThemes, (o1, o2) -> Integer.compare(o1.sortIndex, o2.sortIndex));

        if (currentType == THEME_TYPE_THEMES_BROWSER) {
            selectThemeHeaderRow = rowCount++; // TYPE_HEADER
            themeListRow2 = rowCount++;
            chatListInfoRow = rowCount++;

            themePreviewRow = rowCount++;
            themeHeaderRow = rowCount++;
            themeListRow = rowCount++;
            hasThemeAccents = Theme.getCurrentTheme().hasAccentColors();
            if (themesHorizontalListCell != null) {
                themesHorizontalListCell.setDrawDivider(hasThemeAccents);
            }
            if (hasThemeAccents) {
                themeAccentListRow = rowCount++;
            }
            bubbleRadiusInfoRow = rowCount++;

            createNewThemeRow = rowCount++;
            lastShadowRow = rowCount++;
        } else if (currentType == THEME_TYPE_BASIC) {
            // All appearance assets, including the launcher icon, use one preview.
            iconPackRow = rowCount++;
            appIconShadowRow = rowCount++;

            // Keep the theme builder directly accessible without the duplicate emoji preset carousel.
            themeHeaderRow = rowCount++;
            themeListRow = rowCount++;
            hasThemeAccents = Theme.getCurrentTheme().hasAccentColors();
            if (themesHorizontalListCell != null) {
                themesHorizontalListCell.setDrawDivider(hasThemeAccents);
            }
            if (hasThemeAccents) {
                themeAccentListRow = rowCount++;
            }
            createNewThemeRow = rowCount++;
            themeInfoRow = rowCount++;

            chatAppearancePreviewRow = rowCount++;
            newThemeInfoRow = rowCount++;
            chatHeaderPreviewRow = rowCount++;
            chatHeaderPreviewGap = rowCount++;
            composerPreviewRow = rowCount++;
            composerPreviewGap = rowCount++;
            selectionEditorRow = rowCount++;
            selectionOverviewGap = rowCount++;

            // The chat-list editor owns its layout and swipe controls.
            chatListRow = rowCount++;
            chatListInfoRow = rowCount++;
            chatListHeaderEditorRow = rowCount++;
            headerOverviewGap = rowCount++;
            mainTabsEditorRow = rowCount++;
            tabsOverviewGap = rowCount++;
            drawerEditorRow = rowCount++;
            drawerOverviewGap = rowCount++;
            cameraEditorRow = rowCount++;
            cameraOverviewGap = rowCount++;
            mediaPickerEditorRow = rowCount++;
            mediaPickerOverviewGap = rowCount++;

        } else if (currentType == THEME_TYPE_LOGIC) {
            messagesHeaderRow = rowCount++;
            sendByEnterRow = rowCount++;
            commentAfterForwardRow = rowCount++;
            messageOptions.put(rowCount++, MessageOption.KEEP_POSITION);
            messageOptions.put(rowCount++, MessageOption.SELECT_MESSAGE_RANGE);
            messageOptions.put(rowCount++, MessageOption.NO_PREVIEWS);
            messageOptions.put(rowCount++, MessageOption.DISMISS_KEYBOARD);
            messagesSectionRow = rowCount++;

            otherHeaderRow = rowCount++;
            directShareRow = rowCount++;
            distanceRow = rowCount++;
            glassModeRow = rowCount++;
            if (Build.VERSION.SDK_INT >= 34) predictiveBackStyleRow = rowCount++;
            messageOptions.put(rowCount++, MessageOption.MANUAL_WIDGET_LAUNCH);
            otherSectionRow = rowCount++;

            mediaSoundHeaderRow = rowCount++;
            nextMediaTapRow = rowCount++;
            videoSeekIntervalRow = rowCount++;
            messageOptions.put(rowCount++, MessageOption.VOLUME_KEY_PLAYBACK);
            raiseToListenRow = rowCount++;
            if (SharedConfig.raiseToListen) {
                raiseToSpeakRow = rowCount++;
            }
            pauseOnRecordRow = rowCount++;
            pauseOnMediaRow = rowCount++;
            bluetoothScoRow = rowCount++;
            mediaSoundSectionRow = rowCount++;
            browserRow = rowCount++;
            lastShadowRow = rowCount++;
        } else if (currentType == THEME_TYPE_UTILITIES) {
            textToolsHeaderRow = rowCount++;
            messageOptions.put(rowCount++, MessageOption.CLEAN_LINKS);
            messageOptions.put(rowCount++, MessageOption.ZALGO);
            textToolsSectionRow = rowCount++;
            pollsHeaderRow = rowCount++;
            messageOptions.put(rowCount++, MessageOption.POLL_RESULTS);
            pollsSectionRow = rowCount++;
            // Temporary home for settings without a dedicated interface preview.
            hidingHeaderRow = rowCount++;
            messageOptions.put(rowCount++, MessageOption.HIDE_TRENDING);
            messageOptions.put(rowCount++, MessageOption.HIDE_GREETING_STICKER);
            messageOptions.put(rowCount++, MessageOption.HIDE_AI_EDITOR);
            messageOptions.put(rowCount++, MessageOption.HIDE_MESSAGE_SUMMARY);
            messageOptions.put(rowCount++, MessageOption.HIDE_IV_SUMMARY);
            hidingSectionRow = rowCount++;
            // The settings must be reachable before the first model catalog arrives.
            if (org.telegram.ui.Dictation.DictationAsr.isAllowed(currentAccount)) {
                speechRow = rowCount++;
                lastShadowRow = rowCount++;
            }
        } else {
            nightDisabledRow = rowCount++;  // TYPE_THEME_TYPE
            nightScheduledRow = rowCount++; // TYPE_THEME_TYPE
            nightAutomaticRow = rowCount++;
            if (Build.VERSION.SDK_INT >= 29) {
                nightSystemDefaultRow = rowCount++;
            }
            nightTypeInfoRow = rowCount++;
            if (Theme.selectedAutoNightType == Theme.AUTO_NIGHT_TYPE_SCHEDULED) {
                scheduleHeaderRow = rowCount++;
                scheduleLocationRow = rowCount++;
                if (Theme.autoNightScheduleByLocation) {
                    scheduleUpdateLocationRow = rowCount++;
                    scheduleLocationInfoRow = rowCount++;
                } else {
                    scheduleFromRow = rowCount++;
                    scheduleToRow = rowCount++;
                    scheduleFromToInfoRow = rowCount++;
                }
            } else if (Theme.selectedAutoNightType == Theme.AUTO_NIGHT_TYPE_AUTOMATIC) {
                automaticHeaderRow = rowCount++;
                automaticBrightnessRow = rowCount++;
                automaticBrightnessInfoRow = rowCount++;
            }
            if (Theme.selectedAutoNightType != Theme.AUTO_NIGHT_TYPE_NONE) {
                preferedHeaderRow = rowCount++;
                themeListRow = rowCount++;
                hasThemeAccents = Theme.getCurrentNightTheme().hasAccentColors();
                if (themesHorizontalListCell != null) {
                    themesHorizontalListCell.setDrawDivider(hasThemeAccents);
                }
                if (hasThemeAccents) {
                    themeAccentListRow = rowCount++;
                }
                themeInfoRow = rowCount++;
            }
        }

        if (themesHorizontalListCell != null) {
            themesHorizontalListCell.notifyDataSetChanged(listView.getWidth());
        }

        if (listAdapter != null) {
            if (currentType != THEME_TYPE_NIGHT || previousUpdatedType == Theme.selectedAutoNightType || previousUpdatedType == -1) {
                if (notify || previousUpdatedType == -1) {
                    listAdapter.notifyDataSetChanged();
                } else {
                    if (prevThemeAccentListRow == -1 && themeAccentListRow != -1) {
                        listAdapter.notifyItemInserted(themeAccentListRow);
                    } else if (prevThemeAccentListRow != -1 && themeAccentListRow == -1) {
                        listAdapter.notifyItemRemoved(prevThemeAccentListRow);
                        if (prevEditThemeRow != -1) {
                            prevEditThemeRow--;
                        }
                    } else if (themeAccentListRow != -1) {
                        listAdapter.notifyItemChanged(themeAccentListRow);
                    }

                    if (prevEditThemeRow == -1 && editThemeRow != -1) {
                        listAdapter.notifyItemInserted(editThemeRow);
                    } else if (prevEditThemeRow != -1 && editThemeRow == -1) {
                        listAdapter.notifyItemRemoved(prevEditThemeRow);
                    }

                    if (prevRaiseToSpeakRow == -1 && raiseToSpeakRow != -1) {
                        listAdapter.notifyItemInserted(raiseToSpeakRow);
                    } else if (prevRaiseToSpeakRow != -1 && raiseToSpeakRow == -1) {
                        listAdapter.notifyItemRemoved(prevRaiseToSpeakRow);
                    }
                }
            } else {
                int start = nightTypeInfoRow + 1;
                if (previousUpdatedType != Theme.selectedAutoNightType) {
                    for (int a = 0; a < 4; a++) {
                        RecyclerListView.Holder holder = (RecyclerListView.Holder) listView.findViewHolderForAdapterPosition(a);
                        if (holder == null || !(holder.itemView instanceof ThemeTypeCell)) {
                            continue;
                        }
                        ((ThemeTypeCell) holder.itemView).setTypeChecked(a == Theme.selectedAutoNightType);
                    }

                    if (Theme.selectedAutoNightType == Theme.AUTO_NIGHT_TYPE_NONE) {
                        listAdapter.notifyItemRangeRemoved(start, oldRowCount - start);
                    } else if (Theme.selectedAutoNightType == Theme.AUTO_NIGHT_TYPE_SCHEDULED) {
                        if (previousUpdatedType == Theme.AUTO_NIGHT_TYPE_NONE) {
                            listAdapter.notifyItemRangeInserted(start, rowCount - start);
                        } else if (previousUpdatedType == Theme.AUTO_NIGHT_TYPE_AUTOMATIC) {
                            listAdapter.notifyItemRangeRemoved(start, 3);
                            listAdapter.notifyItemRangeInserted(start, Theme.autoNightScheduleByLocation ? 4 : 5);
                        } else if (previousUpdatedType == Theme.AUTO_NIGHT_TYPE_SYSTEM) {
                            listAdapter.notifyItemRangeInserted(start, Theme.autoNightScheduleByLocation ? 4 : 5);
                        }
                    } else if (Theme.selectedAutoNightType == Theme.AUTO_NIGHT_TYPE_AUTOMATIC) {
                        if (previousUpdatedType == Theme.AUTO_NIGHT_TYPE_NONE) {
                            listAdapter.notifyItemRangeInserted(start, rowCount - start);
                        } else if (previousUpdatedType == Theme.AUTO_NIGHT_TYPE_SCHEDULED) {
                            listAdapter.notifyItemRangeRemoved(start, Theme.autoNightScheduleByLocation ? 4 : 5);
                            listAdapter.notifyItemRangeInserted(start, 3);
                        } else if (previousUpdatedType == Theme.AUTO_NIGHT_TYPE_SYSTEM) {
                            listAdapter.notifyItemRangeInserted(start, 3);
                        }
                    } else if (Theme.selectedAutoNightType == Theme.AUTO_NIGHT_TYPE_SYSTEM) {
                        if (previousUpdatedType == Theme.AUTO_NIGHT_TYPE_NONE) {
                            listAdapter.notifyItemRangeInserted(start, rowCount - start);
                        } else if (previousUpdatedType == Theme.AUTO_NIGHT_TYPE_AUTOMATIC) {
                            listAdapter.notifyItemRangeRemoved(start, 3);
                        } else if (previousUpdatedType == Theme.AUTO_NIGHT_TYPE_SCHEDULED) {
                            listAdapter.notifyItemRangeRemoved(start, Theme.autoNightScheduleByLocation ? 4 : 5);
                        }
                    }
                } else {
                    if (previousByLocation != Theme.autoNightScheduleByLocation) {
                        listAdapter.notifyItemRangeRemoved(start + 2, Theme.autoNightScheduleByLocation ? 3 : 2);
                        listAdapter.notifyItemRangeInserted(start + 2, Theme.autoNightScheduleByLocation ? 2 : 3);
                    }
                }
            }
        }
        if (currentType == THEME_TYPE_NIGHT) {
            previousByLocation = Theme.autoNightScheduleByLocation;
            previousUpdatedType = Theme.selectedAutoNightType;
        }
        updateMenuItem();
    }

    @Override
    public boolean onFragmentCreate() {
        NotificationCenter.getGlobalInstance().addWeakObserver(this, NotificationCenter.locationPermissionGranted);
        NotificationCenter.getGlobalInstance().addWeakObserver(this, NotificationCenter.onRequestPermissionResultReceived);
        NotificationCenter.getGlobalInstance().addWeakObserver(this, NotificationCenter.didSetNewWallpapper);
        NotificationCenter.getGlobalInstance().addWeakObserver(this, NotificationCenter.themeListUpdated);
        NotificationCenter.getGlobalInstance().addWeakObserver(this, NotificationCenter.themeAccentListUpdated);
        NotificationCenter.getGlobalInstance().addWeakObserver(this, NotificationCenter.emojiLoaded);
        NotificationCenter.getGlobalInstance().addWeakObserver(this, NotificationCenter.needShareTheme);
        NotificationCenter.getGlobalInstance().addWeakObserver(this, NotificationCenter.needSetDayNightTheme);
        NotificationCenter.getGlobalInstance().addWeakObserver(this, NotificationCenter.emojiPreviewThemesChanged);
        getNotificationCenter().addWeakObserver(this, NotificationCenter.appConfigUpdated);
        getNotificationCenter().addWeakObserver(this, NotificationCenter.themeUploadedToServer);
        getNotificationCenter().addWeakObserver(this, NotificationCenter.themeUploadError);
        getNotificationCenter().addWeakObserver(this, NotificationCenter.webBrowserSettingsUpdate);
        if (currentType == THEME_TYPE_BASIC) {
            Theme.loadRemoteThemes(currentAccount, true);
            Theme.checkCurrentRemoteTheme(true);
        }
        return super.onFragmentCreate();
    }

    @Override
    public void onFragmentDestroy() {
        closeSimplePreviewEditor(false);
        closeAppearanceAssets(false);
        closeMessageMenuEditor(false);
        closeChatListEditor(false);
        closeChatAppearance(false);
        super.onFragmentDestroy();
        stopLocationUpdate();
        NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.locationPermissionGranted);
        NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.onRequestPermissionResultReceived);
        NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.didSetNewWallpapper);
        NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.themeListUpdated);
        NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.themeAccentListUpdated);
        NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.emojiLoaded);
        NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.needShareTheme);
        NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.needSetDayNightTheme);
        NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.emojiPreviewThemesChanged);
        getNotificationCenter().removeObserver(this, NotificationCenter.appConfigUpdated);
        getNotificationCenter().removeObserver(this, NotificationCenter.themeUploadedToServer);
        getNotificationCenter().removeObserver(this, NotificationCenter.themeUploadError);
        getNotificationCenter().removeObserver(this, NotificationCenter.webBrowserSettingsUpdate);
        Theme.saveAutoNightThemeConfig();
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.onRequestPermissionResultReceived) {
            if (args.length > 0 && args[0] instanceof Integer
                    && (Integer) args[0] == AUTO_THEME_LOCATION_PERMISSION && autoThemePanel != null) {
                autoThemePanel.onLocationPermissionResult();
            }
        } else if (id == NotificationCenter.locationPermissionGranted) {
            if (autoThemePanel == null && currentType == THEME_TYPE_NIGHT) updateSunTime(null, true);
        } else if (id == NotificationCenter.didSetNewWallpapper || id == NotificationCenter.emojiLoaded) {
            if (id == NotificationCenter.didSetNewWallpapper) {
                Theme.ThemeInfo activeTheme = Theme.getCurrentTheme();
                if (themesHorizontalListCell != null) themesHorizontalListCell.refreshThemePreview(activeTheme);
                if (autoThemePanel != null && autoThemePanel.alternativeThemes != null) {
                    autoThemePanel.alternativeThemes.refreshThemePreview(activeTheme);
                }
            }
            if (listView != null && listView.isAttachedToWindow()) {
                listView.invalidateViews();
            }
            if (chatAppearanceEditor != null) {
                refreshChatPreviewCell(chatAppearanceEditor.preview);
            }
            updateMenuItem();
        } else if (id == NotificationCenter.webBrowserSettingsUpdate) {
            if (listAdapter != null && browserRow != -1) {
                listAdapter.notifyItemChanged(browserRow);
            }
        } else if (id == NotificationCenter.themeAccentListUpdated) {
            if (autoThemePanel != null) autoThemePanel.refreshAccents();
            if (listAdapter != null && themeAccentListRow != -1) {
                listAdapter.notifyItemChanged(themeAccentListRow, new Object());
            }
        } else if (id == NotificationCenter.themeListUpdated) {
            updateRows(true);
            if (autoThemePanel != null) autoThemePanel.refreshAlternativeThemes();
        } else if (id == NotificationCenter.themeUploadedToServer) {
            Theme.ThemeInfo themeInfo = (Theme.ThemeInfo) args[0];
            Theme.ThemeAccent accent = (Theme.ThemeAccent) args[1];
            if (themeInfo == sharingTheme && accent == sharingAccent) {
                if (sharingProgressDialog != null) {
                    sharingProgressDialog.dismiss();
                }
                if (accent == null) {
                    showThemeShare(themeInfo);
                } else {
                    String link = "https://" + getMessagesController().linkPrefix + "/addtheme/" + accent.info.slug;
                    showDialog(new ShareAlert(getParentActivity(), null, link, false, link, false));
                }
            }
        } else if (id == NotificationCenter.themeUploadError) {
            Theme.ThemeInfo themeInfo = (Theme.ThemeInfo) args[0];
            Theme.ThemeAccent accent = (Theme.ThemeAccent) args[1];
            if (themeInfo == sharingTheme && accent == sharingAccent && sharingProgressDialog != null) {
                sharingProgressDialog.dismiss();
            }
        } else if (id == NotificationCenter.needShareTheme) {
            if (getParentActivity() == null || isPaused) {
                return;
            }
            sharingTheme = (Theme.ThemeInfo) args[0];
            sharingAccent = (Theme.ThemeAccent) args[1];
            sharingProgressDialog = new AlertDialog(getParentActivity(), AlertDialog.ALERT_TYPE_SPINNER);
            sharingProgressDialog.setCanCancel(true);
            showDialog(sharingProgressDialog, dialog -> {
                sharingProgressDialog = null;
                sharingTheme = null;
                sharingAccent = null;
            });
        } else if (id == NotificationCenter.needSetDayNightTheme) {
            updateMenuItem();
            checkCurrentDayNight();
        } else if (id == NotificationCenter.emojiPreviewThemesChanged) {
            if (themeListRow2 >= 0) {
                listAdapter.notifyItemChanged(themeListRow2);
            }
        }
    }

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    public View createView(Context context) {
        setHasOwnBackground(true);
        chatAppearanceEditor = null;
        appearanceAssetsEditor = null;
        previewSettingsBackground = null;
        lastIsDarkTheme = !Theme.isCurrentThemeDay();

        simpleActionBar.setBackButtonImage(R.drawable.ic_ab_back);
        if (currentType == THEME_TYPE_THEMES_BROWSER) {
            simpleActionBar.setTitle(getString("BrowseThemes", R.string.BrowseThemes));
            SimpleActionBarMenu menu = simpleActionBar.createMenu();
            sunDrawable = new RLottieDrawable(R.raw.sun, dp(28), dp(28), true, null);
            if (lastIsDarkTheme) {
                sunDrawable.setCurrentFrame(sunDrawable.getFramesCount() - 1);
            } else {
                sunDrawable.setCurrentFrame(0);
            }
            sunDrawable.setPlayInDirectionOfCustomEndFrame(true);
            menuItem = menu.addItem(day_night_switch, sunDrawable);
        } else if (currentType == THEME_TYPE_BASIC) {
            simpleActionBar.setTitle(settingsTitleOverride != null
                ? settingsTitleOverride : getString("ChatSettings", R.string.ChatSettings));
            SimpleActionBarMenu menu = simpleActionBar.createMenu();
            chatWallpaperSearch = menu.addItem(28732, R.drawable.outline_header_search).setIsSearchField(true)
                    .setActionBarMenuItemSearchListener(new ActionBarMenuItem.ActionBarMenuItemSearchListener() {
                        @Override public void onSearchExpand() {
                            if (chatAppearanceEditor != null && chatAppearanceEditor.wallpaperBrowser != null) chatAppearanceEditor.wallpaperBrowser.setEmbeddedSearching(true);
                            if (chatAppearanceEditor != null) chatAppearanceEditor.updateHeaderVisibility();
                        }
                        @Override public void onSearchCollapse() {
                            if (chatAppearanceEditor != null && chatAppearanceEditor.wallpaperBrowser != null) chatAppearanceEditor.wallpaperBrowser.setEmbeddedSearching(false);
                            if (chatAppearanceEditor != null) chatAppearanceEditor.updateHeaderVisibility();
                        }
                        @Override public void onTextChanged(android.widget.EditText editText) {
                            if (chatAppearanceEditor != null && chatAppearanceEditor.wallpaperBrowser != null) chatAppearanceEditor.wallpaperBrowser.searchEmbedded(editText.getText().toString());
                        }
                        @Override public void onCaptionCleared() {
                            if (chatAppearanceEditor != null && chatAppearanceEditor.wallpaperBrowser != null) chatAppearanceEditor.wallpaperBrowser.clearEmbeddedSearchColor();
                        }
                    });
            chatWallpaperSearch.setSearchFieldHint(getString(R.string.SearchBackgrounds));
            chatWallpaperSearch.setContentDescription(getString(R.string.Search));
            chatWallpaperSearch.setVisibility(View.GONE);
            menuItem = menu.addItem(0, R.drawable.ic_ab_other);
            menuItem.setContentDescription(getString("AccDescrMoreOptions", R.string.AccDescrMoreOptions));
            menuItem.addSubItem(share_theme, R.drawable.msg_share, getString("ShareTheme", R.string.ShareTheme));
            menuItem.addSubItem(edit_theme, R.drawable.msg_edit, getString("EditThemeColors", R.string.EditThemeColors));
            menuItem.addSubItem(create_theme, R.drawable.msg_palette, getString("CreateNewThemeMenu", R.string.CreateNewThemeMenu));
            menuItem.addSubItem(reset_settings, R.drawable.msg_reset, getString("ThemeResetToDefaults", R.string.ThemeResetToDefaults));

        } else if (currentType == THEME_TYPE_LOGIC || currentType == THEME_TYPE_UTILITIES) {
            simpleActionBar.setTitle(settingsTitleOverride != null ? settingsTitleOverride : org.telegram.messenger.OriGramSettingsStrings.ogText("behavior"));
        } else {
            simpleActionBar.setTitle(getString(R.string.AutoNightTheme));
        }
        if (parentLayout != null && parentLayout.isRightLayout()) {
            simpleActionBar.setBackButtonImage(R.drawable.ic_ab_close);
        }

        simpleActionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    if (onBackPressed(true)) finishFragment();
                } else if (id == create_theme) {
                    createNewTheme();
                } else if (id == share_theme) {
                    Theme.ThemeInfo currentTheme = Theme.getCurrentTheme();
                    Theme.ThemeAccent accent = currentTheme.getAccent(false);
                    if (accent.info == null) {
                        getMessagesController().saveThemeToServer(accent.parentTheme, accent);
                        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.needShareTheme, accent.parentTheme, accent);
                    } else {
                        String link = "https://" + getMessagesController().linkPrefix + "/addtheme/" + accent.info.slug;
                        showDialog(new ShareAlert(getParentActivity(), null, link, false, link, false));
                    }
                } else if (id == edit_theme) {
                    editTheme();
                } else if (id == reset_settings) {
                    if (getParentActivity() == null) {
                        return;
                    }
                    AlertDialog.Builder builder1 = new AlertDialog.Builder(getParentActivity());
                    builder1.setTitle(getString("ThemeResetToDefaultsTitle", R.string.ThemeResetToDefaultsTitle));
                    builder1.setMessage(getString("ThemeResetToDefaultsText", R.string.ThemeResetToDefaultsText));
                    builder1.setPositiveButton(getString("Reset", R.string.Reset), (dialogInterface, i) -> {
                        boolean changed = false;
                        if (setFontSize(AndroidUtilities.isTablet() ? 18 : 16)) {
                            changed = true;
                        }
                        if (setBubbleRadius(17, true)) {
                            changed = true;
                        }
                        if (changed) {
                            if (textSizeRow >= 0) listAdapter.notifyItemChanged(textSizeRow, new Object());
                            if (bubbleRadiusRow >= 0) listAdapter.notifyItemChanged(bubbleRadiusRow, new Object());
                        }
                        if (themesHorizontalListCell != null) {
                            Theme.ThemeInfo themeInfo = Theme.getTheme("Blue");
                            Theme.ThemeInfo currentTheme = Theme.getCurrentTheme();
                            Theme.ThemeAccent accent = themeInfo.themeAccentsMap.get(Theme.DEFALT_THEME_ACCENT_ID);
                            if (accent != null) {
                                Theme.OverrideWallpaperInfo info = new Theme.OverrideWallpaperInfo();
                                info.slug = Theme.DEFAULT_BACKGROUND_SLUG;
                                info.fileName = "Blue_99_wp.jpg";
                                info.originalFileName = "Blue_99_wp.jpg";
                                accent.overrideWallpaper = info;
                                themeInfo.setOverrideWallpaper(info);
                            }
                            if (themeInfo != currentTheme) {
                                themeInfo.setCurrentAccentId(Theme.DEFALT_THEME_ACCENT_ID);
                                Theme.saveThemeAccents(themeInfo, true, false, true, false);
                                themesHorizontalListCell.selectTheme(themeInfo);
                                themesHorizontalListCell.smoothScrollToPosition(0);
                            } else if (themeInfo.currentAccentId != Theme.DEFALT_THEME_ACCENT_ID) {
                                Theme.switchThemeWithReveal(currentTheme, currentType == THEME_TYPE_NIGHT, Theme.DEFALT_THEME_ACCENT_ID, null);
                                listAdapter.notifyItemChanged(themeAccentListRow);
                            } else {
                                Theme.reloadWallpaper(true);
                            }
                        }
                    });
                    builder1.setNegativeButton(getString("Cancel", R.string.Cancel), null);
                    AlertDialog alertDialog = builder1.create();
                    showDialog(alertDialog);
                    TextView button = (TextView) alertDialog.getButton(DialogInterface.BUTTON_POSITIVE);
                    if (button != null) {
                        ThemeBind.textColor(button, Theme.key_text_RedBold);
                    }
                } else if (id == day_night_switch) {
                    SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("themeconfig", Activity.MODE_PRIVATE);
                    String dayThemeName = preferences.getString("lastDayTheme", "Blue");
                    if (Theme.getTheme(dayThemeName) == null || Theme.getTheme(dayThemeName).isDark()) {
                        dayThemeName = "Blue";
                    }
                    String nightThemeName = preferences.getString("lastDarkTheme", "Dark Blue");
                    if (Theme.getTheme(nightThemeName) == null || !Theme.getTheme(nightThemeName).isDark()) {
                        nightThemeName = "Dark Blue";
                    }
                    Theme.ThemeInfo themeInfo = Theme.getActiveTheme();
                    if (dayThemeName.equals(nightThemeName)) {
                        if (themeInfo.isDark() || dayThemeName.equals("Dark Blue") || dayThemeName.equals("Night")) {
                            dayThemeName = "Blue";
                        } else {
                            nightThemeName = "Dark Blue";
                        }
                    }

                    boolean toDark;
                    if (toDark = dayThemeName.equals(themeInfo.getKey())) {
                        themeInfo = Theme.getTheme(nightThemeName);
                    } else {
                        themeInfo = Theme.getTheme(dayThemeName);
                    }

                    int[] pos = new int[2];
                    menuItem.getIconView().getLocationInWindow(pos);
                    pos[0] += menuItem.getIconView().getMeasuredWidth() / 2;
                    pos[1] += menuItem.getIconView().getMeasuredHeight() / 2;
                    NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.needSetDayNightTheme, themeInfo, false, pos, -1, toDark, menuItem.getIconView());
                    updateRows(true);
                    //AndroidUtilities.updateVisibleRows(listView);

                    Theme.turnOffAutoNight(ThemeActivity.this);
                }
            }
        });

        listAdapter = new ListAdapter(context);

        FrameLayout frameLayout = new FrameLayout(context);
        fragmentView = frameLayout;

        listView = new RecyclerListView(context) {
            private View heldOverview;
            private final android.graphics.Rect heldRect = new android.graphics.Rect();

            private void setHeldOverview(View view) {
                if (heldOverview == view) return;
                setHeld(heldOverview, false);
                heldOverview = view;
                setHeld(heldOverview, true);
            }

            private void setHeld(View view, boolean held) {
                if (view instanceof OriGramPreviewLayout.OverviewViewport)
                    ((OriGramPreviewLayout.OverviewViewport) view).setOverviewHeld(held);
                else if (view instanceof org.telegram.ui.Components.OriGramMessageMenuEditor.PassivePreview)
                    ((org.telegram.ui.Components.OriGramMessageMenuEditor.PassivePreview) view).setOverviewHeld(held);
            }

            @Override public boolean dispatchTouchEvent(MotionEvent event) {
                int action = event.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN) {
                    setHeldOverview(null);
                    View row = findChildViewUnder(event.getX(), event.getY());
                    if (row instanceof PersonalizationPreviewCell) {
                        View anchor = ((PersonalizationPreviewCell) row).anchor;
                        if (anchor.getGlobalVisibleRect(heldRect)
                                && heldRect.contains((int) event.getRawX(), (int) event.getRawY())) {
                            setHeldOverview(anchor);
                        }
                    }
                }
                try {
                    return super.dispatchTouchEvent(event);
                } finally {
                    if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) setHeldOverview(null);
                }
            }

            @Override public void onWindowFocusChanged(boolean focused) {
                super.onWindowFocusChanged(focused);
                if (!focused) setHeldOverview(null);
            }

            @Override protected void onDetachedFromWindow() {
                setHeldOverview(null);
                super.onDetachedFromWindow();
            }
        };
        listView.setOnItemLongClickListener((view, position) -> view instanceof PersonalizationPreviewCell);
        if (currentType == THEME_TYPE_LOGIC || currentType == THEME_TYPE_UTILITIES) {
            OriGramSettingsCapsules.install(listView, getResourceProvider(), type -> type != ListAdapter.TYPE_LOGIC_GAP);
        } else {
            listView.setSections();
            listView.setSectionsDrawBackground(true);
        }
        listView.setLayoutManager(layoutManager = new LinearLayoutManager(context, LinearLayoutManager.VERTICAL, false));
        listView.setVerticalScrollBarEnabled(false);
        listView.setAdapter(listAdapter);
        ((DefaultItemAnimator) listView.getItemAnimator()).setDelayAnimations(false);
        frameLayout.addView(listView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        listView.setOnItemClickListener((view, position, x, y) -> {
            if (currentType == THEME_TYPE_LOGIC || currentType == THEME_TYPE_UTILITIES) return; // Capsule children own their own actions.
            if (position == chatAppearancePreviewRow) {
                toggleChatAppearance();
            } else if (position == chatHeaderPreviewRow) {
                openChatHeaderAppearance();
            } else if (position == composerPreviewRow) {
                openComposerAppearance();
            } else if (position == localEmojiRow && currentType == THEME_TYPE_BASIC) {
                showLocalEmojiChoices();
            } else if (position == systemFontRow && currentType == THEME_TYPE_BASIC) {
                showSystemFontChoices();
            } else if (position == iconPackRow && currentType == THEME_TYPE_BASIC) {
                openAppearanceAssets();
            } else if (position == messageMenuEditorRow && currentType == THEME_TYPE_BASIC) {
                openMessageMenuEditor();
            } else if (position == chatListHeaderEditorRow && currentType == THEME_TYPE_BASIC) {
                openSimplePreviewEditor(0);
            } else if (position == mainTabsEditorRow && currentType == THEME_TYPE_BASIC) {
                openSimplePreviewEditor(1);
            } else if (position == drawerEditorRow && currentType == THEME_TYPE_BASIC) {
                openSimplePreviewEditor(2);
            } else if (position == cameraEditorRow && currentType == THEME_TYPE_BASIC) {
                openSimplePreviewEditor(3);
            } else if (position == selectionEditorRow && currentType == THEME_TYPE_BASIC) {
                openSimplePreviewEditor(5);
            } else if (position == mediaPickerEditorRow && currentType == THEME_TYPE_BASIC) {
                openSimplePreviewEditor(4);
            } else if (position == chatListRow && currentType == THEME_TYPE_BASIC) {
                openChatListEditor();
            } else if (position == appIconSystemRow) {
                boolean enabled = !OriGramSystemIconInstaller.isSystemMode();
                OriGramSystemIconInstaller.setSystemMode(enabled);
                if (view instanceof TextCheckCell) {
                    ((TextCheckCell) view).setChecked(enabled);
                }
                if (appIconSelectorRow >= 0) {
                    RecyclerView.ViewHolder holder = listView.findViewHolderForAdapterPosition(appIconSelectorRow);
                    if (holder != null && holder.itemView instanceof AppIconsSelectorCell) {
                        ((AppIconsSelectorCell) holder.itemView).refreshIconSelection();
                    } else {
                        listAdapter.notifyItemChanged(appIconSelectorRow);
                    }
                }
            } else if (position == enableAnimationsRow) {
                SharedPreferences preferences = MessagesController.getGlobalMainSettings();
                boolean animations = preferences.getBoolean("view_animations", true);
                SharedPreferences.Editor editor = preferences.edit();
                editor.putBoolean("view_animations", !animations);
                SharedConfig.setAnimationsEnabled(!animations);
                editor.commit();
                if (view instanceof TextCheckCell) {
                    ((TextCheckCell) view).setChecked(!animations);
                }
            } else if (position == showSecondsRow) {
                SharedConfig.setOriGramSeconds(SharedConfig.SECONDS_CHAT, !SharedConfig.oriGramChatSeconds);
                NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.dialogsNeedReload, true);
                if (view instanceof TextCheckCell) {
                    ((TextCheckCell) view).setChecked(SharedConfig.oriGramChatSeconds);
                }
                refreshChatAppearancePreview();
                for (int account = 0; account < UserConfig.MAX_ACCOUNT_COUNT; account++) {
                    if (UserConfig.getInstance(account).isClientActivated()) {
                        NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.updateInterfaces, MessagesController.UPDATE_MASK_ALL);
                    }
                }
            } else if (position == backgroundRow) {
                presentFragment(new WallpapersListActivity(WallpapersListActivity.TYPE_ALL));
            } else if (position == changeUserColor) {
                presentFragment(new PeerColorActivity(0).startOnName().setOnApplied(this));
            } else if (messageOptions.get(position) != null) {
                MessageOption option = messageOptions.get(position);
                option.set(!option.enabled());
                if (view instanceof TextCheckCell) ((TextCheckCell) view).setChecked(option.enabled());
                if (option == MessageOption.ZALGO) {
                    listAdapter.notifyItemChanged(position);
                }
                if (option == MessageOption.EXACT_COUNTS || option == MessageOption.RELATIVE_SEEN || option == MessageOption.ZALGO) {
                    NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.dialogsNeedReload, true);
                    for (int account = 0; account < UserConfig.MAX_ACCOUNT_COUNT; account++) {
                        if (UserConfig.getInstance(account).isClientActivated()) {
                            NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.updateInterfaces, MessagesController.UPDATE_MASK_ALL);
                        }
                    }
                }
            } else if (position == commentAfterForwardRow) {
                SharedConfig.setCommentAfterForward(!SharedConfig.commentAfterForward());
                if (view instanceof TextCheckCell) {
                    ((TextCheckCell) view).setChecked(SharedConfig.commentAfterForward());
                }
            } else if (position == sendByEnterRow) {
                SharedPreferences preferences = MessagesController.getGlobalMainSettings();
                boolean send = preferences.getBoolean("send_by_enter", false);
                SharedPreferences.Editor editor = preferences.edit();
                editor.putBoolean("send_by_enter", !send);
                editor.commit();
                if (view instanceof TextCheckCell) {
                    ((TextCheckCell) view).setChecked(!send);
                }
            } else if (position == raiseToSpeakRow) {
                SharedConfig.toggleRaiseToSpeak();
                if (view instanceof TextCheckCell) {
                    ((TextCheckCell) view).setChecked(SharedConfig.raiseToSpeak);
                }
            } else if (position == nextMediaTapRow) {
                SharedConfig.toggleNextMediaTap();
                if (view instanceof TextCheckCell) {
                    ((TextCheckCell) view).setChecked(SharedConfig.nextMediaTap);
                }
            } else if (position == raiseToListenRow) {
                SharedConfig.toggleRaiseToListen();
                if (view instanceof TextCheckCell) {
                    ((TextCheckCell) view).setChecked(SharedConfig.raiseToListen);
                }
                if (!SharedConfig.raiseToListen && raiseToSpeakRow != -1) {
                    for (int i = 0; i < listView.getChildCount(); ++i) {
                        View child = listView.getChildAt(i);
                        if (child instanceof TextCheckCell && listView.getChildAdapterPosition(child) == raiseToSpeakRow) {
                            ((TextCheckCell) child).setChecked(false);
                        }
                    }
                }
                updateRows(false);
            } else if (position == pauseOnRecordRow) {
                SharedConfig.togglePauseMusicOnRecord();
                if (view instanceof TextCheckCell) {
                    ((TextCheckCell) view).setChecked(SharedConfig.pauseMusicOnRecord);
                }
            } else if (position == pauseOnMediaRow) {
                SharedConfig.togglePauseMusicOnMedia();
                if (view instanceof TextCheckCell) {
                    ((TextCheckCell) view).setChecked(SharedConfig.pauseMusicOnMedia);
                }
            } else if (position == distanceRow) {
                if (getParentActivity() == null) {
                    return;
                }
                AtomicReference<Dialog> dialogRef = new AtomicReference<>();

                LinearLayout linearLayout = new LinearLayout(context);
                linearLayout.setOrientation(LinearLayout.VERTICAL);

                CharSequence[] items = new CharSequence[]{
                    getString("DistanceUnitsAutomatic", R.string.DistanceUnitsAutomatic),
                    getString("DistanceUnitsKilometers", R.string.DistanceUnitsKilometers),
                    getString("DistanceUnitsMiles", R.string.DistanceUnitsMiles)
                };

                for (int i = 0; i < items.length; ++i) {
                    final int index = i;
                    RadioColorCell cell = new RadioColorCell(getParentActivity());
                    cell.setPadding(dp(4), 0, dp(4), 0);
                    cell.setCheckColor(Theme.getColor(Theme.key_radioBackground), Theme.getColor(Theme.key_dialogRadioBackgroundChecked));
                    cell.setTextAndValue(items[index], index == SharedConfig.distanceSystemType);
                    ThemeBind.selectorBackground(cell, Theme.createSelectorDrawable(Theme.getColor(Theme.key_listSelector), Theme.RIPPLE_MASK_ALL), null, ThemeBind.of(Theme.key_listSelector));
                    linearLayout.addView(cell);
                    cell.setOnClickListener(v -> {
                        SharedConfig.setDistanceSystemType(index);
                        updateDistance = true;
                        RecyclerView.ViewHolder holder = listView.findViewHolderForAdapterPosition(distanceRow);
                        if (holder != null) {
                            listAdapter.onBindViewHolder(holder, distanceRow);
                        }
                        dialogRef.get().dismiss();
                    });
                }

                Dialog dialog = new AlertDialog.Builder(getParentActivity())
                        .setTitle(getString("DistanceUnitsTitle", R.string.DistanceUnitsTitle))
                        .setView(linearLayout)
                        .setNegativeButton(getString("Cancel", R.string.Cancel), null)
                        .create();
                dialogRef.set(dialog);
                showDialog(dialog);
            } else if (position == searchEngineRow) {
                if (getParentActivity() == null) {
                    return;
                }
                AtomicReference<Dialog> dialogRef = new AtomicReference<>();

                LinearLayout linearLayout = new LinearLayout(context);
                linearLayout.setOrientation(LinearLayout.VERTICAL);

                ArrayList<SearchEngine> searchEngines = SearchEngine.getSearchEngines();
                CharSequence[] items = new CharSequence[ searchEngines.size() ];

                for (int i = 0; i < items.length; ++i) {
                    final SearchEngine engine = searchEngines.get(i);
                    items[i] = engine.name;

                    final int index = i;
                    RadioColorCell cell = new RadioColorCell(getParentActivity());
                    cell.setPadding(dp(4), 0, dp(4), 0);
                    cell.setCheckColor(Theme.getColor(Theme.key_radioBackground), Theme.getColor(Theme.key_dialogRadioBackgroundChecked));
                    cell.setTextAndValue(items[index], index == SharedConfig.searchEngineType);
                    ThemeBind.selectorBackground(cell, Theme.createSelectorDrawable(Theme.getColor(Theme.key_listSelector), Theme.RIPPLE_MASK_ALL), null, ThemeBind.of(Theme.key_listSelector));
                    linearLayout.addView(cell);
                    cell.setOnClickListener(v -> {
                        SharedConfig.setSearchEngineType(index);
                        updateSearchEngine = true;
                        RecyclerView.ViewHolder holder = listView.findViewHolderForAdapterPosition(searchEngineRow);
                        if (holder != null) {
                            listAdapter.onBindViewHolder(holder, searchEngineRow);
                        }
                        dialogRef.get().dismiss();
                    });
                }

                Dialog dialog = new AlertDialog.Builder(getParentActivity())
                        .setTitle(getString(R.string.SearchEngine))
                        .setView(linearLayout)
                        .setNegativeButton(getString("Cancel", R.string.Cancel), null)
                        .create();
                dialogRef.set(dialog);
                showDialog(dialog);
            } else if (position == bluetoothScoRow) {
                if (getParentActivity() == null) {
                    return;
                }
                AtomicReference<Dialog> dialogRef = new AtomicReference<>();

                LinearLayout linearLayout = new LinearLayout(context);
                linearLayout.setOrientation(LinearLayout.VERTICAL);

                RadioColorCell cell = new RadioColorCell(getParentActivity());
                cell.setPadding(dp(4), 0, dp(4), 0);
                cell.setCheckColor(Theme.getColor(Theme.key_radioBackground), Theme.getColor(Theme.key_dialogRadioBackgroundChecked));
                cell.setTextAndValue(getString(R.string.MicrophoneForVoiceMessagesBuiltIn), !SharedConfig.recordViaSco);
                ThemeBind.selectorBackground(cell, Theme.createSelectorDrawable(Theme.getColor(Theme.key_listSelector), Theme.RIPPLE_MASK_ALL), null, ThemeBind.of(Theme.key_listSelector));
                linearLayout.addView(cell);
                cell.setOnClickListener(v -> {
                    SharedConfig.recordViaSco = false;
                    SharedConfig.saveConfig();
                    updateRecordViaSco = true;
                    dialogRef.get().dismiss();

                    RecyclerView.ViewHolder holder = listView.findViewHolderForAdapterPosition(bluetoothScoRow);
                    if (holder != null) {
                        listAdapter.onBindViewHolder(holder, bluetoothScoRow);
                    }
                });

                cell = new RadioColorCell(getParentActivity());
                cell.setPadding(dp(4), 0, dp(4), 0);
                cell.setCheckColor(Theme.getColor(Theme.key_radioBackground), Theme.getColor(Theme.key_dialogRadioBackgroundChecked));
                cell.setTextAndText2AndValue(getString(R.string.MicrophoneForVoiceMessagesScoIfConnected), getString(R.string.MicrophoneForVoiceMessagesScoHint), SharedConfig.recordViaSco);
                ThemeBind.selectorBackground(cell, Theme.createSelectorDrawable(Theme.getColor(Theme.key_listSelector), Theme.RIPPLE_MASK_ALL), null, ThemeBind.of(Theme.key_listSelector));
                linearLayout.addView(cell);
                cell.setOnClickListener(v -> {
                    PermissionRequest.ensurePermission(R.raw.permission_request_microphone, R.string.PermissionNoBluetoothWithHint, Manifest.permission.BLUETOOTH_CONNECT, granted -> {
                        if (!granted) {
                            SharedConfig.recordViaSco = false;
                            SharedConfig.saveConfig();
                            updateRecordViaSco = true;
                            dialogRef.get().dismiss();

                            if (listView != null && listView.isAttachedToWindow()) {
                                RecyclerView.ViewHolder holder = listView.findViewHolderForAdapterPosition(bluetoothScoRow);
                                if (holder != null) {
                                    listAdapter.onBindViewHolder(holder, bluetoothScoRow);
                                }
                            }
                        }
                    });

                    SharedConfig.recordViaSco = true;
                    SharedConfig.saveConfig();
                    updateRecordViaSco = true;
                    dialogRef.get().dismiss();

                    RecyclerView.ViewHolder holder = listView.findViewHolderForAdapterPosition(bluetoothScoRow);
                    if (holder != null) {
                        listAdapter.onBindViewHolder(holder, bluetoothScoRow);
                    }
                });

                Dialog dialog = new AlertDialog.Builder(getParentActivity())
                        .setTitle(getString(R.string.MicrophoneForVoiceMessages))
                        .setView(linearLayout)
                        .setNegativeButton(getString("Cancel", R.string.Cancel), null)
                        .create();
                dialogRef.set(dialog);
                showDialog(dialog);
            } else if (position == directShareRow) {
                SharedConfig.toggleDirectShare();
                if (view instanceof TextCheckCell) {
                    ((TextCheckCell) view).setChecked(SharedConfig.directShare);
                }
            } else if (position == contactsReimportRow) {
                //not implemented
            } else if (position == contactsSortRow) {
                if (getParentActivity() == null) {
                    return;
                }
                AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity());
                builder.setTitle(getString("SortBy", R.string.SortBy));
                builder.setItems(new CharSequence[]{
                        getString("Default", R.string.Default),
                        getString("SortFirstName", R.string.SortFirstName),
                        getString("SortLastName", R.string.SortLastName)
                }, (dialog, which) -> {
                    SharedPreferences preferences = MessagesController.getGlobalMainSettings();
                    SharedPreferences.Editor editor = preferences.edit();
                    editor.putInt("sortContactsBy", which);
                    editor.commit();
                    if (listAdapter != null) {
                        listAdapter.notifyItemChanged(position);
                    }
                });
                builder.setNegativeButton(getString("Cancel", R.string.Cancel), null);
                showDialog(builder.create());
            } else if (position == nightThemeRow) {
                if (LocaleController.isRTL && x <= dp(76) || !LocaleController.isRTL && x >= view.getMeasuredWidth() - dp(76)) {
                    NotificationsCheckCell checkCell = (NotificationsCheckCell) view;
                    if (Theme.selectedAutoNightType == Theme.AUTO_NIGHT_TYPE_NONE) {
                        Theme.setAutoNightType(Theme.AUTO_NIGHT_TYPE_AUTOMATIC);
                        checkCell.setChecked(true);
                    } else {
                        Theme.setAutoNightType(Theme.AUTO_NIGHT_TYPE_NONE);
                        checkCell.setChecked(false);
                    }
                    Theme.saveAutoNightThemeConfig();
                    Theme.checkAutoNightThemeConditions(true);
                    boolean enabled = Theme.selectedAutoNightType != Theme.AUTO_NIGHT_TYPE_NONE;
                    String value = enabled ? Theme.getCurrentNightThemeName() : getString("AutoNightThemeOff", R.string.AutoNightThemeOff);
                    if (enabled) {
                        String type;
                        if (Theme.selectedAutoNightType == Theme.AUTO_NIGHT_TYPE_SCHEDULED) {
                            type = getString("AutoNightScheduled", R.string.AutoNightScheduled);
                        } else if (Theme.selectedAutoNightType == Theme.AUTO_NIGHT_TYPE_SYSTEM) {
                            type = getString("AutoNightSystemDefault", R.string.AutoNightSystemDefault);
                        } else {
                            type = getString("AutoNightAdaptive", R.string.AutoNightAdaptive);
                        }
                        value = type + " " + value;
                    }
                    checkCell.setTextAndValueAndIconAndCheck(getString("AutoNightTheme", R.string.AutoNightTheme), value, R.drawable.menu_night_mode_24, enabled, 0, false, true);
                } else {
                    presentFragment(new ThemeActivity(THEME_TYPE_NIGHT));
                }
            } else if (position == browserRow) {
                if (LocaleController.isRTL && x <= dp(76) || !LocaleController.isRTL && x >= view.getMeasuredWidth() - dp(76)) {
                    NotificationsCheckCell checkCell = (NotificationsCheckCell) view;
                    getMessagesController().toggleWebBrowserInAppEnabled();
                    final boolean inAppBrowserEnabled = getMessagesController().isWebBrowserInAppEnabled();
                    checkCell.setChecked(inAppBrowserEnabled);
                } else {
                    presentFragment(new WebBrowserSettings(null));
                }
            } else if (position == nightDisabledRow) {
                if (Theme.selectedAutoNightType == Theme.AUTO_NIGHT_TYPE_NONE) {
                    return;
                }
                Theme.setAutoNightType(Theme.AUTO_NIGHT_TYPE_NONE);
                updateRows(true);
                Theme.checkAutoNightThemeConditions();
            } else if (position == nightScheduledRow) {
                if (Theme.selectedAutoNightType == Theme.AUTO_NIGHT_TYPE_SCHEDULED) {
                    return;
                }
                Theme.setAutoNightType(Theme.AUTO_NIGHT_TYPE_SCHEDULED);
                if (Theme.autoNightScheduleByLocation) {
                    updateSunTime(null, true);
                }
                updateRows(true);
                Theme.checkAutoNightThemeConditions();
            } else if (position == nightAutomaticRow) {
                if (Theme.selectedAutoNightType == Theme.AUTO_NIGHT_TYPE_AUTOMATIC) {
                    return;
                }
                Theme.setAutoNightType(Theme.AUTO_NIGHT_TYPE_AUTOMATIC);
                updateRows(true);
                Theme.checkAutoNightThemeConditions();
            } else if (position == nightSystemDefaultRow) {
                if (Theme.selectedAutoNightType == Theme.AUTO_NIGHT_TYPE_SYSTEM) {
                    return;
                }
                Theme.setAutoNightType(Theme.AUTO_NIGHT_TYPE_SYSTEM);
                updateRows(true);
                Theme.checkAutoNightThemeConditions();
            } else if (position == scheduleLocationRow) {
                Theme.autoNightScheduleByLocation = !Theme.autoNightScheduleByLocation;
                TextCheckCell checkCell = (TextCheckCell) view;
                checkCell.setChecked(Theme.autoNightScheduleByLocation);
                updateRows(true);
                if (Theme.autoNightScheduleByLocation) {
                    updateSunTime(null, true);
                }
                Theme.checkAutoNightThemeConditions();
            } else if (position == scheduleFromRow || position == scheduleToRow) {
                if (getParentActivity() == null) {
                    return;
                }
                int currentHour;
                int currentMinute;
                if (position == scheduleFromRow) {
                    currentHour = Theme.autoNightDayStartTime / 60;
                    currentMinute = (Theme.autoNightDayStartTime - currentHour * 60);
                } else {
                    currentHour = Theme.autoNightDayEndTime / 60;
                    currentMinute = (Theme.autoNightDayEndTime - currentHour * 60);
                }
                final TextSettingsCell cell = (TextSettingsCell) view;
                TimePickerDialog dialog = new TimePickerDialog(getParentActivity(), (view1, hourOfDay, minute) -> {
                    int time = hourOfDay * 60 + minute;
                    if (position == scheduleFromRow) {
                        Theme.autoNightDayStartTime = time;
                        cell.setTextAndValue(getString("AutoNightFrom", R.string.AutoNightFrom), String.format("%02d:%02d", hourOfDay, minute), true);
                    } else {
                        Theme.autoNightDayEndTime = time;
                        cell.setTextAndValue(getString("AutoNightTo", R.string.AutoNightTo), String.format("%02d:%02d", hourOfDay, minute), true);
                    }
                }, currentHour, currentMinute, true);
                showDialog(dialog);
            } else if (position == scheduleUpdateLocationRow) {
                updateSunTime(null, true);
            } else if (position == createNewThemeRow) {
                // The personalization row has two independent clickable children.
                if (currentType != THEME_TYPE_BASIC) createNewTheme();
            } else if (position == editThemeRow) {
                editTheme();
            } else if (position == stickersRow) {
                presentFragment(new StickersActivity(MediaDataController.TYPE_IMAGE, null));
            } else if (position == speechRow) {
                presentFragment(new SpeechSettingsActivity());
            } else if (position == liteModeRow) {
                presentFragment(new LiteModeSettingsActivity());
            }
        });
        if (currentType == THEME_TYPE_BASIC) {
            DefaultItemAnimator itemAnimator = new DefaultItemAnimator();
            itemAnimator.setDurations(350);
            itemAnimator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
            itemAnimator.setDelayAnimations(false);
            itemAnimator.setSupportsChangeAnimations(false);
            listView.setItemAnimator(itemAnimator);
        }

        return fragmentView;
    }

    @Override
    protected RecyclerListView getListViewForSimpleGlass() {
        return listView;
    }

    @Override
    public boolean isSupportEdgeToEdge() {
        return true;
    }

    private void editTheme() {
        Theme.ThemeInfo currentTheme = Theme.getCurrentTheme();
        Theme.ThemeAccent accent = currentTheme.getAccent(false);
        presentFragment(new ThemePreviewActivity(currentTheme, false, ThemePreviewActivity.SCREEN_TYPE_ACCENT_COLOR, accent.id >= 100, currentType == THEME_TYPE_NIGHT));
    }

    private String themeShareExportLabel() {
        return "ru".equals(org.telegram.messenger.OriGramSettingsStrings.language()) ? "Экспорт" : getString(R.string.ExportTheme);
    }

    private String themeShareLinkLabel() {
        return "ru".equals(org.telegram.messenger.OriGramSettingsStrings.language()) ? "Ссылка" : getString(R.string.ThemeSetUrl);
    }

    private void showThemeShare(Theme.ThemeInfo themeInfo) {
        Activity activity = getParentActivity();
        if (activity == null) return;
        if (themeInfo.info != null && !TextUtils.isEmpty(themeInfo.info.slug)) {
            String link = "https://" + getMessagesController().linkPrefix + "/addtheme/" + themeInfo.info.slug;
            ShareAlert alert = new ShareAlert(activity, null, link, false, link, false);
            alert.setThemeShareActions(themeShareExportLabel(), () -> exportThemeFile(themeInfo),
                    themeInfo.info.creator ? themeShareLinkLabel() : null,
                    themeInfo.info.creator ? () -> presentFragment(new ThemeSetUrlActivity(themeInfo, null, false)) : null);
            showDialog(alert);
        } else if (themeInfo.pathToFile == null) {
            // Built-in themes have no server link; share the actual theme file.
            exportThemeFile(themeInfo);
        } else {
            // A local theme can be exported without publishing it to Telegram.
            boolean canSetLink = themeInfo.info != null && themeInfo.info.creator;
            boolean canPublish = themeInfo.info == null;
            AlertDialog.Builder builder = new AlertDialog.Builder(activity);
            builder.setItems(new CharSequence[]{
                    canPublish ? getString(R.string.ShareFile) : null,
                    themeShareExportLabel(),
                    canSetLink ? themeShareLinkLabel() : null
            }, new int[]{R.drawable.msg_share, R.drawable.msg_shareout, R.drawable.msg_link}, (dialog, which) -> {
                if (getParentActivity() == null) return;
                if (which == 0 && canPublish) {
                    getMessagesController().saveThemeToServer(themeInfo, null);
                    NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.needShareTheme, themeInfo, null);
                } else if (which == 1) {
                    exportThemeFile(themeInfo);
                } else if (which == 2 && canSetLink) {
                    presentFragment(new ThemeSetUrlActivity(themeInfo, null, false));
                }
            });
            showDialog(builder.create());
        }
    }

    private static String iconPackName(int pack) {
        switch (pack) {
            case org.telegram.messenger.OriGramIconPacks.NATIVE:
                return org.telegram.messenger.OriGramSettingsStrings.ogText("icon_pack_native");
            case org.telegram.messenger.OriGramIconPacks.SOLAR:
                return "Solar";
            default:
                return "Tabler";
        }
    }

    private void showIconPackChoices() {
        Activity activity = getParentActivity();
        if (activity == null) return;
        int[] packs = {
                org.telegram.messenger.OriGramIconPacks.NATIVE,
                org.telegram.messenger.OriGramIconPacks.TABLER,
                org.telegram.messenger.OriGramIconPacks.SOLAR
        };
        int requested = org.telegram.messenger.OriGramIconPacks.getRequestedPack();
        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(12), dp(12), dp(12), dp(8));
        TextView title = new TextView(activity);
        title.setText(org.telegram.messenger.OriGramSettingsStrings.ogText("icon_pack_title"));
        title.setTextSize(17);
        title.setTypeface(AndroidUtilities.bold());
        title.setGravity(Gravity.CENTER);
        ThemeBind.textColor(title, Theme.key_dialogTextBlack, getResourceProvider());
        content.addView(title, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 6));
        TextView subtitle = new TextView(activity);
        subtitle.setText(iconApplyHint());
        subtitle.setTextSize(13);
        subtitle.setGravity(Gravity.CENTER);
        ThemeBind.textColor(subtitle, Theme.key_dialogTextGray2, getResourceProvider());
        content.addView(subtitle, LayoutHelper.createLinear(-1, -2, 4, 0, 4, 10));
        androidx.core.widget.NestedScrollView scroll = new androidx.core.widget.NestedScrollView(activity);
        scroll.setFillViewport(false);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setNestedScrollingEnabled(false);
        scroll.addView(content, new FrameLayout.LayoutParams(-1, -2));
        BottomSheet sheet = new BottomSheet.Builder(activity, false, getResourceProvider())
                .setCustomView(scroll).create();
        sheet.setOriGramDragHandle(true);
        sheet.setOriGramModalHostRequested(true);
        sheet.setApplyBottomPadding(false);
        sheet.setOriGramNavigationScroll(scroll);
        for (int pack : packs) {
            TextView choice = new org.telegram.ui.Components.OriGramPressMotion.Text(activity);
            boolean selected = pack == requested;
            choice.setText(iconPackName(pack));
            choice.setTextSize(15);
            choice.setTypeface(AndroidUtilities.bold());
            choice.setGravity(Gravity.CENTER);
            choice.setMinimumHeight(dp(48));
            choice.setPadding(dp(8), dp(8), dp(8), dp(8));
            choice.setSelected(selected);
            ThemeBind.textColor(choice, selected ? Theme.key_featuredStickers_addButton
                    : Theme.key_windowBackgroundWhiteBlackText, getResourceProvider());
            int base = OriGramSettingsCapsules.controlSurfaceColor(getResourceProvider());
            choice.setBackground(Theme.createSimpleSelectorRoundRectDrawable(dp(16), base,
                    getThemedColor(Theme.key_listSelector), 0xff000000));
            content.addView(choice, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 6));
            choice.setOnClickListener(v -> {
                sheet.dismiss();
                if (pack == org.telegram.messenger.OriGramIconPacks.getRequestedPack()) return;
                org.telegram.messenger.OriGramIconPacks.setSelectedPack(activity, pack);
                refreshAppearanceAssets();
            });
        }
        Runnable refreshPreview = addCustomUiIconPackPreview(activity, content, sheet);
        LinearLayout layerList = new LinearLayout(activity);
        layerList.setOrientation(LinearLayout.VERTICAL);
        content.addView(layerList, LayoutHelper.createLinear(-1, -2));
        populateIconPackLayers(activity, layerList, sheet, refreshPreview);
        refreshPreview.run();
        addCustomUiIconPackButton(activity, content, ogText("icon_pack_create"), () -> {
            sheet.dismiss(); createCustomUiIconPack();
        });
        addCustomUiIconPackButton(activity, content, ogText("icon_pack_import"), () -> {
            sheet.dismiss();
            if (customUiIconPackBusy) return;
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            try {
                startActivityForResult(intent, REQUEST_CUSTOM_UI_ICON_PACK);
            } catch (Exception e) {
                FileLog.e(e);
                showCustomUiIconPackResult(ogText("icon_pack_import_failed"));
            }
        });
        showDialog(sheet);
    }

    private static final int REQUEST_CUSTOM_UI_ICON_PACK = 19413;
    private static final int REQUEST_EXPORT_UI_ICON_PACK = 19414;
    private String pendingIconExport;
    private boolean customUiIconPackBusy;
    private boolean applyingIconPack;

    private String iconApplyHint() {
        return fontText("Изменения сохранены.", "Changes saved.");
    }

    private TextView addCustomUiIconPackButton(Activity activity, LinearLayout content, String label, Runnable action) {
        TextView button = new org.telegram.ui.Components.OriGramPressMotion.Text(activity);
        button.setText(label);
        button.setTextSize(15);
        button.setTypeface(AndroidUtilities.bold());
        button.setGravity(Gravity.CENTER);
        button.setMinimumHeight(dp(48));
        button.setPadding(dp(8), dp(8), dp(8), dp(8));
        ThemeBind.textColor(button, Theme.key_dialogTextBlack, getResourceProvider());
        button.setBackground(Theme.createSimpleSelectorRoundRectDrawable(dp(16),
                getThemedColor(Theme.key_windowBackgroundGray), getThemedColor(Theme.key_listSelector), 0xff000000));
        content.addView(button, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 6));
        button.setEnabled(!customUiIconPackBusy);
        button.setOnClickListener(v -> action.run());
        return button;
    }

    private void populateIconPackLayers(Activity activity, LinearLayout content, BottomSheet sheet, Runnable refreshPreview) {
        content.removeAllViews();
        Runnable refresh = () -> {
            populateIconPackLayers(activity, content, sheet, refreshPreview);
            refreshPreview.run();
        };
        java.util.List<org.telegram.messenger.OriGramIconStack.Layer> layers =
                org.telegram.messenger.OriGramCustomIconPack.getRequestedLayers();
        if (!layers.isEmpty()) {
            TextView heading = new TextView(activity);
            heading.setText(ogText("icon_pack_priority") + (layers.size() > 1 ? "\n" + ogText("icon_pack_drag") : ""));
            heading.setGravity(Gravity.CENTER);
            heading.setTextSize(13);
            ThemeBind.textColor(heading, Theme.key_dialogTextGray2, getResourceProvider());
            content.addView(heading, LayoutHelper.createLinear(-1, -2, 4, 8, 4, 6));
        }
        for (int i = 0; i < layers.size(); i++) {
            org.telegram.messenger.OriGramIconStack.Layer layer = layers.get(i);
            final int index = i;
            TextView row = addCustomUiIconPackButton(activity, content, (i + 1) + ". " + layer.name + " · "
                    + ogText(layer.enabled ? "icon_pack_enabled" : "icon_pack_disabled"), () -> {
                if (customUiIconPackBusy) return;
                sheet.dismiss();
                showCustomUiIconPackActions(layer, index, layers.size());
            });
            if (layers.size() > 1) attachIconPackDrag(row, sheet, layer.generation, refresh);
        }
    }

    private Runnable addCustomUiIconPackPreview(Activity activity, LinearLayout content, BottomSheet sheet) {
        TextView heading = new TextView(activity);
        heading.setText(ogText("icon_pack_preview"));
        heading.setGravity(Gravity.CENTER);
        heading.setTextSize(13);
        ThemeBind.textColor(heading, Theme.key_dialogTextGray2, getResourceProvider());
        content.addView(heading, LayoutHelper.createLinear(-1, -2, 4, 8, 4, 6));
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        row.setBackground(Theme.createRoundRectDrawable(dp(16), getThemedColor(Theme.key_windowBackgroundGray)));
        int[] ids = {R.drawable.msg_search, R.drawable.msg_camera, R.drawable.msg_copy,
                R.drawable.msg_forward, R.drawable.msg_edit, R.drawable.msg_delete};
        ImageView[] views = new ImageView[ids.length];
        for (int i = 0; i < ids.length; i++) {
            ImageView image = new ImageView(activity);
            image.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            image.setPadding(dp(6), dp(12), dp(6), dp(12));
            image.setColorFilter(getThemedColor(Theme.key_dialogTextBlack));
            row.addView(image, new LinearLayout.LayoutParams(0, dp(52), 1f));
            views[i] = image;
        }
        content.addView(row, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 6));
        Context app = activity.getApplicationContext();
        final int[] revision = {0};
        return () -> {
            final int request = ++revision[0];
            new Thread(() -> {
                try {
                    Drawable[] icons = org.telegram.messenger.OriGramCustomIconPack.preview(app, ids);
                    AndroidUtilities.runOnUIThread(() -> {
                        if (request != revision[0] || getParentActivity() != activity || activity.isFinishing() || !sheet.isShowing()) return;
                        for (int i = 0; i < icons.length; i++) views[i].setImageDrawable(icons[i]);
                    });
                } catch (Exception e) { FileLog.e(e); }
            }, "OriGramIconPreview").start();
        };
    }

    private static final class IconPackDrag {
        final String generation;
        IconPackDrag(String generation) { this.generation = generation; }
    }

    @SuppressWarnings("deprecation")
    private void attachIconPackDrag(TextView row, BottomSheet sheet, String generation, Runnable refresh) {
        row.setOnLongClickListener(v -> {
            if (customUiIconPackBusy) return false;
            if (sheet == null && appearanceAssetsEditor != null) appearanceAssetsEditor.panel.claimChildDrag();
            IconPackDrag state = new IconPackDrag(generation);
            View.DragShadowBuilder shadow = new View.DragShadowBuilder(v);
            return android.os.Build.VERSION.SDK_INT >= 24
                    ? v.startDragAndDrop(null, shadow, state, 0)
                    : v.startDrag(null, shadow, state, 0);
        });
        row.setOnDragListener((v, event) -> {
            Object state = event.getLocalState();
            if (!(state instanceof IconPackDrag)) return false;
            String from = ((IconPackDrag) state).generation;
            switch (event.getAction()) {
                case android.view.DragEvent.ACTION_DRAG_STARTED:
                    return !customUiIconPackBusy;
                case android.view.DragEvent.ACTION_DRAG_ENTERED:
                    if (!generation.equals(from)) v.setAlpha(0.55f);
                    return true;
                case android.view.DragEvent.ACTION_DRAG_EXITED:
                case android.view.DragEvent.ACTION_DRAG_ENDED:
                    v.setAlpha(1f);
                    return true;
                case android.view.DragEvent.ACTION_DRAG_LOCATION:
                    return true;
                case android.view.DragEvent.ACTION_DROP:
                    v.setAlpha(1f);
                    if (!generation.equals(from) && !customUiIconPackBusy) {
                        moveCustomUiIconPack(from, generation, sheet, refresh);
                    }
                    return true;
                default: return false;
            }
        });
    }

    private void moveCustomUiIconPack(String generation, String target, BottomSheet sheet, Runnable refresh) {
        Activity activity = getParentActivity();
        if (activity == null || customUiIconPackBusy) return;
        Context app = activity.getApplicationContext();
        customUiIconPackBusy = true;
        new Thread(() -> {
            boolean success = false;
            try {
                org.telegram.messenger.OriGramCustomIconPack.move(app, generation, target);
                success = true;
            } catch (Exception e) { FileLog.e(e); }
            final boolean moved = success;
            AndroidUtilities.runOnUIThread(() -> {
                customUiIconPackBusy = false;
                if (getParentActivity() != activity || activity.isFinishing()) return;
                refreshAppearanceAssets();
                if (sheet != null && !sheet.isShowing()) return;
                if (moved) {
                    if (sheet != null) refresh.run();
                } else showCustomUiIconPackResult(ogText("icon_pack_import_failed"));
            });
        }, "OriGramIconReorder").start();
    }
    private void showCustomUiIconPackActions(org.telegram.messenger.OriGramIconStack.Layer layer, int index, int count) {
        Activity activity = getParentActivity();
        if (activity == null || customUiIconPackBusy) return;
        java.util.ArrayList<CharSequence> labels = new java.util.ArrayList<>();
        java.util.ArrayList<Integer> actions = new java.util.ArrayList<>();
        labels.add(ogText(layer.enabled ? "icon_pack_disable" : "icon_pack_enable")); actions.add(0);
        if (index > 0) { labels.add(ogText("icon_pack_up")); actions.add(1); }
        if (index + 1 < count) { labels.add(ogText("icon_pack_down")); actions.add(2); }
        if (org.telegram.messenger.OriGramCustomIconPack.canExport(activity, layer.generation)) {
            labels.add(ogText("icon_pack_export")); actions.add(4);
        }
        if (org.telegram.messenger.OriGramCustomIconPack.canExport(activity, layer.generation)) {
            labels.add(ogText("icon_pack_edit")); actions.add(5);
        }
        labels.add(ogText("icon_pack_remove")); actions.add(3);
        showDialog(new AlertDialog.Builder(activity).setTitle(layer.name)
                .setItems(labels.toArray(new CharSequence[0]), (dialog, which) -> {
                    int action = actions.get(which);
                    if (action == 3) {
                        AndroidUtilities.runOnUIThread(() -> showDialog(new AlertDialog.Builder(activity)
                                .setTitle(layer.name).setMessage(ogText("icon_pack_remove_confirm"))
                                .setNegativeButton(getString(R.string.Cancel), null)
                                .setPositiveButton(getString(R.string.OK), (d, w) -> changeCustomUiIconPack(null, layer.generation, action)).create()));
                    } else if (action == 4) {
                        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                        intent.addCategory(Intent.CATEGORY_OPENABLE);
                        intent.setType("application/octet-stream");
                        intent.putExtra(Intent.EXTRA_TITLE, "icon-pack.icons");
                        pendingIconExport = layer.generation;
                        try { startActivityForResult(intent, REQUEST_EXPORT_UI_ICON_PACK); }
                        catch (Exception e) {
                            pendingIconExport = null;
                            FileLog.e(e);
                            showCustomUiIconPackResult(ogText("icon_pack_export_failed"));
                        }
                    } else if (action == 5) {
                        AndroidUtilities.runOnUIThread(() -> showCustomIconCatalog(layer));
                    } else changeCustomUiIconPack(null, layer.generation, action);
                }).create());
    }

    private void exportCustomUiIconPack(String generation, android.net.Uri uri) {
        Activity activity = getParentActivity();
        if (activity == null || customUiIconPackBusy) return;
        Context app = activity.getApplicationContext();
        customUiIconPackBusy = true;
        new Thread(() -> {
            boolean success = false;
            try {
                try (java.io.OutputStream output = app.getContentResolver().openOutputStream(uri, "w")) {
                    if (output == null) throw new java.io.IOException("Cannot open destination");
                    org.telegram.messenger.OriGramCustomIconPack.export(app, generation, output);
                }
                success = true;
            } catch (Exception e) { FileLog.e(e); }
            final boolean exported = success;
            AndroidUtilities.runOnUIThread(() -> {
                customUiIconPackBusy = false;
                if (getParentActivity() != activity || activity.isFinishing()) return;
                refreshAppearanceAssets();
                showCustomUiIconPackResult(ogText(exported ? "icon_pack_export_done" : "icon_pack_export_failed"));
            });
        }, "OriGramIconExport").start();
    }

    private void importCustomUiIconPack(android.net.Uri uri) {
        changeCustomUiIconPack(uri, null, -1);
    }

    private void changeCustomUiIconPack(android.net.Uri uri, String generation, int action) {
        Activity activity = getParentActivity();
        if (activity == null || customUiIconPackBusy) return;
        Context app = activity.getApplicationContext();
        customUiIconPackBusy = true;
        refreshAppearanceAssets();
        new Thread(() -> {
            String result;
            try {
                if (uri == null) {
                    org.telegram.messenger.OriGramCustomIconPack.edit(app, generation, action);
                    result = iconApplyHint();
                } else {
                    try (java.io.InputStream input = app.getContentResolver().openInputStream(uri)) {
                        if (input == null) throw new java.io.IOException("Cannot open icon pack");
                        org.telegram.messenger.OriGramCustomIconPack.ImportResult installed =
                                org.telegram.messenger.OriGramCustomIconPack.install(app, input);
                        result = installed.name + "\n" + ogText("icon_pack_imported_count") + ": " + installed.supported
                                + " · " + ogText("icon_pack_skipped_count") + ": " + installed.skipped + "\n" + iconApplyHint();
                    }
                }
            } catch (Exception e) {
                FileLog.e(e);
                result = ogText("icon_pack_import_failed");
            }
            final String message = result;
            AndroidUtilities.runOnUIThread(() -> {
                customUiIconPackBusy = false;
                if (getParentActivity() != activity || activity.isFinishing()) return;
                refreshAppearanceAssets();
                showCustomUiIconPackResult(message);
            });
        }, "OriGramIconImport").start();
    }

    private static final int REQUEST_EDIT_UI_ICON = 19415;
    private String pendingIconEditGeneration, pendingIconEditName;

    private void createCustomUiIconPack() {
        Activity activity = getParentActivity();
        if (activity == null || customUiIconPackBusy) return;
        android.widget.EditText name = new android.widget.EditText(activity);
        name.setSingleLine(true);
        name.setHint(ogText("icon_pack_name"));
        name.setTextColor(getThemedColor(Theme.key_dialogTextBlack));
        name.setHintTextColor(getThemedColor(Theme.key_dialogTextGray2));
        name.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(200)});
        LinearLayout content = new LinearLayout(activity);
        content.setPadding(dp(20), dp(8), dp(20), dp(8));
        content.addView(name, LayoutHelper.createLinear(-1, -2));
        showDialog(new AlertDialog.Builder(activity).setTitle(ogText("icon_pack_create")).setView(content)
                .setNegativeButton(getString(R.string.Cancel), null)
                .setPositiveButton(getString(R.string.OK), (dialog, which) -> {
                    String value = name.getText().toString().trim();
                    if (value.isEmpty()) return;
                    runCustomIconEditorChange(null, value, null);
                }).create());
    }

    private void showCustomIconCatalog(org.telegram.messenger.OriGramIconStack.Layer layer) {
        Activity activity = getParentActivity();
        if (activity == null || customUiIconPackBusy) return;
        String[] names = org.telegram.messenger.OriGramCustomIconPack.catalog();
        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(12), dp(4), dp(12), dp(8));
        android.widget.EditText query = new android.widget.EditText(activity);
        query.setSingleLine(true); query.setHint(ogText("icon_pack_search"));
        query.setTextColor(getThemedColor(Theme.key_dialogTextBlack));
        query.setHintTextColor(getThemedColor(Theme.key_dialogTextGray2));
        content.addView(query, LayoutHelper.createLinear(-1, -2));
        TextView hint = new TextView(activity);
        ThemeBind.textColor(hint, Theme.key_dialogTextGray2, getResourceProvider());
        content.addView(hint, LayoutHelper.createLinear(-1, -2));
        android.widget.ScrollView scroll = new android.widget.ScrollView(activity);
        LinearLayout rows = new LinearLayout(activity); rows.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(rows); content.addView(scroll, new LinearLayout.LayoutParams(-1, dp(260)));
        AlertDialog dialog = new AlertDialog.Builder(activity).setTitle(layer.name).setView(content)
                .setNegativeButton(getString(R.string.Cancel), null).create();
        Runnable refresh = () -> {
            rows.removeAllViews();
            String filter = query.getText().toString().trim().toLowerCase(java.util.Locale.ROOT);
            int shown = 0, total = 0;
            for (String name : names) {
                if (!name.contains(filter)) continue;
                total++;
                if (shown >= 40) continue;
                shown++;
                TextView row = addCustomUiIconPackButton(activity, rows, name, () -> {
                    dialog.dismiss(); showCustomIconComparison(layer, name);
                });
                row.setTypeface(android.graphics.Typeface.DEFAULT);
            }
            hint.setText(shown + " / " + total + " · " + ogText("icon_pack_search_hint"));
        };
        query.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            public void onTextChanged(CharSequence s, int start, int before, int count) { refresh.run(); }
            public void afterTextChanged(android.text.Editable editable) {}
        });
        refresh.run();
        showDialog(dialog);
    }

    private void showCustomIconComparison(org.telegram.messenger.OriGramIconStack.Layer layer, String name) {
        Activity activity = getParentActivity();
        if (activity == null || customUiIconPackBusy) return;
        Context app = activity.getApplicationContext();
        new Thread(() -> {
            try {
                Drawable[] icons = org.telegram.messenger.OriGramCustomIconPack.editorPreview(app, layer.generation, name);
                AndroidUtilities.runOnUIThread(() -> {
                    if (getParentActivity() != activity || activity.isFinishing() || customUiIconPackBusy) return;
                    LinearLayout content = new LinearLayout(activity); content.setOrientation(LinearLayout.VERTICAL);
                    content.setPadding(dp(12), dp(8), dp(12), dp(8));
                    LinearLayout pair = new LinearLayout(activity); pair.setGravity(Gravity.CENTER);
                    for (int i = 0; i < 2; i++) {
                        LinearLayout column = new LinearLayout(activity); column.setOrientation(LinearLayout.VERTICAL); column.setGravity(Gravity.CENTER);
                        ImageView icon = new ImageView(activity); icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
                        icon.setImageDrawable(icons[i]); icon.setColorFilter(getThemedColor(Theme.key_dialogTextBlack));
                        column.addView(icon, LayoutHelper.createLinear(56, 56));
                        TextView label = new TextView(activity); label.setGravity(Gravity.CENTER);
                        label.setText(ogText(i == 0 ? "icon_pack_native" : icons[i] == null ? "icon_pack_no_override" : "icon_pack_custom_layer"));
                        ThemeBind.textColor(label, Theme.key_dialogTextGray2, getResourceProvider());
                        column.addView(label, LayoutHelper.createLinear(-1, -2));
                        pair.addView(column, new LinearLayout.LayoutParams(0, -2, 1f));
                    }
                    content.addView(pair, LayoutHelper.createLinear(-1, -2));
                    AlertDialog dialog = new AlertDialog.Builder(activity).setTitle(name).setView(content)
                            .setNegativeButton(getString(R.string.Cancel), null).create();
                    addCustomUiIconPackButton(activity, content, ogText("icon_pack_replace_icon"), () -> {
                        dialog.dismiss(); pendingIconEditGeneration = layer.generation; pendingIconEditName = name;
                        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT); intent.addCategory(Intent.CATEGORY_OPENABLE); intent.setType("*/*");
                        try { startActivityForResult(intent, REQUEST_EDIT_UI_ICON); }
                        catch (Exception e) { pendingIconEditGeneration = pendingIconEditName = null; FileLog.e(e); showCustomUiIconPackResult(ogText("icon_pack_import_failed")); }
                    });
                    if (icons[1] != null) addCustomUiIconPackButton(activity, content, ogText("icon_pack_reset_icon"), () -> {
                        dialog.dismiss(); runCustomIconEditorChange(layer.generation, name, null);
                    });
                    showDialog(dialog);
                });
            } catch (Exception e) { FileLog.e(e); AndroidUtilities.runOnUIThread(() -> {
                if (getParentActivity() == activity && !activity.isFinishing()) showCustomUiIconPackResult(ogText("icon_pack_import_failed"));
            }); }
        }, "OriGramIconCompare").start();
    }

    private void runCustomIconEditorChange(String generation, String name, android.net.Uri uri) {
        Activity activity = getParentActivity();
        if (activity == null || customUiIconPackBusy) return;
        Context app = activity.getApplicationContext(); customUiIconPackBusy = true;
        new Thread(() -> {
            org.telegram.messenger.OriGramIconStack.Layer result = null;
            try {
                if (generation == null) result = org.telegram.messenger.OriGramCustomIconPack.create(app, name);
                else if (uri == null) result = org.telegram.messenger.OriGramCustomIconPack.replaceIcon(app, generation, name, null);
                else try (java.io.InputStream input = app.getContentResolver().openInputStream(uri)) {
                    if (input == null) throw new java.io.IOException("Cannot open replacement");
                    result = org.telegram.messenger.OriGramCustomIconPack.replaceIcon(app, generation, name, input);
                }
            } catch (Exception e) { FileLog.e(e); }
            final org.telegram.messenger.OriGramIconStack.Layer changed = result;
            AndroidUtilities.runOnUIThread(() -> {
                customUiIconPackBusy = false;
                if (getParentActivity() != activity || activity.isFinishing()) return;
                refreshAppearanceAssets();
                if (changed == null) showCustomUiIconPackResult(ogText("icon_pack_import_failed"));
                else showCustomIconCatalog(changed);
            });
        }, "OriGramIconEditor").start();
    }

    private void showCustomUiIconPackResult(String message) {
        Activity activity = getParentActivity();
        if (activity == null || activity.isFinishing()) return;
        showDialog(new AlertDialog.Builder(activity)
                .setTitle(ogText("icon_pack_title"))
                .setMessage(message)
                .setPositiveButton(getString(R.string.OK), null).create());
    }

    private void exportThemeFile(Theme.ThemeInfo themeInfo) {
        if (getParentActivity() == null) return;
        File currentFile;
        if (themeInfo.pathToFile == null && themeInfo.assetName == null) {
            StringBuilder result = new StringBuilder();
            int[] defaultColors = Theme.getDefaultColors();
            for (int i = 0; i < defaultColors.length; i++) {
                result.append(ThemeColors.getStringName(i)).append("=").append(defaultColors[i]).append("\n");
            }
            currentFile = new File(ApplicationLoader.getFilesDirFixed(), "default_theme.attheme");
            FileOutputStream stream = null;
            try {
                stream = new FileOutputStream(currentFile);
                stream.write(AndroidUtilities.getStringBytes(result.toString()));
            } catch (Exception e) {
                FileLog.e(e);
            } finally {
                try {
                    if (stream != null) {
                        stream.close();
                    }
                } catch (Exception e) {
                    FileLog.e(e);
                }
            }
        } else if (themeInfo.assetName != null) {
            currentFile = Theme.getAssetFile(themeInfo.assetName);
        } else {
            currentFile = new File(themeInfo.pathToFile);
        }
        // Export the visible name, without changing the theme's storage or server identity.
        String name = themeInfo.getName();
        if (name == null) name = themeInfo.name;
        if (name.toLowerCase(Locale.ROOT).endsWith(".attheme")) {
            name = name.substring(0, name.length() - 8);
        }
        name = FileLoader.fixFileName(name);
        if (TextUtils.isEmpty(name) || ".".equals(name) || "..".equals(name)) {
            name = "theme";
        }
        // Leave room for the extension even with multibyte Unicode names.
        while (name.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 240) {
            name = name.substring(0, name.offsetByCodePoints(name.length(), -1));
        }
        File finalFile = new File(FileLoader.getDirectory(FileLoader.MEDIA_DIR_CACHE), name + ".attheme");
        try {
            if (!AndroidUtilities.copyFile(currentFile, finalFile)) {
                return;
            }
            Intent intent = new Intent(Intent.ACTION_SEND);
            intent.setType("text/xml");
            if (Build.VERSION.SDK_INT >= 24) {
                try {
                    intent.putExtra(Intent.EXTRA_STREAM, FileProvider.getUriForFile(getParentActivity(), ApplicationLoader.getApplicationId() + ".provider", finalFile));
                    intent.setFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                } catch (Exception ignore) {
                    intent.putExtra(Intent.EXTRA_STREAM, Uri.fromFile(finalFile));
                }
            } else {
                intent.putExtra(Intent.EXTRA_STREAM, Uri.fromFile(finalFile));
            }
            startActivityForResult(Intent.createChooser(intent, getString("ShareFile", R.string.ShareFile)), 500);
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    private static String themeNameForInput(String name) {
        if (name != null && name.toLowerCase(Locale.ROOT).endsWith(".attheme")) {
            return name.substring(0, name.length() - 8);
        }
        return name;
    }

    private void renameTheme(Theme.ThemeInfo themeInfo) {
        Activity activity = getParentActivity();
        if (activity == null) return;

        int accent = Theme.getColor(Theme.key_chat_messagePanelSend, getResourceProvider());
        int surface = Theme.getColor(Theme.key_chat_messagePanelBackground, getResourceProvider());
        int icons = Theme.getColor(Theme.key_chat_messagePanelIcons, getResourceProvider());
        int pressed = Theme.getColor(Theme.key_listSelector, getResourceProvider());

        FrameLayout floating = new FrameLayout(activity);
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        row.setPadding(dp(3), dp(3), dp(3), dp(3));
        GradientDrawable capsule = new GradientDrawable();
        capsule.setColor(surface);
        capsule.setCornerRadius(dp(24));
        row.setBackground(capsule);
        floating.addView(row, LayoutHelper.createFrame(-1, 44, Gravity.BOTTOM, 7, 4, 7, 7));

        ImageView reset = new ImageView(activity);
        reset.setImageResource(R.drawable.msg_reset);
        reset.setScaleType(ImageView.ScaleType.FIT_CENTER);
        reset.setColorFilter(icons);
        reset.setBackground(Theme.createSimpleSelectorRoundRectDrawable(dp(19), android.graphics.Color.TRANSPARENT, pressed, 0xFF000000));
        reset.setPadding(dp(8), dp(8), dp(8), dp(8));
        reset.setContentDescription(getString(R.string.Reset));
        reset.setFocusable(true);
        row.addView(reset, new LinearLayout.LayoutParams(dp(38), dp(38)));

        org.telegram.ui.Components.EditTextBoldCursor input = new org.telegram.ui.Components.EditTextBoldCursor(activity) {
            private boolean initialKeyboardRequested;

            @Override
            public void onWindowFocusChanged(boolean hasWindowFocus) {
                super.onWindowFocusChanged(hasWindowFocus);
                if (hasWindowFocus && !initialKeyboardRequested) {
                    initialKeyboardRequested = true;
                    requestFocus();
                    post(() -> {
                        if (isAttachedToWindow() && hasWindowFocus() && hasFocus()) {
                            selectAll();
                            AndroidUtilities.showKeyboard(this);
                        }
                    });
                }
            }
        };
        input.setCursorColor(accent);
        input.setCursorSize(dp(20));
        input.setCursorWidth(1.5f);
        input.setSingleLine(true);
        input.setTextSize(18);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        input.setTextColor(Theme.getColor(Theme.key_chat_messagePanelText, getResourceProvider()));
        input.setHintTextColor(Theme.getColor(Theme.key_chat_messagePanelHint, getResourceProvider()));
        input.setHintColor(Theme.getColor(Theme.key_chat_messagePanelHint, getResourceProvider()));
        input.setBackground(null);
        input.setPadding(dp(4), 0, dp(4), 0);
        input.setGravity(Gravity.CENTER_VERTICAL);
        input.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
        input.setHint(getString(R.string.EnterThemeName));
        input.setText(themeNameForInput(themeInfo.getName()));
        input.setSelectAllOnFocus(true);
        LinearLayout.LayoutParams inputParams = new LinearLayout.LayoutParams(0, dp(38), 1f);
        row.addView(input, inputParams);

        ImageView done = new ImageView(activity);
        done.setImageResource(R.drawable.floating_check);
        done.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        done.setColorFilter(android.graphics.Color.WHITE);
        done.setBackground(Theme.createSimpleSelectorRoundRectDrawable(dp(19),
                accent, ColorUtils.blendARGB(accent, android.graphics.Color.BLACK, 0.12f), 0xFF000000));
        done.setContentDescription(getString(R.string.Save));
        done.setFocusable(true);
        row.addView(done, new LinearLayout.LayoutParams(dp(38), dp(38)));

        // Keep BottomSheet's keyboard/inset handling, but omit its panel surface.
        final View underlyingContent = fragmentView;
        BottomSheet sheet = new BottomSheet(activity, true, getResourceProvider()) {
            private BaseFragmentSimpleGlass renameGlass;
            private org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable renameGlassDrawable;

            {
                behindKeyboardColorKey = -1;
                behindKeyboardColor = android.graphics.Color.TRANSPARENT;
                shadowDrawable.setAlpha(0);
            }

            @Override
            protected void onCreate(Bundle savedInstanceState) {
                super.onCreate(savedInstanceState);
                ViewGroup panel = getContainerView();
                if (panel != null) {
                    panel.setBackground(null);
                    panel.setPadding(backgroundPaddingLeft, 0, backgroundPaddingLeft, 0);
                }

                // Capture the settings screen, not the dialog itself (the latter
                // would feed the glass back into its own source).
                final FrameLayout root = getContainer();
                if (underlyingContent != null && root != null) {
                    renameGlass = new BaseFragmentSimpleGlass(glassEngine,
                            () -> Theme.getColor(Theme.key_windowBackgroundWhite, ThemeActivity.this.getResourceProvider()));
                    renameGlass.setViews(root, null, ThemeActivity.this.getResourceProvider());
                    final int[] contentLocation = new int[2];
                    final int[] rootLocation = new int[2];
                    renameGlass.setCapture((canvas, position) -> {
                        if (!underlyingContent.isAttachedToWindow()) return;
                        underlyingContent.getLocationOnScreen(contentLocation);
                        root.getLocationOnScreen(rootLocation);
                        canvas.save();
                        canvas.translate(contentLocation[0] - rootLocation[0], contentLocation[1] - rootLocation[1]);
                        underlyingContent.draw(canvas);
                        canvas.restore();
                    });
                    renameGlass.factory.setOutset(dp(8));
                    renameGlassDrawable = renameGlass.factory.create(row,
                            BlurredBackgroundProviderImpl.inputFieldShareAlert(ThemeActivity.this.getResourceProvider()));
                    renameGlassDrawable.setRadius(dp(22));
                    row.setBackground(renameGlassDrawable);
                    row.setPadding(dp(3), dp(3), dp(3), dp(3));
                    glassEngine.setRoot(root);
                }
            }

            @Override
            public void dismissInternal() {
                glassEngine.setRoot(null);
                if (renameGlassDrawable != null) {
                    glassEngine.unregisterDrawable(renameGlassDrawable);
                    row.setBackground(capsule);
                    renameGlassDrawable = null;
                }
                glassEngine.setGlassInvalidationListener(null);
                renameGlass = null;
                super.dismissInternal();
            }
        };
        sheet.setCustomView(floating);
        sheet.setApplyTopPadding(false);
        sheet.setApplyBottomPadding(false);
        sheet.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        sheet.fixNavigationBar();
        sheet.setDimBehindAlpha(51);
        // This glass input intentionally has no drag handle. Enable Back
        // without converting its transparent surface into an opaque panel.
        sheet.setOriGramPredictiveBackRequested(true);
        sheet.setOpenNoDelay(true);
        sheet.setCanDismissWithSwipe(false);
        sheet.smoothKeyboardAnimationEnabled = true;
        sheet.smoothKeyboardByBottom = true;
        input.setFocusableInTouchMode(true);
        input.requestFocus();
        sheet.setDelegate(new BottomSheet.BottomSheetDelegate() {
            @Override
            public void onOpenAnimationEnd() {
                if (sheet.isShowing() && !sheet.isKeyboardVisible() && input.hasWindowFocus() && input.hasFocus()) {
                    AndroidUtilities.showKeyboard(input);
                }
            }
        });

        Runnable save = () -> {
            String name = input.getText().toString().trim();
            if (name.isEmpty()) {
                AndroidUtilities.shakeView(input);
                return;
            }
            String original = themeNameForInput(themeInfo.getOriginalName());
            themeInfo.setLocalDisplayName(name.equals(original) ? null : name);
            AndroidUtilities.hideKeyboard(input);
            sheet.dismiss();
            if (themesHorizontalListCell != null) themesHorizontalListCell.refreshThemeNames();
            if (autoThemePanel != null && autoThemePanel.alternativeThemes != null) {
                autoThemePanel.alternativeThemes.refreshThemeNames();
            }
            NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.themeListUpdated);
        };
        reset.setOnClickListener(v -> {
            input.setText(themeNameForInput(themeInfo.getOriginalName()));
            input.requestFocus();
            input.selectAll();
            AndroidUtilities.showKeyboard(input);
        });
        done.setOnClickListener(v -> save.run());
        input.setOnEditorActionListener((v, action, event) -> {
            if (action == android.view.inputmethod.EditorInfo.IME_ACTION_DONE) {
                save.run();
                return true;
            }
            return false;
        });
        if (showDialog(sheet) == null) return;
        if (sheet.getWindow() != null) {
            sheet.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                    | android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        }
        input.requestFocus();
        input.post(() -> {
            if (sheet.isShowing() && input.hasWindowFocus() && input.hasFocus()) {
                AndroidUtilities.showKeyboard(input);
            }
        });
    }

    private void createNewTheme() {
        if (getParentActivity() == null) {
            return;
        }
        AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity());
        builder.setTitle(getString("NewTheme", R.string.NewTheme));
        builder.setMessage(getString("CreateNewThemeAlert", R.string.CreateNewThemeAlert));
        builder.setNegativeButton(getString("Cancel", R.string.Cancel), null);
        builder.setPositiveButton(getString("CreateTheme", R.string.CreateTheme), (dialog, which) -> AlertsCreator.createThemeCreateDialog(ThemeActivity.this, 0, null, null));
        showDialog(builder.create());
    }

    @Override
    public void onPause() {
        if (simplePreviewEditor != null) simplePreviewEditor.pauseEditor();
        super.onPause();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (simplePreviewEditor != null) simplePreviewEditor.resumeEditor();
        if (autoThemePanel != null && autoThemePanel.awaitingLocationSettings) {
            autoThemePanel.awaitingLocationSettings = false;
            boolean fromGps = autoThemePanel.awaitingGpsSettings;
            autoThemePanel.awaitingGpsSettings = false;
            if (autoThemePanel.isGpsAvailable() && (fromGps || hasAutoThemeLocationPermission())) {
                autoThemePanel.selectAutomaticLocation();
            } else {
                autoThemePanel.rebuildDetails(false);
            }
        }
        if (listAdapter != null) {
            updateRows(true);
        }
        if (chatAppearanceEditor != null) {
            if (chatAppearanceEditor.wallpaperBrowser != null) chatAppearanceEditor.wallpaperBrowser.onResume();
            chatAppearanceEditor.updateEditorColors();
            refreshChatPreviewCell(chatAppearanceEditor.preview);
        }
    }

    @Override
    public void onTransitionAnimationEnd(boolean isOpen, boolean backward) {
        if (isOpen) {
            AndroidUtilities.requestAdjustResize(getParentActivity(), classGuid);
            AndroidUtilities.setAdjustResizeToNothing(getParentActivity(), classGuid);
        }
    }

    public static void verifyAge(Context context, int currentAccount, Utilities.Callback<Boolean> done, Theme.ResourcesProvider resourcesProvider) {
        final MessagesController messagesController = MessagesController.getInstance(currentAccount);
        final String username = messagesController.config.verifyAgeBotUsername.get();
        final String country = messagesController.config.verifyAgeCountry.get();
        final int minAge = messagesController.config.verifyAgeMin.get();
        if (TextUtils.isEmpty(username) || !messagesController.config.needAgeVideoVerification.get()) {
            done.run(true);
            return;
        }

        final BottomSheet.Builder b = new BottomSheet.Builder(context, false, resourcesProvider);
        final BottomSheet[] sheet = new BottomSheet[1];

        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(12), 0, dp(12), 0);
        layout.setClipChildren(false);
        layout.setClipToPadding(false);
        b.setCustomView(layout);

        FrameLayout topView = new FrameLayout(context);
        ThemeBind.fillBackground(topView, Theme.createCircleDrawable(dp(80), Theme.getColor(Theme.key_featuredStickers_addButton, resourcesProvider)), ThemeBind.of(Theme.key_featuredStickers_addButton), resourcesProvider);
        ImageView imageView = new ImageView(context);
        imageView.setScaleType(ImageView.ScaleType.CENTER);
        imageView.setImageResource(R.drawable.filled_verify_age);
        topView.addView(imageView, LayoutHelper.createFrame(50, 50, Gravity.CENTER));
        layout.addView(topView, LayoutHelper.createLinear(80, 80, Gravity.CENTER_HORIZONTAL, 0, 20, 0, 8));

        TextView textView = TextHelper.makeTextView(context, 20, Theme.key_dialogTextBlack, true, resourcesProvider);
        textView.setText(getString(R.string.AgeVerificationTitle));
        textView.setGravity(Gravity.CENTER);
        layout.addView(textView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.FILL_HORIZONTAL, 24, 8, 24, 8));

        textView = TextHelper.makeTextView(context, 14, Theme.key_dialogTextBlack, false, resourcesProvider);
        textView.setText(AndroidUtilities.replaceTags(getString("AgeVerificationText" + country)));
        textView.setGravity(Gravity.CENTER);
        layout.addView(textView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.FILL_HORIZONTAL, 24, 0, 24, 0));

        ButtonWithCounterView button = new ButtonWithCounterView(context, resourcesProvider);
        button.setText(getString(R.string.AgeVerificationButton), false);
        button.setOnClickListener(v -> {
            if (button.isLoading()) return;
            button.setLoading(true);

            PermissionRequest.ensurePermission(
                R.raw.permission_request_camera,
                R.string.AgeVerificationNeedCameraPermission,
                Manifest.permission.CAMERA,
                granted -> {
                    if (!granted) {
                        button.setLoading(false);
                        return;
                    }

                    messagesController.getUserNameResolver().resolve(username, userId -> {
                        if (userId == null) {
                            button.setLoading(false);
                            return;
                        }
                        final TLGen_User bot = messagesController.getUser(userId);
                        if (bot == null) {
                            button.setLoading(false);
                            return;
                        }

                        BaseFragment lastFragment = LaunchActivity.getSafeLastFragment();
                        if (lastFragment == null) {
                            button.setLoading(false);
                            return;
                        }

                        final WebViewRequestProps props = WebViewRequestProps.of(currentAccount, userId, userId, null, null, BotWebViewAttachedSheet.TYPE_WEB_VIEW_BOT_MAIN, 0, 0L, false, null, false, null, bot, 0, false, false);
                        final BotWebViewSheet webViewSheet = new BotWebViewSheet(context, resourcesProvider);
                        webViewSheet.setOnVerifiedAge((localPassed, age, gender, genderProbability) -> {
                            final boolean passed = age != null ? age >= minAge : localPassed;

                            webViewSheet.dismiss();
                            done.run(passed);

                            final BaseFragment lastFragment2 = LaunchActivity.getSafeLastFragment();
                            if (passed && lastFragment2 != null) {
                                BulletinFactory.of(lastFragment2)
                                    .createSimpleBulletin(R.raw.contact_check, getString(R.string.AgeVerificationPassedTitle))
                                    .show();
                            }
                        });
                        webViewSheet.setDefaultFullsize(true);
                        webViewSheet.setNeedsContext(false);
                        webViewSheet.setParentActivity(lastFragment.getParentActivity());
                        webViewSheet.requestWebView(lastFragment, props);
                        webViewSheet.show();

                        button.setLoading(false);
                        sheet[0].dismiss();
                    });
                }
            );
        });
        layout.addView(button, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 48, Gravity.FILL_HORIZONTAL, 2, 29, 2, 14));

        sheet[0] = b.show();
        sheet[0].fixNavigationBar();
    }

    private void updateMenuItem() {
        if (menuItem == null) {
            return;
        }
        Theme.ThemeInfo themeInfo = Theme.getCurrentTheme();
        Theme.ThemeAccent accent = themeInfo.getAccent(false);
        if (themeInfo.themeAccents != null && !themeInfo.themeAccents.isEmpty() && accent != null && accent.id >= 100) {
            menuItem.showSubItem(share_theme);
            menuItem.showSubItem(edit_theme);
        } else {
            menuItem.hideSubItem(share_theme);
            menuItem.hideSubItem(edit_theme);
        }
        int fontSize = AndroidUtilities.isTablet() ? 18 : 16;
        Theme.ThemeInfo currentTheme = Theme.getCurrentTheme();
        if (SharedConfig.fontSize != fontSize || SharedConfig.bubbleRadius != 17 || !currentTheme.firstAccentIsDefault || currentTheme.currentAccentId != Theme.DEFALT_THEME_ACCENT_ID || accent != null && accent.overrideWallpaper != null && !Theme.DEFAULT_BACKGROUND_SLUG.equals(accent.overrideWallpaper.slug)) {
            menuItem.showSubItem(reset_settings);
        } else {
            menuItem.hideSubItem(reset_settings);
        }
    }

    private void updateSunTime(Location lastKnownLocation, boolean forceUpdate) {
        if (Theme.autoNightManualLocation) return;
        LocationManager locationManager = (LocationManager) ApplicationLoader.applicationContext.getSystemService(Context.LOCATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 23) {
            Activity activity = getParentActivity();
            if (activity != null) {
                if (activity.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                    activity.requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION}, 2);
                    return;
                }
            }
        }
        if (getParentActivity() != null) {
            if (!getParentActivity().getPackageManager().hasSystemFeature(PackageManager.FEATURE_LOCATION_GPS)) {
                return;
            }
            try {
                LocationManager lm = (LocationManager) ApplicationLoader.applicationContext.getSystemService(Context.LOCATION_SERVICE);
                if (!lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                    org.telegram.ui.Components.OriGramGpsRequiredSheet.show(getParentActivity(), getResourceProvider(), null);
                    return;
                }
            } catch (Exception e) {
                FileLog.e(e);
            }
        }
        try {
            lastKnownLocation = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER);
            if (lastKnownLocation == null) {
                lastKnownLocation = locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
            }
            if (lastKnownLocation == null) {
                lastKnownLocation = locationManager.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER);
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
        if (lastKnownLocation == null || forceUpdate) {
            startLocationUpdate();
            if (lastKnownLocation == null) {
                return;
            }
        }
        applySunLocation(lastKnownLocation.getLatitude(), lastKnownLocation.getLongitude());
    }

    private void applySunLocation(double latitude, double longitude) {
        Theme.autoNightLocationLatitude = latitude;
        Theme.autoNightLocationLongitude = longitude;
        int[] time = SunDate.calculateSunriseSunset(Theme.autoNightLocationLatitude, Theme.autoNightLocationLongitude);
        Theme.autoNightSunriseTime = time[0];
        Theme.autoNightSunsetTime = time[1];
        Theme.autoNightCityName = null;
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(System.currentTimeMillis());
        Theme.autoNightLastSunCheckDay = calendar.get(Calendar.DAY_OF_MONTH);
        Utilities.globalQueue.postRunnable(() -> {
            String name;
            try {
                Geocoder gcd = new Geocoder(ApplicationLoader.applicationContext, Locale.getDefault());
                List<Address> addresses = gcd.getFromLocation(latitude, longitude, 1);
                if (addresses.size() > 0) {
                    Address address = addresses.get(0);
                    name = address.getLocality();
                    if (TextUtils.isEmpty(name)) name = address.getSubAdminArea();
                    if (TextUtils.isEmpty(name)) name = address.getAdminArea();
                    if (TextUtils.isEmpty(name)) name = address.getCountryName();
                } else {
                    name = null;
                }
            } catch (Exception ignore) {
                name = null;
            }
            final String nameFinal = name;
            AndroidUtilities.runOnUIThread(() -> {
                if (Theme.autoNightLocationLatitude != latitude || Theme.autoNightLocationLongitude != longitude) return;
                Theme.autoNightCityName = nameFinal;
                if (Theme.autoNightCityName == null) {
                    Theme.autoNightCityName = String.format("(%.06f, %.06f)", Theme.autoNightLocationLatitude, Theme.autoNightLocationLongitude);
                }
                Theme.saveAutoNightThemeConfig();
                if (autoThemePanel != null) autoThemePanel.refreshLocation();
                if (listView != null && scheduleUpdateLocationRow >= 0) {
                    RecyclerListView.Holder holder = (RecyclerListView.Holder) listView.findViewHolderForAdapterPosition(scheduleUpdateLocationRow);
                    if (holder != null && holder.itemView instanceof TextSettingsCell) {
                        ((TextSettingsCell) holder.itemView).setTextAndValue(getString("AutoNightUpdateLocation", R.string.AutoNightUpdateLocation), Theme.autoNightCityName, false);
                    }
                }
            });
        });
        Theme.saveAutoNightThemeConfig();
        if (autoThemePanel != null) autoThemePanel.refreshLocation();
        RecyclerListView.Holder holder = listView != null && scheduleLocationInfoRow >= 0 ? (RecyclerListView.Holder) listView.findViewHolderForAdapterPosition(scheduleLocationInfoRow) : null;
        if (holder != null && holder.itemView instanceof TextInfoPrivacyCell) {
            ((TextInfoPrivacyCell) holder.itemView).setText(getLocationSunString());
        }
        if (Theme.autoNightScheduleByLocation && Theme.selectedAutoNightType == Theme.AUTO_NIGHT_TYPE_SCHEDULED) {
            Theme.checkAutoNightThemeConditions();
        }
    }

    private void startLocationUpdate() {
        if (updatingLocation) {
            return;
        }
        updatingLocation = true;
        LocationManager locationManager = (LocationManager) ApplicationLoader.applicationContext.getSystemService(Context.LOCATION_SERVICE);
        try {
            locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1, 0, gpsLocationListener);
        } catch (Exception e) {
            FileLog.e(e);
        }
        try {
            locationManager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 1, 0, networkLocationListener);
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    private void stopLocationUpdate() {
        updatingLocation = false;
        LocationManager locationManager = (LocationManager) ApplicationLoader.applicationContext.getSystemService(Context.LOCATION_SERVICE);
        locationManager.removeUpdates(gpsLocationListener);
        locationManager.removeUpdates(networkLocationListener);
    }

    private String getLocationSunString() {
        int currentHour = Theme.autoNightSunriseTime / 60;
        int currentMinute = (Theme.autoNightSunriseTime - currentHour * 60);
        String sunriseTimeStr = String.format("%02d:%02d", currentHour, currentMinute);
        currentHour = Theme.autoNightSunsetTime / 60;
        currentMinute = (Theme.autoNightSunsetTime - currentHour * 60);
        String sunsetTimeStr = String.format("%02d:%02d", currentHour, currentMinute);
        return LocaleController.formatString("AutoNightUpdateLocationInfo", R.string.AutoNightUpdateLocationInfo, sunsetTimeStr, sunriseTimeStr);
    }

    private static final int VISIBLE_ACCENTS = 6;

    private static int visibleAccentCount(int width, int count) {
        return Math.max(1, Math.min(Math.min(VISIBLE_ACCENTS, count), Math.max(1, width / dp(44))));
    }

    private static int accentSlotWidth(int width, int count, int position) {
        int visible = visibleAccentCount(width, count);
        return Math.max(dp(40), width / visible + (Math.max(0, position) % visible < width % visible ? 1 : 0));
    }

    private static int measureAccentWidth(View view, int widthSpec) {
        if (view.getParent() instanceof AccentCarousel) {
            AccentCarousel list = (AccentCarousel) view.getParent();
            int width = list.viewportWidth > 0 ? list.viewportWidth : dp(372);
            int count = list.getAdapter() != null ? list.getAdapter().getItemCount() : VISIBLE_ACCENTS;
            return accentSlotWidth(width, count, list.getChildLayoutPosition(view));
        }
        return View.MeasureSpec.getMode(widthSpec) == View.MeasureSpec.EXACTLY
                ? View.MeasureSpec.getSize(widthSpec) : dp(62);
    }

    /** One inset preview surface across the two independently scrolling rows. */
    private void clipThemeOverviewRow(Canvas canvas, View row, Path clip, boolean first, boolean last) {
        float radius = Math.min(dp(12), Math.min(row.getWidth(), row.getHeight()) / 2f);
        float top = first ? radius : 0f, bottom = last ? radius : 0f;
        clip.rewind();
        clip.addRoundRect(0, 0, row.getWidth(), row.getHeight(),
                new float[]{top, top, top, top, bottom, bottom, bottom, bottom}, Path.Direction.CW);
        canvas.clipPath(clip);
    }

    private RecyclerView.LayoutParams themeOverviewRowParams(int height, boolean first) {
        RecyclerView.LayoutParams params = new RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(height));
        if (currentType == THEME_TYPE_BASIC) {
            params.setMargins(dp(8), first ? dp(4) : 0, dp(8), 0);
        }
        return params;
    }

    private int themeOverviewWidth() {
        return Math.max(0, listView.getMeasuredWidth() - listView.getPaddingLeft() - listView.getPaddingRight()
                - (currentType == THEME_TYPE_BASIC ? dp(40) : 0));
    }

    private static class AccentCarousel extends TintRecyclerListView {
        private int viewportWidth;

        AccentCarousel(Context context) {
            super(context);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            viewportWidth = MeasureSpec.getSize(widthMeasureSpec) - getPaddingLeft() - getPaddingRight();
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        }
    }

    private static class InnerAccentView extends View {

        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private ObjectAnimator checkAnimator;
        private float checkedState;
        private Theme.ThemeInfo currentTheme;
        private Theme.ThemeAccent currentAccent;
        private boolean checked;

        InnerAccentView(Context context) {
            super(context);
        }

        void setThemeAndColor(Theme.ThemeInfo themeInfo, Theme.ThemeAccent accent) {
            currentTheme = themeInfo;
            currentAccent = accent;
            updateCheckedState(false);
        }

        void updateCheckedState(boolean animate) {
            checked = currentTheme.currentAccentId == currentAccent.id;

            if (checkAnimator != null) {
                checkAnimator.cancel();
            }

            if (animate) {
                checkAnimator = ObjectAnimator.ofFloat(this, "checkedState", checked ? 1f : 0f);
                checkAnimator.setDuration(200);
                checkAnimator.start();
            } else {
                setCheckedState(checked ? 1f : 0f);
            }
        }

        @Keep
        public void setCheckedState(float state) {
            checkedState = state;
            invalidate();
        }

        @Keep
        public float getCheckedState() {
            return checkedState;
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            updateCheckedState(false);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            super.onMeasure(MeasureSpec.makeMeasureSpec(measureAccentWidth(this, widthMeasureSpec), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(dp(62), MeasureSpec.EXACTLY));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float radius = dp(20);

            float cx = 0.5f * getMeasuredWidth();
            float cy = 0.5f * getMeasuredHeight();

            paint.setColor(currentAccent.accentColor);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(3));
            paint.setAlpha(Math.round(255f * checkedState));
            canvas.drawCircle(cx, cy, radius - 0.5f * paint.getStrokeWidth(), paint);

            paint.setAlpha(255);
            paint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(cx, cy, radius - dp(5) * checkedState, paint);

            if (checkedState != 0) {
                paint.setColor(0xffffffff);
                paint.setAlpha(Math.round(255f * checkedState));
                canvas.drawCircle(cx, cy, dp(2), paint);
                canvas.drawCircle(cx - dp(7) * checkedState, cy, dp(2), paint);
                canvas.drawCircle(cx + dp(7) * checkedState, cy, dp(2), paint);
            }

            if (currentAccent.myMessagesAccentColor != 0 && checkedState != 1) {
                paint.setColor(currentAccent.myMessagesAccentColor);
                canvas.drawCircle(cx, cy, dp(8) * (1.0f - checkedState), paint);
            }
        }

        @Override
        public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.setText(getString("ColorPickerMainColor", R.string.ColorPickerMainColor));
            info.setClassName(Button.class.getName());
            info.setChecked(checked);
            info.setCheckable(true);
            info.setEnabled(true);
        }
    }

    private static class InnerCustomAccentView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int[] colors = new int[7];

        InnerCustomAccentView(Context context) {
            super(context);
        }

        private void setTheme(Theme.ThemeInfo themeInfo) {
            if (themeInfo.defaultAccentCount >= 8) {
                colors = new int[]{themeInfo.getAccentColor(6), themeInfo.getAccentColor(4), themeInfo.getAccentColor(7), themeInfo.getAccentColor(2), themeInfo.getAccentColor(0), themeInfo.getAccentColor(5), themeInfo.getAccentColor(3)};
            } else {
                colors = new int[7];
            }
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            super.onMeasure(
                    MeasureSpec.makeMeasureSpec(measureAccentWidth(this, widthMeasureSpec), MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(dp(62), MeasureSpec.EXACTLY)
            );
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float centerX = 0.5f * getMeasuredWidth();
            float centerY = 0.5f * getMeasuredHeight();

            float radSmall = dp(5);
            float radRing = dp(20) - radSmall;

            paint.setStyle(Paint.Style.FILL);

            paint.setColor(colors[0]);
            canvas.drawCircle(centerX, centerY, radSmall, paint);

            double angle = 0.0;
            for (int a = 0; a < 6; a++) {
                float cx = centerX + radRing * (float) Math.sin(angle);
                float cy = centerY - radRing * (float) Math.cos(angle);

                paint.setColor(colors[a + 1]);
                canvas.drawCircle(cx, cy, radSmall, paint);

                angle += Math.PI / 3;
            }
        }

        @Override
        public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.setText(getString("ColorPickerMainColor", R.string.ColorPickerMainColor));
            info.setClassName(Button.class.getName());
            info.setEnabled(true);
        }
    }

    private class ThemeAccentsListAdapter extends RecyclerListView.SelectionAdapter {

        private Context mContext;
        private Theme.ThemeInfo currentTheme;
        private ArrayList<Theme.ThemeAccent> themeAccents;
        private boolean initialScrollDone;

        ThemeAccentsListAdapter(Context context) {
            mContext = context;
            notifyDataSetChanged();
        }

        @Override
        public void notifyDataSetChanged() {
            currentTheme = currentType == THEME_TYPE_NIGHT ? Theme.getCurrentNightTheme() : Theme.getCurrentTheme();
            themeAccents = new ArrayList<>(currentTheme.themeAccents);
            super.notifyDataSetChanged();
        }

        @Override
        public boolean isEnabled(RecyclerView.ViewHolder holder) {
            return false;
        }

        @Override
        public int getItemViewType(int position) {
            return position == getItemCount() - 1 ? 1 : 0;
        }

        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
            switch (viewType) {
                case 0: {
                    return new RecyclerListView.Holder(new InnerAccentView(mContext));
                }
                case 1:
                default: {
                    return new RecyclerListView.Holder(new InnerCustomAccentView(mContext));
                }
            }
        }

        @Override
        public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
            switch (getItemViewType(position)) {
                case 0: {
                    InnerAccentView view = (InnerAccentView) holder.itemView;
                    view.setThemeAndColor(currentTheme, themeAccents.get(position));
                    break;
                }
                case 1: {
                    InnerCustomAccentView view = (InnerCustomAccentView) holder.itemView;
                    view.setTheme(currentTheme);
                    break;
                }
            }
        }

        @Override
        public int getItemCount() {
            return themeAccents.isEmpty() ? 0 : themeAccents.size() + 1;
        }

        private int findCurrentAccent() {
            return themeAccents.indexOf(currentTheme.getAccent(false));
        }
    }

    private CharSequence zalgoHint() {
        android.text.SpannableStringBuilder hint = new android.text.SpannableStringBuilder(ogText("hide_zalgo_info"));
        hint.append('\n');
        hint.append(org.telegram.messenger.OriGramDisplayText.filter(
                org.telegram.messenger.OriGramTextTools.ZALGO_SAMPLE));
        return hint;
    }

    private CharSequence logicLabel(CharSequence title, CharSequence hint) {
        return OriGramSettingsCapsules.labelWithHint(title, hint, getResourceProvider());
    }

    private abstract class LogicCapsuleRow extends LinearLayout {
        LogicCapsuleRow(Context context) {
            super(context);
            setOrientation(VERTICAL);
            setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
        }
        void spacing(int position) {
            boolean last = position + 1 >= rowCount || position + 1 == messagesSectionRow ||
                    position + 1 == otherSectionRow || position + 1 == mediaSoundSectionRow || position + 1 == lastShadowRow
                    || position + 1 == textToolsSectionRow || position + 1 == pollsSectionRow
                    || position + 1 == hidingSectionRow;
            OriGramSettingsCapsules.applyRowInsets(this, last);
        }
    }

    private final class LogicToggleCell extends LogicCapsuleRow {
        final OriGramToggleButton button;
        int position;
        LogicToggleCell(Context context) {
            super(context);
            button = new OriGramToggleButton(context, getResourceProvider(), "");
            button.setMinHeight(dp(48));
            button.setMaxLines(8);
            button.setOnClickListener(v -> toggle());
            addView(button, new LinearLayout.LayoutParams(-1, -2));
        }
        void bind(int pos) {
            position = pos;
            spacing(pos);
            CharSequence title = "", hint = null;
            boolean checked = false;
            int icon = R.drawable.msg_message;
            MessageOption option = messageOptions.get(pos);
            if (option != null) {
                title = ogText(option.key);
                checked = option.enabled();
                if (option == MessageOption.KEEP_POSITION || option == MessageOption.DISMISS_KEYBOARD ||
                        option == MessageOption.MANUAL_WIDGET_LAUNCH || option == MessageOption.VOLUME_KEY_PLAYBACK ||
                        option == MessageOption.CLEAN_LINKS || option == MessageOption.POLL_RESULTS ||
                        option == MessageOption.HIDE_TRENDING || option == MessageOption.HIDE_GREETING_STICKER ||
                        option == MessageOption.HIDE_AI_EDITOR || option == MessageOption.HIDE_MESSAGE_SUMMARY ||
                        option == MessageOption.HIDE_IV_SUMMARY) {
                    hint = ogText(option.key + "_info");
                }
                if (option == MessageOption.ZALGO) {
                    hint = zalgoHint();
                }
                if (option == MessageOption.CLEAN_LINKS || option == MessageOption.NO_PREVIEWS) icon = R.drawable.msg_link;
                else if (option == MessageOption.ZALGO) icon = R.drawable.origram_control_text;
                else if (option == MessageOption.POLL_RESULTS) icon = R.drawable.msg_pollstop;
                else if (option == MessageOption.KEEP_POSITION) icon = R.drawable.msg_pinnedlist;
                else if (option == MessageOption.SELECT_MESSAGE_RANGE) icon = R.drawable.arrows_select;
                else if (option == MessageOption.DISMISS_KEYBOARD) icon = R.drawable.ori_native_resize;
                else if (option == MessageOption.MANUAL_WIDGET_LAUNCH) icon = R.drawable.ori_logic_play;
                else if (option == MessageOption.VOLUME_KEY_PLAYBACK) icon = R.drawable.ori_logic_volume;
                else if (option == MessageOption.HIDE_TRENDING) icon = R.drawable.msg_sticker;
                else if (option == MessageOption.HIDE_GREETING_STICKER) icon = R.drawable.msg_emoji_smiles;
                else if (option == MessageOption.HIDE_AI_EDITOR) icon = R.drawable.msg_edit;
                else if (option == MessageOption.HIDE_MESSAGE_SUMMARY) icon = R.drawable.msg_text_outlined;
                else if (option == MessageOption.HIDE_IV_SUMMARY) icon = R.drawable.msg_link;
            } else if (pos == sendByEnterRow) {
                title = getString(R.string.SendByEnter);
                icon = R.drawable.msg_send;
                checked = MessagesController.getGlobalMainSettings().getBoolean("send_by_enter", false);
            } else if (pos == commentAfterForwardRow) {
                title = ogText("comment_after_forward"); checked = SharedConfig.commentAfterForward(); icon = R.drawable.msg_forward;
            } else if (pos == directShareRow) {
                title = getString(R.string.DirectShare); hint = getString(R.string.DirectShareInfo); checked = SharedConfig.directShare; icon = R.drawable.msg_share;
            } else if (pos == nextMediaTapRow) {
                icon = R.drawable.ori_logic_video;
                title = getString(R.string.NextMediaTap); hint = getString(R.string.NextMediaTapInfo); checked = SharedConfig.nextMediaTap;
            } else if (pos == raiseToListenRow) {
                icon = R.drawable.ori_logic_volume;
                title = getString(R.string.RaiseToListen); hint = getString(R.string.RaiseToListenInfo); checked = SharedConfig.raiseToListen;
            } else if (pos == raiseToSpeakRow) {
                icon = R.drawable.speech_row_mic;
                title = getString(R.string.RaiseToSpeak); hint = getString(R.string.RaiseToSpeakInfo); checked = SharedConfig.raiseToSpeak;
            } else if (pos == pauseOnRecordRow) {
                icon = R.drawable.ori_logic_pause;
                title = getString(R.string.PauseMusicOnRecord); hint = getString(R.string.PauseMusicOnRecordInfo); checked = SharedConfig.pauseMusicOnRecord;
            } else if (pos == pauseOnMediaRow) {
                icon = R.drawable.ori_logic_play_circle;
                title = getString(R.string.PauseMusicOnMedia); checked = SharedConfig.pauseMusicOnMedia;
            }
            button.setTypeface(android.text.TextUtils.isEmpty(hint) ? AndroidUtilities.bold() : android.graphics.Typeface.DEFAULT);
            button.setText(logicLabel(title, hint));
            button.setLabelIcon(icon);
            button.setDependentStyle(pos == raiseToSpeakRow);
            button.setMinHeight(dp(48));
            button.setChecked(checked);
        }
        private void toggle() {
            int pos = listView.getChildAdapterPosition(this);
            if (pos == RecyclerView.NO_POSITION) return;
            MessageOption option = messageOptions.get(pos);
            if (option != null) {
                option.set(!option.enabled());
                if (option == MessageOption.ZALGO) {
                    NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.dialogsNeedReload, true);
                    for (int account = 0; account < UserConfig.MAX_ACCOUNT_COUNT; account++) {
                        if (UserConfig.getInstance(account).isClientActivated()) {
                            NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.updateInterfaces, MessagesController.UPDATE_MASK_ALL);
                        }
                    }
                }
            } else if (pos == sendByEnterRow) {
                SharedPreferences preferences = MessagesController.getGlobalMainSettings();
                preferences.edit().putBoolean("send_by_enter", !preferences.getBoolean("send_by_enter", false)).commit();
            } else if (pos == commentAfterForwardRow) SharedConfig.setCommentAfterForward(!SharedConfig.commentAfterForward());
            else if (pos == directShareRow) SharedConfig.toggleDirectShare();
            else if (pos == nextMediaTapRow) SharedConfig.toggleNextMediaTap();
            else if (pos == raiseToSpeakRow) SharedConfig.toggleRaiseToSpeak();
            else if (pos == raiseToListenRow) {
                SharedConfig.toggleRaiseToListen();
                bind(pos);
                updateRows(false);
                return;
            } else if (pos == pauseOnRecordRow) SharedConfig.togglePauseMusicOnRecord();
            else if (pos == pauseOnMediaRow) SharedConfig.togglePauseMusicOnMedia();
            bind(pos);
        }
    }

    private final class UtilitySpeechCell extends LogicCapsuleRow {
        final OriGramActionButton button;
        UtilitySpeechCell(Context context) {
            super(context);
            button = new OriGramActionButton(context, getResourceProvider(), OriGramActionButton.Kind.PAGE, "");
            button.setTypeface(android.graphics.Typeface.DEFAULT);
            button.setMaxLines(5);
            button.setOnClickListener(v -> presentFragment(new SpeechSettingsActivity()));
            addView(button, new LinearLayout.LayoutParams(-1, -2));
        }
        void bind() {
            OriGramSettingsCapsules.applyRowInsets(this, 8, 8);
            button.setText(logicLabel(getString(R.string.SpeechToTextPageTitle),
                    getString(R.string.SpeechToTextDictationRowSubtitle)));
            org.telegram.ui.Components.OriGramInlineLabelIcon.apply(button, R.drawable.msg2_speech);
            button.updateColors();
        }
    }

    private final class LogicTransitionCell extends LogicCapsuleRow {
        final OriGramActionButton button;
        private int boundPosition;

        LogicTransitionCell(Context context) {
            super(context);
            button = new OriGramActionButton(context, getResourceProvider(), OriGramActionButton.Kind.PANEL, "");
            button.setOnClickListener(v -> {
                if (boundPosition == glassModeRow) {
                    org.telegram.ui.Components.OriGramGlassPanel.show(ThemeActivity.this, () -> {
                        if (boundPosition == glassModeRow) bind(boundPosition);
                    });
                } else org.telegram.ui.Components.OriGramTransitionPanel.show(ThemeActivity.this);
            });
            addView(button, new LinearLayout.LayoutParams(-1, -2));
        }

        void bind(int position) {
            boundPosition = position;
            spacing(position);
            if (position == glassModeRow) {
                button.setText(OriGramSettingsCapsules.labelWithHint(
                        org.telegram.ui.Components.OriGramGlassPanel.title(),
                        org.telegram.ui.Components.OriGramGlassPanel.modeLabel(org.telegram.messenger.LiteMode.getOriGramGlassMode()),
                        getResourceProvider()));
                org.telegram.ui.Components.OriGramInlineLabelIcon.apply(button, R.drawable.msg_colors);
            } else {
                button.setText(ogText("predictive_back_style"));
                org.telegram.ui.Components.OriGramInlineLabelIcon.apply(button, R.drawable.msg_arrow_back);
            }
            button.updateColors();
        }
    }

    private final class LogicDropdownCell extends LogicCapsuleRow {
        OriGramDropdown dropdown;
        int kind = -1;
        LogicDropdownCell(Context context) { super(context); }
        void bind(int position) {
            spacing(position);
            int next = position == distanceRow ? 0 : 2;
            if (dropdown == null || kind != next) {
                removeAllViews();
                kind = next;
                if (kind == 0) {
                    dropdown = new OriGramDropdown(getContext(), getResourceProvider(), getString(R.string.DistanceUnits),
                            new String[]{getString(R.string.DistanceUnitsAutomatic), getString(R.string.DistanceUnitsKilometers), getString(R.string.DistanceUnitsMiles)},
                            i -> SharedConfig.distanceSystemType == i, i -> {
                                SharedConfig.setDistanceSystemType(i); updateDistance = true;
                            }, false, null);
                } else {
                    dropdown = new OriGramDropdown(getContext(), getResourceProvider(), getString(R.string.MicrophoneForVoiceMessages),
                            new String[]{getString(R.string.MicrophoneForVoiceMessagesBuiltIn), getString(R.string.MicrophoneForVoiceMessagesScoIfConnected)},
                            i -> SharedConfig.recordViaSco == (i == 1), i -> {
                                if (i == 0) {
                                    SharedConfig.recordViaSco = false;
                                    SharedConfig.saveConfig();
                                } else {
                                    PermissionRequest.ensurePermission(R.raw.permission_request_microphone, R.string.PermissionNoBluetoothWithHint,
                                            Manifest.permission.BLUETOOTH_CONNECT, granted -> {
                                                SharedConfig.recordViaSco = granted;
                                                SharedConfig.saveConfig();
                                                if (listAdapter != null && bluetoothScoRow >= 0) listAdapter.notifyItemChanged(bluetoothScoRow);
                                            });
                                }
                            }, false, null);
                }
                dropdown.setLabelIcon(kind == 0 ? R.drawable.msg_location : R.drawable.speech_row_mic);
                dropdown.setUniformSecondaryColor(true);
                addView(dropdown, new LinearLayout.LayoutParams(-1, -2));
            }
            dropdown.setStandaloneOverlay(getSimpleMenuOverlay());
            dropdown.refresh();
            dropdown.updateColors();
        }
    }

    private final class LogicBrowserCell extends LogicCapsuleRow {
        final OriGramActionButton button;

        LogicBrowserCell(Context context) {
            super(context);
            button = new OriGramActionButton(context, getResourceProvider(), OriGramActionButton.Kind.PANEL, "");
            button.setTypeface(android.graphics.Typeface.DEFAULT);
            button.setMaxLines(5);
            button.setOnClickListener(v -> WebBrowserSettings.showPanel(ThemeActivity.this, this::refresh));
            addView(button, new LinearLayout.LayoutParams(-1, -2));
        }
        void refresh() {
            OriGramSettingsCapsules.applyRowInsets(this, 8, 8);
            CharSequence state = getString(getMessagesController().isWebBrowserInAppEnabled()
                    ? R.string.PasswordOn : R.string.PasswordOff);
            button.setText(logicLabel(getString(R.string.InappBrowser), state));
            org.telegram.ui.Components.OriGramInlineLabelIcon.apply(button, R.drawable.msg2_language);
            button.updateColors();
        }
    }

    private class ListAdapter extends RecyclerListView.SelectionAdapter {
        private final static int TYPE_TEXT_SETTING = 1;
        private final static int TYPE_TEXT_INFO_PRIVACY = 2;
        private final static int TYPE_SHADOW = 3;
        private final static int TYPE_THEME_TYPE = 4;
        private final static int TYPE_HEADER = 5;
        private final static int TYPE_BRIGHTNESS = 6;
        private final static int TYPE_TEXT_CHECK = 7;
        private final static int TYPE_TEXT_SIZE = 8;
        private final static int TYPE_CHAT_LIST = 9;
        private final static int TYPE_NIGHT_THEME = 10;
        private final static int TYPE_THEME_LIST = 11;
        private final static int TYPE_THEME_ACCENT_LIST = 12;
        private final static int TYPE_BUBBLE_RADIUS = 13;
        private final static int TYPE_TEXT_PREFERENCE = 14;
        private final static int TYPE_SWIPE_GESTURE = 15;
        private final static int TYPE_THEME_PREVIEW = 16;
        private final static int TYPE_DEFAULT_THEMES_PREVIEW = 17;
        private final static int TYPE_SAVE_TO_GALLERY = 19;
        private final static int TYPE_APP_ICON = 20;
        private final static int TYPE_CHOOSE_COLOR = 21;
        private final static int TYPE_CHAT_APPEARANCE_PREVIEW = 24;
        private final static int TYPE_CHAT_HEADER_PREVIEW = 43, TYPE_COMPOSER_PREVIEW = 44, TYPE_LOGIC_TRANSITIONS = 45, TYPE_SELECTION_PREVIEW = 46;
        private final static int TYPE_THEME_EDITOR_BUTTON = 25;
        private final static int TYPE_ORIGRAM_CHAT_LIST_PREVIEW = 27;
        private final static int TYPE_ORIGRAM_MENU_PREVIEW = 28;
        private final static int TYPE_ORIGRAM_VIDEO_SEEK_INTERVAL = 30;
        private final static int TYPE_INTERFACE_HEADER = 38, TYPE_INTERFACE_TABS = 39, TYPE_INTERFACE_DRAWER = 40, TYPE_INTERFACE_CAMERA = 41, TYPE_INTERFACE_MEDIA_PICKER = 42;
        private final static int TYPE_LOGIC_TOGGLE = 31, TYPE_LOGIC_DROPDOWN = 32, TYPE_LOGIC_BROWSER = 33, TYPE_LOGIC_HEADER = 34, TYPE_LOGIC_GAP = 35, TYPE_UTILITY_SPEECH = 36, TYPE_APPEARANCE_ASSETS_PREVIEW = 37;


        private Context mContext;
        private boolean first = true;

        public ListAdapter(Context context) {
            mContext = context;
        }

        @Override
        public int getItemCount() {
            return rowCount;
        }

        @Override
        public boolean isEnabled(RecyclerView.ViewHolder holder) {
            int type = holder.getItemViewType();
            return type == 0 || type == TYPE_TEXT_SETTING || type == TYPE_THEME_TYPE || type == TYPE_TEXT_CHECK ||
                    type == TYPE_NIGHT_THEME || type == TYPE_THEME_LIST || type == TYPE_THEME_ACCENT_LIST ||
                    type == TYPE_TEXT_PREFERENCE || type == 18 || type == TYPE_APP_ICON || type == TYPE_CHOOSE_COLOR ||
                    type == TYPE_CHAT_APPEARANCE_PREVIEW || type == TYPE_CHAT_HEADER_PREVIEW || type == TYPE_COMPOSER_PREVIEW || type == TYPE_ORIGRAM_MENU_PREVIEW || type == TYPE_APPEARANCE_ASSETS_PREVIEW ||
                    type == TYPE_LOGIC_TOGGLE || type == TYPE_LOGIC_DROPDOWN || type == TYPE_LOGIC_TRANSITIONS || type == TYPE_LOGIC_BROWSER || type == TYPE_UTILITY_SPEECH ||
                    type == TYPE_SELECTION_PREVIEW || type >= TYPE_INTERFACE_HEADER && type <= TYPE_INTERFACE_MEDIA_PICKER;
        }

        private void showOptionsForTheme(Theme.ThemeInfo themeInfo, View anchor) {
            if (getParentActivity() == null || themeInfo.info != null && !themeInfo.themeLoaded || currentType == THEME_TYPE_NIGHT) {
                return;
            }

            boolean hasDelete = themeInfo.pathToFile != null && (themeInfo.info == null || !themeInfo.info.isDefault);
            boolean canEdit = themeInfo.pathToFile != null && (themeInfo.info == null || !themeInfo.info.isDefault && themeInfo.info.creator);
            if (anchor == null || !anchor.isAttachedToWindow()) return;
            java.util.function.IntConsumer action = which -> {
                if (getParentActivity() == null) return;
                if (which == 0) {
                    showThemeShare(themeInfo);
                } else if (which == 1) {
                    if (parentLayout != null) {
                        Theme.applyTheme(themeInfo);
                        parentLayout.rebuildAllFragmentViews(true, true);
                        new ThemeEditorView().show(getParentActivity(), themeInfo);
                    }
                } else if (which == 2) {
                    renameTheme(themeInfo);
                } else if (which == 3 && hasDelete) {
                    if (getParentActivity() == null) {
                        return;
                    }
                    AlertDialog.Builder builder1 = new AlertDialog.Builder(getParentActivity());
                    builder1.setTitle(getString("DeleteThemeTitle", R.string.DeleteThemeTitle));
                    builder1.setMessage(getString("DeleteThemeAlert", R.string.DeleteThemeAlert));
                    builder1.setPositiveButton(getString("Delete", R.string.Delete), (dialogInterface, i) -> {
                        MessagesController.getInstance(themeInfo.account).saveTheme(themeInfo, null, themeInfo == Theme.getCurrentNightTheme(), true);
                        if (Theme.deleteTheme(themeInfo)) {
                            parentLayout.rebuildAllFragmentViews(true, true);
                        }
                        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.themeListUpdated);
                    });
                    builder1.setNegativeButton(getString("Cancel", R.string.Cancel), null);
                    AlertDialog alertDialog = builder1.create();
                    showDialog(alertDialog);
                    TextView button = (TextView) alertDialog.getButton(DialogInterface.BUTTON_POSITIVE);
                    if (button != null) {
                        ThemeBind.textColor(button, Theme.key_text_RedBold);
                    }
                }
            };
            org.telegram.ui.Components.ItemOptions.makeOptions(ThemeActivity.this, anchor)
                    .setGravity(LocaleController.isRTL ? Gravity.LEFT : Gravity.RIGHT)
                    .add(R.drawable.msg_share, getString(R.string.ShareFile), () -> action.accept(0))
                    .addIf(canEdit, R.drawable.msg_edit, "ru".equals(org.telegram.messenger.OriGramSettingsStrings.language()) ? "Редактировать" : getString(R.string.Edit), () -> action.accept(1))
                    .add(R.drawable.msg_origram_rename, getString(R.string.Rename), () -> action.accept(2))
                    .addIf(hasDelete, R.drawable.msg_delete, getString(R.string.Delete), true, () -> action.accept(3))
                    .show();
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view;
            switch (viewType) {
                case TYPE_LOGIC_TOGGLE:
                    view = new LogicToggleCell(mContext);
                    break;
                case TYPE_LOGIC_TRANSITIONS:
                    view = new LogicTransitionCell(mContext);
                    break;
                case TYPE_LOGIC_DROPDOWN:
                    view = new LogicDropdownCell(mContext);
                    break;
                case TYPE_LOGIC_BROWSER:
                    view = new LogicBrowserCell(mContext);
                    break;
                case TYPE_UTILITY_SPEECH:
                    view = new UtilitySpeechCell(mContext);
                    break;
                case TYPE_LOGIC_HEADER:
                    TextView heading = OriGramSettingsCapsules.heading(mContext, getResourceProvider(), "");
                    heading.setPadding(dp(6), dp(10), dp(6), dp(6));
                    heading.setTypeface(AndroidUtilities.bold());
                    heading.setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
                    view = heading;
                    break;
                case TYPE_LOGIC_GAP:
                    view = new View(mContext);
                    view.setTag(RecyclerListView.TAG_NOT_SECTION);
                    view.setLayoutParams(new RecyclerView.LayoutParams(-1, dp(8)));
                    break;
                case TYPE_TEXT_SETTING:
                    view = new TextSettingsCell(mContext);
                    break;
                case TYPE_TEXT_INFO_PRIVACY:
                    view = new TextInfoPrivacyCell(mContext);
                    break;
                case TYPE_SHADOW:
                    view = new ShadowSectionCell(mContext);
                    break;
                case TYPE_THEME_TYPE:
                    view = new ThemeTypeCell(mContext);
                    break;
                case TYPE_HEADER:
                    view = currentType == THEME_TYPE_BASIC ? new PersonalizationHeaderCell(mContext) : new HeaderCell(mContext);
                    break;
                case TYPE_BRIGHTNESS:
                    view = new ThemedBrightnessControlCell(mContext, BrightnessControlCell.TYPE_DEFAULT) {
                        @Override
                        protected void didChangedValue(float value) {
                            int oldValue = (int) (Theme.autoNightBrighnessThreshold * 100);
                            int newValue = (int) (value * 100);
                            Theme.autoNightBrighnessThreshold = value;
                            if (oldValue != newValue) {
                                RecyclerListView.Holder holder = (RecyclerListView.Holder) listView.findViewHolderForAdapterPosition(automaticBrightnessInfoRow);
                                if (holder != null) {
                                    TextInfoPrivacyCell cell = (TextInfoPrivacyCell) holder.itemView;
                                    cell.setText(LocaleController.formatString("AutoNightBrightnessInfo", R.string.AutoNightBrightnessInfo, (int) (100 * Theme.autoNightBrighnessThreshold)));
                                }
                                Theme.checkAutoNightThemeConditions(true);
                            }
                        }
                    };
                    break;
                case TYPE_TEXT_CHECK:
                    view = new TextCheckCell(mContext);
                    break;
                case TYPE_ORIGRAM_VIDEO_SEEK_INTERVAL:
                    view = new VideoSeekIntervalCell(mContext);
                    break;
                case TYPE_INTERFACE_HEADER:
                case TYPE_INTERFACE_TABS:
                case TYPE_INTERFACE_DRAWER:
                case TYPE_INTERFACE_CAMERA:
                case TYPE_INTERFACE_MEDIA_PICKER:
                case TYPE_SELECTION_PREVIEW: {
                    final int kind = viewType == TYPE_SELECTION_PREVIEW ? 5 : viewType - TYPE_INTERFACE_HEADER;
                    InterfaceOverviewSample preview = new InterfaceOverviewSample(mContext, kind);
                    view = new PersonalizationPreviewCell(mContext, interfaceOverviewTitle(kind), preview, () -> openInterfaceOverview(kind));
                    break;
                }
                case TYPE_APPEARANCE_ASSETS_PREVIEW: {
                    AppearanceAssetsPreview preview = new AppearanceAssetsPreview(mContext, true);
                    preview.setOnClickListener(v -> openAppearanceAssets());
                    view = new PersonalizationPreviewCell(mContext, appearanceAssetsTitle(), preview, ThemeActivity.this::openAppearanceAssets);
                    break;
                }
                case TYPE_ORIGRAM_MENU_PREVIEW: {
                    org.telegram.ui.Components.OriGramMessageMenuEditor.PassivePreview preview =
                            new org.telegram.ui.Components.OriGramMessageMenuEditor.PassivePreview(mContext, getResourceProvider(), section -> openMessageMenuEditor(section));
                    preview.setOverviewActive(() -> previewSettingsBackground == null);
                    preview.setSectionChangedListener(ThemeActivity.this::setMessageMenuPreviewSection);
                    view = new PersonalizationPreviewCell(mContext, org.telegram.ui.Components.OriGramMessageMenuEditor.title(),
                            preview, () -> preview.performClick());
                    break;
                }
                case TYPE_ORIGRAM_CHAT_LIST_PREVIEW: {
                    org.telegram.ui.Components.OriGramChatListEditor.PassivePreview preview =
                            new org.telegram.ui.Components.OriGramChatListEditor.PassivePreview(mContext, currentAccount, getResourceProvider(), page -> openChatListEditor(page));
                    view = new PersonalizationPreviewCell(mContext, getString(R.string.ChatList), preview, () -> preview.performClick());
                    break;
                }
                case TYPE_CHAT_HEADER_PREVIEW:
                case TYPE_COMPOSER_PREVIEW: {
                    boolean composer = viewType == TYPE_COMPOSER_PREVIEW;
                    ChatUiOverviewSample preview = new ChatUiOverviewSample(mContext, composer);
                    Runnable open = composer ? ThemeActivity.this::openComposerAppearance : ThemeActivity.this::openChatHeaderAppearance;
                    view = new PersonalizationPreviewCell(mContext, ogText(composer ? "composer_settings_title" : "chat_header_title"), preview, open);
                    break;
                }
                case TYPE_CHAT_APPEARANCE_PREVIEW: {
                    ThemePreviewMessagesCell preview = new ChatAppearancePreview(mContext) {
                        @Override
                        public boolean dispatchTouchEvent(MotionEvent event) {
                            return false;
                        }

                        @Override
                        public boolean onTouchEvent(MotionEvent event) {
                            return false;
                        }
                    };
                    preview.setContentDescription(getString(R.string.OriGramChatAppearance));
                    preview.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
                    for (ChatMessageCell cell : preview.getCells()) {
                        cell.setClickable(false);
                        cell.setLongClickable(false);
                        cell.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
                    }
                    view = new PersonalizationPreviewCell(mContext, getString(R.string.OriGramChatAppearance),
                            preview, ThemeActivity.this::toggleChatAppearance);
                    break;
                }
                case TYPE_TEXT_SIZE:
                    view = new TextSizeCell(mContext);
                    break;
                case TYPE_CHAT_LIST:
                    view = new ChatListCell(mContext) {
                        @Override
                        protected void didSelectChatType(boolean threeLines) {
                            SharedConfig.setUseThreeLinesLayout(threeLines);
                        }
                    };
                    break;
                case TYPE_NIGHT_THEME:
                    view = new NotificationsCheckCell(mContext, 21, 60, true);
                    break;
                case TYPE_THEME_LIST:
                    first = true;
                    themesHorizontalListCell = new ThemesHorizontalListCell(mContext, ThemeActivity.this, currentType, defaultThemes, darkThemes) {
                        private final Path overviewClip = new Path();

                        @Override public void draw(Canvas canvas) {
                            if (ThemeActivity.this.currentType != THEME_TYPE_BASIC) {
                                super.draw(canvas);
                                return;
                            }
                            int save = canvas.save();
                            clipThemeOverviewRow(canvas, this, overviewClip, true, !hasThemeAccents);
                            super.draw(canvas);
                            canvas.restoreToCount(save);
                        }

                        @Override public void onDraw(Canvas canvas) {
                            if (ThemeActivity.this.currentType == THEME_TYPE_BASIC) {
                                canvas.drawColor(OriGramSettingsCapsules.controlSurfaceColor(ThemeActivity.this.getResourceProvider()));
                            }
                            super.onDraw(canvas);
                        }

                        @Override
                        protected void showOptionsForTheme(Theme.ThemeInfo themeInfo, View anchor) {
                            listAdapter.showOptionsForTheme(themeInfo, anchor);
                        }

                        @Override
                        protected void updateRows() {
                            ThemeActivity.this.updateRows(false);
                        }
                    };
                    themesHorizontalListCell.setDrawDivider(hasThemeAccents);
                    themesHorizontalListCell.setFocusable(false);
                    view = themesHorizontalListCell;
                    view.setLayoutParams(themeOverviewRowParams(
                            currentType == THEME_TYPE_BASIC || currentType == THEME_TYPE_NIGHT ? ThemesHorizontalListCell.COMPACT_HEIGHT : 148, true));
                    if (currentType == THEME_TYPE_BASIC) {
                        view.setWillNotDraw(false);
                        ((ViewGroup) view).setClipToPadding(true);
                        view.setOverScrollMode(View.OVER_SCROLL_NEVER);
                    }
                    break;
                case TYPE_THEME_ACCENT_LIST: {
                    RecyclerListView accentsListView = new AccentCarousel(mContext) {
                        private final Path overviewClip = new Path();

                        @Override public void draw(Canvas canvas) {
                            if (ThemeActivity.this.currentType != THEME_TYPE_BASIC) {
                                super.draw(canvas);
                                return;
                            }
                            int save = canvas.save();
                            clipThemeOverviewRow(canvas, this, overviewClip, false, true);
                            super.draw(canvas);
                            canvas.restoreToCount(save);
                        }

                        @Override public void onDraw(Canvas canvas) {
                            if (ThemeActivity.this.currentType == THEME_TYPE_BASIC) {
                                canvas.drawColor(OriGramSettingsCapsules.controlSurfaceColor(ThemeActivity.this.getResourceProvider()));
                            }
                            super.onDraw(canvas);
                        }

                        @Override
                        public boolean onInterceptTouchEvent(MotionEvent e) {
                            if (getParent() != null && getParent().getParent() != null) {
                                getParent().getParent().requestDisallowInterceptTouchEvent(canScrollHorizontally(-1));
                            }
                            return super.onInterceptTouchEvent(e);
                        }
                    };
                    accentsListView.setFocusable(false);
                    accentsListView.setItemAnimator(null);
                    accentsListView.setLayoutAnimation(null);
                    accentsListView.setPadding(0, 0, 0, 0);
                    accentsListView.setClipToPadding(currentType == THEME_TYPE_BASIC);
                    if (currentType == THEME_TYPE_BASIC) {
                        accentsListView.setWillNotDraw(false);
                        accentsListView.setOverScrollMode(View.OVER_SCROLL_NEVER);
                    }
                    LinearLayoutManager accentsLayoutManager = new LinearLayoutManager(mContext);
                    accentsLayoutManager.setOrientation(LinearLayoutManager.HORIZONTAL);
                    accentsLayoutManager.setMeasurementCacheEnabled(false);
                    accentsListView.setLayoutManager(accentsLayoutManager);
                    ThemeAccentsListAdapter accentsAdapter = new ThemeAccentsListAdapter(mContext);
                    accentsListView.setAdapter(accentsAdapter);
                    accentsListView.setOnItemClickListener((view1, position) -> {
                        Theme.ThemeInfo currentTheme = currentType == THEME_TYPE_NIGHT ? Theme.getCurrentNightTheme() : Theme.getCurrentTheme();
                        if (position == accentsAdapter.getItemCount() - 1) {
                            presentFragment(new ThemePreviewActivity(currentTheme, false, ThemePreviewActivity.SCREEN_TYPE_ACCENT_COLOR, false, currentType == THEME_TYPE_NIGHT));
                        } else {
                            Theme.ThemeAccent accent = accentsAdapter.themeAccents.get(position);

                            if (currentTheme.currentAccentId != accent.id) {
                                if (currentType == THEME_TYPE_NIGHT && Theme.getActiveTheme() != currentTheme) {
                                    currentTheme.setCurrentAccentId(accent.id);
                                    Theme.saveThemeAccents(currentTheme, true, false, true, false);
                                } else {
                                    Theme.switchThemeWithReveal(currentTheme, currentType == THEME_TYPE_NIGHT, accent.id, view1);
                                }
                                EmojiThemes.saveCustomTheme(currentTheme, accent.id);
                                // Changing the primary accent must not disable auto-theme.
                            } else {
                                presentFragment(new ThemePreviewActivity(currentTheme, false, ThemePreviewActivity.SCREEN_TYPE_ACCENT_COLOR, accent.id >= 100, currentType == THEME_TYPE_NIGHT));
                            }
                        }

                        int left = view1.getLeft();
                        int right = view1.getRight();
                        if (left < 0) {
                            accentsListView.smoothScrollBy(left, 0);
                        } else if (right > accentsListView.getMeasuredWidth()) {
                            accentsListView.smoothScrollBy(right - accentsListView.getMeasuredWidth(), 0);
                        }

                        int count = accentsListView.getChildCount();
                        for (int a = 0; a < count; a++) {
                            View child = accentsListView.getChildAt(a);
                            if (child instanceof InnerAccentView) {
                                ((InnerAccentView) child).updateCheckedState(true);
                            }
                        }
                    });
                    accentsListView.setOnItemLongClickListener((view12, position) -> {
                        if (position < 0 || position >= accentsAdapter.themeAccents.size()) {
                            return false;
                        }
                        Theme.ThemeAccent accent = accentsAdapter.themeAccents.get(position);
                        if (accent.id >= 100 && !accent.isDefault) {
                            AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity());
                            CharSequence[] items = new CharSequence[]{
                                    getString("OpenInEditor", R.string.OpenInEditor),
                                    getString("ShareTheme", R.string.ShareTheme),
                                    accent.info != null && accent.info.creator ? getString("ThemeSetUrl", R.string.ThemeSetUrl) : null,
                                    getString("DeleteTheme", R.string.DeleteTheme)
                            };
                            int[] icons = new int[]{
                                    R.drawable.msg_edit,
                                    R.drawable.msg_share,
                                    R.drawable.msg_link,
                                    R.drawable.msg_delete
                            };
                            builder.setItems(items, icons, (dialog, which) -> {
                                if (getParentActivity() == null) {
                                    return;
                                }
                                if (which == 0) {
                                    AlertsCreator.createThemeCreateDialog(ThemeActivity.this, which == 1 ? 2 : 1, accent.parentTheme, accent);
                                } else if (which == 1) {
                                    if (accent.info == null) {
                                        getMessagesController().saveThemeToServer(accent.parentTheme, accent);
                                        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.needShareTheme, accent.parentTheme, accent);
                                    } else {
                                        String link = "https://" + getMessagesController().linkPrefix + "/addtheme/" + accent.info.slug;
                                        showDialog(new ShareAlert(getParentActivity(), null, link, false, link, false));
                                    }
                                } else if (which == 2) {
                                    presentFragment(new ThemeSetUrlActivity(accent.parentTheme, accent, false));
                                } else if (which == 3) {
                                    if (getParentActivity() == null) {
                                        return;
                                    }
                                    AlertDialog.Builder builder1 = new AlertDialog.Builder(getParentActivity());
                                    builder1.setTitle(getString("DeleteThemeTitle", R.string.DeleteThemeTitle));
                                    builder1.setMessage(getString("DeleteThemeAlert", R.string.DeleteThemeAlert));
                                    builder1.setPositiveButton(getString("Delete", R.string.Delete), (dialogInterface, i) -> {
                                        if (Theme.deleteThemeAccent(accentsAdapter.currentTheme, accent, true)) {
                                            Theme.refreshThemeColors();
                                            Theme.switchThemeWithReveal(Theme.getActiveTheme(), currentType == THEME_TYPE_NIGHT, -1, null);
                                        }
                                    });
                                    builder1.setNegativeButton(getString("Cancel", R.string.Cancel), null);
                                    AlertDialog alertDialog = builder1.create();
                                    showDialog(alertDialog);
                                    TextView button = (TextView) alertDialog.getButton(DialogInterface.BUTTON_POSITIVE);
                                    if (button != null) {
                                        ThemeBind.textColor(button, Theme.key_text_RedBold);
                                    }
                                }
                            });
                            AlertDialog alertDialog = builder.create();
                            showDialog(alertDialog);
                            alertDialog.setItemColor(alertDialog.getItemsCount() - 1, Theme.getColor(Theme.key_text_RedBold), Theme.getColor(Theme.key_text_RedRegular));
                            return true;
                        }
                        return false;
                    });

                    view = accentsListView;
                    view.setLayoutParams(themeOverviewRowParams(62, false));
                    break;
                }
                case TYPE_BUBBLE_RADIUS:
                    view = new BubbleRadiusCell(mContext);
                    break;
                case TYPE_THEME_EDITOR_BUTTON:
                    view = new ThemeEditorButtonCell(mContext);
                    break;
                case TYPE_TEXT_PREFERENCE:
                default:
                    view = new TextCell(mContext);
                    break;
                case TYPE_SWIPE_GESTURE:
                    view = new SwipeGestureSettingsView(mContext, currentAccount);
                    break;
                case TYPE_THEME_PREVIEW:
                    ThemePreviewMessagesCell messagesCell = new ThemePreviewMessagesCell(mContext, parentLayout, 0) {
                        @Override
                        public boolean onInterceptTouchEvent(MotionEvent e) {
                            if (getParent() != null && getParent().getParent() != null) {
                                getParent().getParent().requestDisallowInterceptTouchEvent(canScrollHorizontally(-1));
                            }
                            return super.onInterceptTouchEvent(e);
                        }
                    };
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
                        messagesCell.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
                    }
                    view = messagesCell;
                    break;
                case TYPE_DEFAULT_THEMES_PREVIEW:
                    DefaultThemesPreviewCell cell = new DefaultThemesPreviewCell(mContext, ThemeActivity.this, currentType);
                    view = cell;
                    cell.setFocusable(false);
                    view.setLayoutParams(new RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                    break;
                case TYPE_SAVE_TO_GALLERY:
                    view = new RadioButtonCell(mContext);
                    break;
                case TYPE_APP_ICON:
                    view = new AppIconsSelectorCell(mContext, ThemeActivity.this, currentAccount);
                    break;
                case TYPE_CHOOSE_COLOR:
                    view = new PeerColorActivity.ChangeNameColorCell(currentAccount, 0, mContext, getResourceProvider());
                    break;
            }
            return new RecyclerListView.Holder(view);
        }

        @Override
        public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
            switch (holder.getItemViewType()) {
                case TYPE_LOGIC_TOGGLE:
                    ((LogicToggleCell) holder.itemView).bind(position);
                    break;
                case TYPE_LOGIC_TRANSITIONS:
                    ((LogicTransitionCell) holder.itemView).bind(position);
                    break;
                case TYPE_LOGIC_DROPDOWN:
                    ((LogicDropdownCell) holder.itemView).bind(position);
                    break;
                case TYPE_LOGIC_BROWSER:
                    ((LogicBrowserCell) holder.itemView).refresh();
                    break;
                case TYPE_UTILITY_SPEECH:
                    ((UtilitySpeechCell) holder.itemView).bind();
                    break;
                case TYPE_LOGIC_HEADER:
                    ((TextView) holder.itemView).setText(position == textToolsHeaderRow ? ogText("text_tools")
                            : position == pollsHeaderRow ? ogText("poll_settings")
                            : position == hidingHeaderRow ? ogText("hiding_category")
                            : position == messagesHeaderRow ? getString(R.string.MessagesSettings)
                            : position == otherHeaderRow ? getString(R.string.OtherSettings) : getString(R.string.MediaAndSoundSettings));
                    break;
                case TYPE_LOGIC_GAP:
                    break;
                case TYPE_ORIGRAM_VIDEO_SEEK_INTERVAL:
                    ((VideoSeekIntervalCell) holder.itemView).bind(position);
                    break;
                case TYPE_TEXT_SIZE:
                    ((TextSizeCell) holder.itemView).reload();
                    break;
                case TYPE_BUBBLE_RADIUS:
                    ((BubbleRadiusCell) holder.itemView).reload();
                    break;
                case TYPE_INTERFACE_HEADER:
                case TYPE_INTERFACE_TABS:
                case TYPE_INTERFACE_DRAWER:
                case TYPE_INTERFACE_CAMERA:
                case TYPE_INTERFACE_MEDIA_PICKER:
                case TYPE_SELECTION_PREVIEW:
                    ((InterfaceOverviewSample) previewContent(holder)).refresh();
                    break;
                case TYPE_APPEARANCE_ASSETS_PREVIEW:
                    ((AppearanceAssetsPreview) previewContent(holder)).refresh(false);
                    break;
                case TYPE_ORIGRAM_MENU_PREVIEW: {
                    org.telegram.ui.Components.OriGramMessageMenuEditor.PassivePreview preview =
                            (org.telegram.ui.Components.OriGramMessageMenuEditor.PassivePreview) previewContent(holder);
                    preview.setSelectedSection(getMessageMenuPreviewSection());
                    preview.refresh();
                    break;
                }
                case TYPE_ORIGRAM_CHAT_LIST_PREVIEW:
                    ((org.telegram.ui.Components.OriGramChatListEditor.PassivePreview) previewContent(holder)).refresh();
                    break;
                case TYPE_CHAT_HEADER_PREVIEW:
                case TYPE_COMPOSER_PREVIEW:
                    ((ChatUiOverviewSample) previewContent(holder)).refresh();
                    break;
                case TYPE_CHAT_APPEARANCE_PREVIEW: {
                    refreshChatPreviewCell((ThemePreviewMessagesCell) previewContent(holder));
                    break;
                }
                case TYPE_TEXT_SETTING: {
                    TextSettingsCell cell = (TextSettingsCell) holder.itemView;
                    if (position == chatListHeaderEditorRow) {
                        cell.setText(ogText("list_header_editor"), false);
                    } else if (position == mainTabsEditorRow) {
                        cell.setText(ogText("main_tabs_editor"), false);
                    } else if (position == drawerEditorRow) {
                        cell.setText(ogText("main_tabs_open_drawer"), false);
                    } else if (position == cameraEditorRow) {
                        cell.setText(getString(R.string.OriGramCameraCamera), false);
                    } else if (position == systemFontRow && currentType == THEME_TYPE_BASIC) {
                        boolean requested = org.telegram.messenger.OriGramSystemFonts.requested(cell.getContext());
                        String value = ogText(requested ? "system_font_android" : "system_font_telegram");
                        if (org.telegram.messenger.OriGramSystemFonts.pending(cell.getContext())) value += " · " + ogText("icon_pack_pending");
                        cell.setTextAndValue(ogText("system_font_title"), value, false);
                    } else if (position == localEmojiRow && currentType == THEME_TYPE_BASIC) {
                        String value = org.telegram.messenger.OriGramLocalEmoji.requestedName(cell.getContext());
                        if (value.isEmpty()) value = ogText("local_emoji_native");
                        if (localEmojiBusy) value = ogText("local_emoji_importing");
                        else if (org.telegram.messenger.OriGramLocalEmoji.pending(cell.getContext())) value += " · " + ogText("icon_pack_pending");
                        cell.setTextAndValue(ogText("local_emoji_title"), value, false);
                    } else if (position == iconPackRow && currentType == THEME_TYPE_BASIC) {
                        int requested = org.telegram.messenger.OriGramIconPacks.getRequestedPack();
                        String value = iconPackName(requested);
                        Context context = cell.getContext();
                        int enabled = 0;
                        for (org.telegram.messenger.OriGramIconStack.Layer layer : org.telegram.messenger.OriGramCustomIconPack.getRequestedLayers()) {
                            if (layer.enabled) enabled++;
                        }
                        if (enabled > 0) value += " + " + enabled;
                        if (customUiIconPackBusy) {
                            value = ogText("icon_pack_importing");
                        } else if (requested != org.telegram.messenger.OriGramIconPacks.getSelectedPack()
                                || org.telegram.messenger.OriGramCustomIconPack.isPending(context)) {
                            value += " · " + org.telegram.messenger.OriGramSettingsStrings.ogText("icon_pack_pending");
                        }
                        cell.setTextAndValue(org.telegram.messenger.OriGramSettingsStrings.ogText("icon_pack_title"), value, false);
                    } else if (position == chatListRow && currentType == THEME_TYPE_BASIC) {
                        cell.setText(getString(R.string.ChatList), false);
                    } else if (position == nightThemeRow) {
                        if (Theme.selectedAutoNightType == Theme.AUTO_NIGHT_TYPE_NONE || Theme.getCurrentNightTheme() == null) {
                            cell.setTextAndValue(getString(R.string.AutoNightTheme), getString(R.string.AutoNightThemeOff), false);
                        } else {
                            cell.setTextAndValue(getString(R.string.AutoNightTheme), Theme.getCurrentNightThemeName(), false);
                        }
                    } else if (position == scheduleFromRow) {
                        int currentHour = Theme.autoNightDayStartTime / 60;
                        int currentMinute = (Theme.autoNightDayStartTime - currentHour * 60);
                        cell.setTextAndValue(getString("AutoNightFrom", R.string.AutoNightFrom), String.format("%02d:%02d", currentHour, currentMinute), true);
                    } else if (position == scheduleToRow) {
                        int currentHour = Theme.autoNightDayEndTime / 60;
                        int currentMinute = (Theme.autoNightDayEndTime - currentHour * 60);
                        cell.setTextAndValue(getString("AutoNightTo", R.string.AutoNightTo), String.format("%02d:%02d", currentHour, currentMinute), false);
                    } else if (position == scheduleUpdateLocationRow) {
                        cell.setTextAndValue(getString("AutoNightUpdateLocation", R.string.AutoNightUpdateLocation), Theme.autoNightCityName, false);
                    } else if (position == contactsSortRow) {
                        String value;
                        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
                        int sort = preferences.getInt("sortContactsBy", 0);
                        if (sort == 0) {
                            value = getString("Default", R.string.Default);
                        } else if (sort == 1) {
                            value = getString("FirstName", R.string.SortFirstName);
                        } else {
                            value = getString("LastName", R.string.SortLastName);
                        }
                        cell.setTextAndValue(getString("SortBy", R.string.SortBy), value, true);
                    } else if (position == contactsReimportRow) {
                        cell.setText(getString("ImportContacts", R.string.ImportContacts), true);
                    } else if (position == distanceRow) {
                        String value;
                        if (SharedConfig.distanceSystemType == 0) {
                            value = getString("DistanceUnitsAutomatic", R.string.DistanceUnitsAutomatic);
                        } else if (SharedConfig.distanceSystemType == 1) {
                            value = getString("DistanceUnitsKilometers", R.string.DistanceUnitsKilometers);
                        } else {
                            value = getString("DistanceUnitsMiles", R.string.DistanceUnitsMiles);
                        }
                        cell.setTextAndValue(getString("DistanceUnits", R.string.DistanceUnits), value, updateDistance, otherSectionRow >= 0);
                        updateDistance = false;
                    } else if (position == searchEngineRow) {
                        cell.setTextAndValue(getString(R.string.SearchEngine), SearchEngine.getCurrent().name, updateSearchEngine, false);
                    } else if (position == bluetoothScoRow) {
                        cell.setTextAndValue(getString(R.string.MicrophoneForVoiceMessages), getString(SharedConfig.recordViaSco ? R.string.MicrophoneForVoiceMessagesSco : R.string.MicrophoneForVoiceMessagesBuiltIn), updateRecordViaSco, false);
                        updateRecordViaSco = false;
                    }
                    break;
                }
                case TYPE_TEXT_INFO_PRIVACY: {
                    TextInfoPrivacyCell cell = (TextInfoPrivacyCell) holder.itemView;
                    cell.setFixedSize(0);
                    if (position == automaticBrightnessInfoRow) {
                        cell.setText(LocaleController.formatString("AutoNightBrightnessInfo", R.string.AutoNightBrightnessInfo, (int) (100 * Theme.autoNightBrighnessThreshold)));
                    } else if (position == scheduleLocationInfoRow) {
                        cell.setText(getLocationSunString());
                    } else if (position == swipeGestureInfoRow) {
                        cell.setText(getString("ChatListSwipeGestureInfo", R.string.ChatListSwipeGestureInfo));

                    } else if (position == liteModeInfoRow) {
                        cell.setText(getString("LiteModeInfo", R.string.LiteModeInfo));
                    } else {
                        cell.setFixedSize(12);
                        cell.setText("");
                    }
                    break;
                }
                case TYPE_SHADOW: {
                    break;
                }
                case TYPE_THEME_TYPE: {
                    ThemeTypeCell typeCell = (ThemeTypeCell) holder.itemView;
                    if (position == nightDisabledRow) {
                        typeCell.setValue(getString("AutoNightDisabled", R.string.AutoNightDisabled), Theme.selectedAutoNightType == Theme.AUTO_NIGHT_TYPE_NONE, true);
                    } else if (position == nightScheduledRow) {
                        typeCell.setValue(getString("AutoNightScheduled", R.string.AutoNightScheduled), Theme.selectedAutoNightType == Theme.AUTO_NIGHT_TYPE_SCHEDULED, true);
                    } else if (position == nightAutomaticRow) {
                        typeCell.setValue(getString("AutoNightAdaptive", R.string.AutoNightAdaptive), Theme.selectedAutoNightType == Theme.AUTO_NIGHT_TYPE_AUTOMATIC, nightSystemDefaultRow != -1);
                    } else if (position == nightSystemDefaultRow) {
                        typeCell.setValue(getString("AutoNightSystemDefault", R.string.AutoNightSystemDefault), Theme.selectedAutoNightType == Theme.AUTO_NIGHT_TYPE_SYSTEM, false);
                    }
                    break;
                }
                case TYPE_HEADER: {
                    HeaderCell headerCell = (HeaderCell) holder.itemView;
                    headerCell.getTextView().setGravity((LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL);
                    if (position == scheduleHeaderRow) {
                        headerCell.setText(getString("AutoNightSchedule", R.string.AutoNightSchedule));
                    } else if (position == automaticHeaderRow) {
                        headerCell.setText(getString("AutoNightBrightness", R.string.AutoNightBrightness));
                    } else if (position == preferedHeaderRow) {
                        headerCell.setText(getString(R.string.OriGramAlternativeTheme));
                    } else if (position == settingsRow) {
                        headerCell.setText(getString("SETTINGS", R.string.SETTINGS));
                    } else if (position == themeHeaderRow) {
                        headerCell.setText(getString(R.string.OriGramThemes));
                        headerCell.getTextView().setGravity(Gravity.CENTER);
                    } else if (position == textSizeHeaderRow) {
                        headerCell.setText(getString("TextSizeHeader", R.string.TextSizeHeader));
                    } else if (position == chatListHeaderRow) {
                        headerCell.setText(getString("ChatList", R.string.ChatList));
                    } else if (position == bubbleRadiusHeaderRow) {
                        headerCell.setText(getString("BubbleRadius", R.string.BubbleRadius));
                    } else if (position == swipeGestureHeaderRow) {
                        headerCell.setText(getString("ChatListSwipeGesture", R.string.ChatListSwipeGesture));
                    } else if (position == selectThemeHeaderRow) {
                        headerCell.setText(getString("SelectTheme", R.string.SelectTheme));
                    } else if (position == appIconHeaderRow) {
                        headerCell.setText(getString(R.string.OriGramIconShort));
                        headerCell.getTextView().setGravity(Gravity.CENTER);
                    } else if (position == displayHeaderRow) {
                        headerCell.setText(ogText("message_display"));
                    } else if (position == textToolsHeaderRow) {
                        headerCell.setText(ogText("text_tools"));
                    } else if (position == pollsHeaderRow) {
                        headerCell.setText(ogText("poll_settings"));
                    } else if (position == messagesHeaderRow) {
                        headerCell.setText(getString(R.string.MessagesSettings));
                    } else if (position == otherHeaderRow) {
                        headerCell.setText(getString("OtherSettings", R.string.OtherSettings));

                    } else if (position == mediaSoundHeaderRow) {
                        headerCell.setText(getString("MediaAndSoundSettings", R.string.MediaAndSoundSettings));
                    }
                    break;
                }
                case TYPE_BRIGHTNESS: {
                    BrightnessControlCell cell = (BrightnessControlCell) holder.itemView;
                    cell.setProgress(Theme.autoNightBrighnessThreshold);
                    break;
                }
                case TYPE_TEXT_CHECK: {
                    TextCheckCell textCheckCell = (TextCheckCell) holder.itemView;
                    if (position == appIconSystemRow) {
                        textCheckCell.setTextAndValueAndCheck(
                                OriGramSystemIconInstaller.text(R.string.OriGramSystemIcon),
                                OriGramSystemIconInstaller.text(R.string.OriGramSystemIconInfo),
                                OriGramSystemIconInstaller.isSystemMode(), true, false);
                    } else if (position == scheduleLocationRow) {
                        textCheckCell.setTextAndCheck(getString("AutoNightLocation", R.string.AutoNightLocation), Theme.autoNightScheduleByLocation, true);
                    } else if (position == enableAnimationsRow) {
                        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
                        textCheckCell.setTextAndCheck(getString("EnableAnimations", R.string.EnableAnimations), preferences.getBoolean("view_animations", true), true);
                    } else if (position == showSecondsRow) {
                        textCheckCell.setTextAndCheck(getString(R.string.OriGramShowSeconds), SharedConfig.oriGramChatSeconds, true);
                    } else if (messageOptions.get(position) != null) {
                        MessageOption option = messageOptions.get(position);
                        if (option == MessageOption.ZALGO) {
                            textCheckCell.setTextAndValueAndCheck(ogText(option.key), ogText("hide_zalgo_info"), option.enabled(), true, false);
                            textCheckCell.getValueTextView().setText(zalgoHint());
                        } else if (option == MessageOption.VOLUME_KEY_PLAYBACK) {
                            textCheckCell.setTextAndValueAndCheck(ogText(option.key), ogText(option.key + "_info"),
                                    option.enabled(), true, true);
                        } else if (option == MessageOption.GOOGLE_FALLBACK || option == MessageOption.CLEAN_LINKS || option == MessageOption.POLL_RESULTS || option == MessageOption.KEEP_POSITION
                                || option == MessageOption.RELATIVE_SEEN || option == MessageOption.DISMISS_KEYBOARD || option == MessageOption.MANUAL_WIDGET_LAUNCH) {
                            textCheckCell.setTextAndValueAndCheck(ogText(option.key), ogText(option.key + "_info"),
                                    option.enabled(), true, messageOptions.get(position + 1) != null);
                        } else {
                            textCheckCell.setTextAndCheck(ogText(option.key), option.enabled(), messageOptions.get(position + 1) != null);
                        }
                    } else if (position == commentAfterForwardRow) {
                        textCheckCell.setTextAndCheck(ogText("comment_after_forward"), SharedConfig.commentAfterForward(), true);
                    } else if (position == sendByEnterRow) {
                        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
                        textCheckCell.setTextAndCheck(getString("SendByEnter", R.string.SendByEnter), preferences.getBoolean("send_by_enter", false), true);
                    } else if (position == raiseToSpeakRow) {
                        textCheckCell.setTextAndValueAndCheck(getString("RaiseToSpeak", R.string.RaiseToSpeak), getString("RaiseToSpeakInfo", R.string.RaiseToSpeakInfo), SharedConfig.raiseToSpeak, true, true);
                    } else if (position == raiseToListenRow) {
                        textCheckCell.setTextAndValueAndCheck(getString("RaiseToListen", R.string.RaiseToListen), getString("RaiseToListenInfo", R.string.RaiseToListenInfo), SharedConfig.raiseToListen, true, true);
                    } else if (position == nextMediaTapRow) {
                        textCheckCell.setTextAndValueAndCheck(getString("NextMediaTap", R.string.NextMediaTap), getString("NextMediaTapInfo", R.string.NextMediaTapInfo), SharedConfig.nextMediaTap, true, true);
                    } else if (position == pauseOnRecordRow) {
                        textCheckCell.setTextAndValueAndCheck(getString(R.string.PauseMusicOnRecord), getString("PauseMusicOnRecordInfo", R.string.PauseMusicOnRecordInfo), SharedConfig.pauseMusicOnRecord, true, true);
                    } else if (position == pauseOnMediaRow) {
                        textCheckCell.setTextAndCheck(getString(R.string.PauseMusicOnMedia), SharedConfig.pauseMusicOnMedia, true);
                    } else if (position == directShareRow) {
                        textCheckCell.setTextAndValueAndCheck(getString("DirectShare", R.string.DirectShare), getString("DirectShareInfo", R.string.DirectShareInfo), SharedConfig.directShare, true, true);

                    }
                    break;
                }
                case TYPE_NIGHT_THEME: {
                    NotificationsCheckCell checkCell = (NotificationsCheckCell) holder.itemView;
                    if (position == nightThemeRow) {
                        boolean enabled = Theme.selectedAutoNightType != Theme.AUTO_NIGHT_TYPE_NONE;
                        String value = enabled ? Theme.getCurrentNightThemeName() : getString("AutoNightThemeOff", R.string.AutoNightThemeOff);
                        if (enabled) {
                            String type;
                            if (Theme.selectedAutoNightType == Theme.AUTO_NIGHT_TYPE_SCHEDULED) {
                                type = getString("AutoNightScheduled", R.string.AutoNightScheduled);
                            } else if (Theme.selectedAutoNightType == Theme.AUTO_NIGHT_TYPE_SYSTEM) {
                                type = getString("AutoNightSystemDefault", R.string.AutoNightSystemDefault);
                            } else {
                                type = getString("AutoNightAdaptive", R.string.AutoNightAdaptive);
                            }
                            value = type + " " + value;
                        }
                        checkCell.setTextAndValueAndIconAndCheck(getString("AutoNightTheme", R.string.AutoNightTheme), value, R.drawable.menu_night_mode_24, enabled, 0, false, true);
                    } else if (position == browserRow) {
                        checkCell.setTextAndValueAndIconAndCheck(getString(R.string.InappBrowser), getString(R.string.InappBrowserInfo), R.drawable.msg2_language, getMessagesController().isWebBrowserInAppEnabled(), 0, false, speechRow >= 0);
                    }
                    break;
                }
                case TYPE_THEME_LIST: {
                    if (first) {
                        themesHorizontalListCell.scrollToCurrentTheme(themeOverviewWidth(), false);
                        first = false;
                    }
                    break;
                }
                case TYPE_THEME_ACCENT_LIST: {
                    RecyclerListView accentsList = (RecyclerListView) holder.itemView;
                    ThemeAccentsListAdapter adapter = (ThemeAccentsListAdapter) accentsList.getAdapter();
                    Theme.ThemeInfo target = currentType == THEME_TYPE_NIGHT ? Theme.getCurrentNightTheme() : Theme.getCurrentTheme();
                    boolean center = !adapter.initialScrollDone || adapter.currentTheme != target;
                    adapter.notifyDataSetChanged();
                    if (center) {
                        adapter.initialScrollDone = true;
                        int pos = adapter.findCurrentAccent();
                        if (pos == -1) pos = adapter.getItemCount() - 1;
                        if (pos >= 0) {
                            int width = accentsList.getMeasuredWidth() > 0 ? accentsList.getMeasuredWidth() : themeOverviewWidth();
                            if (width <= 0) width = dp(372);
                            int visible = visibleAccentCount(width, adapter.getItemCount());
                            int firstAccent = pos < visible ? 0 : Math.min(pos - visible / 2, Math.max(0, adapter.getItemCount() - visible));
                            ((LinearLayoutManager) accentsList.getLayoutManager()).scrollToPositionWithOffset(firstAccent, 0);
                        }
                    }
                    break;
                }
                case TYPE_THEME_EDITOR_BUTTON:
                    ((ThemeEditorButtonCell) holder.itemView).updateColors();
                    break;
                case TYPE_TEXT_PREFERENCE: {
                    TextCell cell = (TextCell) holder.itemView;
                    cell.heightDp = 48;
                    if (position == backgroundRow) {
                        cell.setSubtitle(null);
                        cell.setColors(Theme.key_windowBackgroundWhiteBlueText4, Theme.key_windowBackgroundWhiteBlueText4);
                        cell.setTextAndIcon(getString(R.string.ChangeChatBackground), R.drawable.msg_background, changeUserColor >= 0);
                    } else if (position == editThemeRow) {
                        cell.setSubtitle(null);
                        cell.setColors(Theme.key_windowBackgroundWhiteBlueText4, Theme.key_windowBackgroundWhiteBlueText4);
                        cell.setTextAndIcon(getString(R.string.EditCurrentTheme), R.drawable.msg_theme, true);
                    } else if (position == createNewThemeRow) {
                        cell.setSubtitle(null);
                        cell.setColors(Theme.key_windowBackgroundWhiteBlueText4, Theme.key_windowBackgroundWhiteBlueText4);
                        cell.setTextAndIcon(getString(R.string.CreateNewTheme), R.drawable.msg_colors, false);
                    } else if (position == liteModeRow) {
                        cell.setColors(Theme.key_dialogIcon, Theme.key_windowBackgroundWhiteBlackText);
                        cell.setTextAndIcon(getString(R.string.LiteMode), R.drawable.msg2_animations, true);
                        cell.setSubtitle(getString(R.string.LiteModeInfo));
                        cell.heightDp = 60;
                        cell.offsetFromImage = 64;
                        cell.imageLeft = 20;
                    } else if (position == stickersRow) {
                        cell.setColors(Theme.key_dialogIcon, Theme.key_windowBackgroundWhiteBlackText);
                        cell.setTextAndIcon(getString(R.string.StickersName), R.drawable.msg2_sticker, true);
                        cell.setSubtitle(getString(R.string.StickersNameInfo2));
                        cell.offsetFromImage = 64;
                        cell.heightDp = 60;
                        cell.imageLeft = 20;
                    } else if (position == speechRow) {
                        cell.setColors(Theme.key_dialogIcon, Theme.key_windowBackgroundWhiteBlackText);
                        // [SPEECH-SETTINGS-ROW] user 11-27: the row is named as its page (Transcription); its second line says what is inside
                        cell.setTextAndIcon(LocaleController.getString(R.string.SpeechToTextPageTitle), R.drawable.msg2_speech, false);
                        cell.setSubtitle(LocaleController.getString(R.string.SpeechToTextDictationRowSubtitle));
                        cell.offsetFromImage = 64;
                        cell.heightDp = 60;
                        cell.imageLeft = 20;
                    }
                    break;
                }
                case TYPE_DEFAULT_THEMES_PREVIEW: {
                    DefaultThemesPreviewCell cell = (DefaultThemesPreviewCell) holder.itemView;
                    cell.updateDayNightMode();
                    break;
                }
                case TYPE_SAVE_TO_GALLERY: {
                    RadioButtonCell radioCell = (RadioButtonCell) holder.itemView;
                    if (position == saveToGalleryOption1Row) {
                        radioCell.setTextAndValue("save media only from peer chats", "",true, false);
                    } else {
                        radioCell.setTextAndValue("save media from all chats", "",true, false);
                    }

                    break;
                }
                case TYPE_CHOOSE_COLOR: {
                    PeerColorActivity.ChangeNameColorCell cell = (PeerColorActivity.ChangeNameColorCell) holder.itemView;
                    cell.set(getUserConfig().getCurrentUser());
                }
            }
        }

        @Override
        public void onViewAttachedToWindow(RecyclerView.ViewHolder holder) {
            int type = holder.getItemViewType();
            if (type == TYPE_THEME_TYPE) {
                ((ThemeTypeCell) holder.itemView).setTypeChecked(holder.getAdapterPosition() == Theme.selectedAutoNightType);
            }
        }

        @Override
        public int getItemViewType(int position) {
            if (currentType == THEME_TYPE_UTILITIES) {
                if (position == textToolsHeaderRow || position == pollsHeaderRow || position == hidingHeaderRow) return TYPE_LOGIC_HEADER;
                if (position == textToolsSectionRow || position == pollsSectionRow || position == hidingSectionRow || position == lastShadowRow) return TYPE_LOGIC_GAP;
                if (position == speechRow) return TYPE_UTILITY_SPEECH;
                return TYPE_LOGIC_TOGGLE;
            }
            if (currentType == THEME_TYPE_LOGIC) {
                if (position == messagesHeaderRow || position == otherHeaderRow || position == mediaSoundHeaderRow) return TYPE_LOGIC_HEADER;
                if (position == messagesSectionRow || position == otherSectionRow || position == mediaSoundSectionRow || position == lastShadowRow) return TYPE_LOGIC_GAP;
                if (position == predictiveBackStyleRow || position == glassModeRow) return TYPE_LOGIC_TRANSITIONS;
                if (position == videoSeekIntervalRow) return TYPE_ORIGRAM_VIDEO_SEEK_INTERVAL;
                if (position == distanceRow || position == bluetoothScoRow) return TYPE_LOGIC_DROPDOWN;
                if (position == browserRow) return TYPE_LOGIC_BROWSER;
                return TYPE_LOGIC_TOGGLE;
            }
            if (position == iconPackRow && currentType == THEME_TYPE_BASIC) return TYPE_APPEARANCE_ASSETS_PREVIEW;
            if (position == videoSeekIntervalRow) return TYPE_ORIGRAM_VIDEO_SEEK_INTERVAL;
            if (currentType == THEME_TYPE_BASIC) {
                if (position == chatHeaderPreviewRow) return TYPE_CHAT_HEADER_PREVIEW;
                if (position == composerPreviewRow) return TYPE_COMPOSER_PREVIEW;
                if (position == selectionEditorRow) return TYPE_SELECTION_PREVIEW;
                if (position == chatHeaderPreviewGap || position == composerPreviewGap || position == selectionOverviewGap) return TYPE_SHADOW;
                if (position == chatListHeaderEditorRow) return TYPE_INTERFACE_HEADER;
                if (position == mainTabsEditorRow) return TYPE_INTERFACE_TABS;
                if (position == drawerEditorRow) return TYPE_INTERFACE_DRAWER;
                if (position == cameraEditorRow) return TYPE_INTERFACE_CAMERA;
                if (position == mediaPickerEditorRow) return TYPE_INTERFACE_MEDIA_PICKER;
                if (position == headerOverviewGap || position == tabsOverviewGap ||
                        position == drawerOverviewGap || position == cameraOverviewGap || position == mediaPickerOverviewGap) return TYPE_SHADOW;
            }
            if (position == scheduleFromRow || position == distanceRow ||
                    position == scheduleToRow || position == scheduleUpdateLocationRow ||
                    position == contactsReimportRow || position == contactsSortRow ||
                    position == bluetoothScoRow || position == searchEngineRow || position == cameraEditorRow || position == drawerEditorRow || position == mainTabsEditorRow || position == chatListHeaderEditorRow) {
                return TYPE_TEXT_SETTING;
            } else if (position == automaticBrightnessInfoRow || position == scheduleLocationInfoRow || position == swipeGestureInfoRow || position == stickersInfoRow || position == liteModeInfoRow) {
                return TYPE_TEXT_INFO_PRIVACY;
            } else if (position == themeInfoRow || position == nightTypeInfoRow || position == scheduleFromToInfoRow ||
                    position == settings2Row || position == newThemeInfoRow || position == messageMenuInfoRow || position == chatListInfoRow || position == bubbleRadiusInfoRow ||
                    position == saveToGallerySectionRow || position == appIconShadowRow || position == lastShadowRow || position == stickersSectionRow ||
                    position == textToolsSectionRow ||
                    position == displaySectionRow || position == pollsSectionRow || position == hidingSectionRow ||
                    position == messagesSectionRow || position == mediaSoundSectionRow || position == otherSectionRow) {
                return TYPE_SHADOW;
            } else if (position == nightDisabledRow || position == nightScheduledRow || position == nightAutomaticRow || position == nightSystemDefaultRow) {
                return TYPE_THEME_TYPE;
            } else if (position == scheduleHeaderRow || position == automaticHeaderRow || position == preferedHeaderRow ||
                    position == settingsRow || position == themeHeaderRow || position == textSizeHeaderRow ||
                    position == chatListHeaderRow || position == bubbleRadiusHeaderRow || position == swipeGestureHeaderRow ||
                    position == selectThemeHeaderRow || position == appIconHeaderRow || position == mediaSoundHeaderRow ||
                    position == textToolsHeaderRow ||
                    position == displayHeaderRow || position == pollsHeaderRow ||
                    position == messagesHeaderRow || position == otherHeaderRow) {
                return TYPE_HEADER;
            } else if (position == automaticBrightnessRow) {
                return TYPE_BRIGHTNESS;
            } else if (messageOptions.get(position) != null || position == appIconSystemRow || position == scheduleLocationRow || position == sendByEnterRow || position == commentAfterForwardRow ||
                    position == raiseToSpeakRow || position == raiseToListenRow || position == pauseOnRecordRow ||
                    position == directShareRow || position == pauseOnMediaRow || position == nextMediaTapRow) {
                return TYPE_TEXT_CHECK;
            } else if (position == messageMenuEditorRow && currentType == THEME_TYPE_BASIC) {
                return TYPE_ORIGRAM_MENU_PREVIEW;
            } else if (position == chatAppearancePreviewRow) {
                return TYPE_CHAT_APPEARANCE_PREVIEW;
            } else if (position == showSecondsRow) {
                return TYPE_TEXT_CHECK;
            } else if (position == textSizeRow) {
                return TYPE_TEXT_SIZE;
            } else if (position == chatListRow) {
                return currentType == THEME_TYPE_BASIC ? TYPE_ORIGRAM_CHAT_LIST_PREVIEW : TYPE_CHAT_LIST;
            } else if (position == nightThemeRow || position == browserRow) {
                return TYPE_NIGHT_THEME;
            } else if (position == themeListRow) {
                return TYPE_THEME_LIST;
            } else if (position == themeAccentListRow) {
                return TYPE_THEME_ACCENT_LIST;
            } else if (position == bubbleRadiusRow) {
                return TYPE_BUBBLE_RADIUS;
            } else if (position == createNewThemeRow && currentType == THEME_TYPE_BASIC) {
                return TYPE_THEME_EDITOR_BUTTON;
            } else if (position == backgroundRow || position == editThemeRow || position == createNewThemeRow ||
                        position == liteModeRow || position == stickersRow || position == speechRow) {
                return TYPE_TEXT_PREFERENCE;
            } else if (position == swipeGestureRow) {
                return TYPE_SWIPE_GESTURE;
            } else if (position == themePreviewRow) {
                return TYPE_THEME_PREVIEW;
            } else if (position == themeListRow2) {
                return TYPE_DEFAULT_THEMES_PREVIEW;
            } else if (position == saveToGalleryOption1Row || position == saveToGalleryOption2Row) {
                return TYPE_SAVE_TO_GALLERY;
            } else if (position == appIconSelectorRow) {
                return TYPE_APP_ICON;
            } else if (position == changeUserColor) {
                return TYPE_CHOOSE_COLOR;
            }
            return TYPE_TEXT_SETTING;
        }
    }

    private AutoThemePanel autoThemePanel;
    private static final int AUTO_THEME_LOCATION_PERMISSION = 19731;

    private boolean hasAutoThemeLocationPermission() {
        Activity activity = getParentActivity();
        return Build.VERSION.SDK_INT < 23 || activity != null
                && activity.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    @Override
    public void onRequestPermissionsResultFragment(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResultFragment(requestCode, permissions, grantResults);
        if (requestCode == AUTO_THEME_LOCATION_PERMISSION && autoThemePanel != null) {
            autoThemePanel.onLocationPermissionResult();
        }
    }

    @Override
    public boolean dismissDialogOnPause(Dialog dialog) {
        if (autoThemePanel != null && dialog == autoThemePanel.sheet
                && (autoThemePanel.awaitingLocationPermission || autoThemePanel.awaitingLocationSettings)) {
            return false;
        }
        return super.dismissDialogOnPause(dialog);
    }

    private void showAutoThemeSheet() {
        if (getParentActivity() == null) return;
        final AutoThemePanel panel;
        try {
            panel = new AutoThemePanel(getParentActivity());
        } catch (RuntimeException e) {
            FileLog.e(e);
            autoThemePanel = null;
            return;
        }
        autoThemePanel = panel;
        if (showDialog(panel.sheet, dialog -> {
            Theme.saveAutoNightThemeConfig();
            if (autoThemePanel == panel) {
                autoThemePanel = null;
                stopLocationUpdate();
                if (panel.openingManualMap || panel.openingAlternativeWallpaper) {
                    AndroidUtilities.runOnUIThread(() -> {
                        if (!isPaused() && isLastFragment() && getParentActivity() != null && autoThemePanel == null) {
                            if (panel.openingManualMap) panel.openManualMap();
                            else panel.openAlternativeWallpaper();
                        }
                    });
                }
            }
        }) == null) {
            autoThemePanel = null;
        }
    }

    /** Native auto-night controls in a single, wrap-content OriGram bottom sheet. */
    private class AutoThemePanel {
        private final Context context;
        private final BottomSheet sheet;
        private final LinearLayout content;
        private final LinearLayout modesLayout;
        private final LinearLayout details;
        private final LinearLayout alternativeSection;
        private ThemesHorizontalListCell alternativeThemes;
        private ArrayList<Theme.ThemeInfo> alternativeDefaults, alternativeCustom;
        private final AutoThemeModeButton[] modeRows;
        private final int[] modes = {Theme.AUTO_NIGHT_TYPE_NONE, Theme.AUTO_NIGHT_TYPE_SCHEDULED,
                Theme.AUTO_NIGHT_TYPE_AUTOMATIC, Theme.AUTO_NIGHT_TYPE_SYSTEM};
        private final int[] names = {R.string.OriGramAutoThemeOffShort, R.string.OriGramAutoThemeScheduleShort,
                R.string.AutoNightAdaptive, R.string.AutoNightSystemDefault};
        private AutoThemeModeButton automaticLocationRow, manualLocationRow;
        private TextView sunInfo;
        private LinearLayout accentContainer;
        private android.widget.HorizontalScrollView accentScroll;
        private LinearLayout accentSwatches;
        private Theme.ThemeInfo renderedAccentTheme;
        private boolean awaitingLocationPermission;
        private boolean awaitingLocationSettings;
        private boolean awaitingGpsSettings;
        private boolean awaitingLocationFix;
        private boolean openingManualMap;
        private boolean openingAlternativeWallpaper;
        private int locationRequestGeneration;
        private boolean locationPermissionBlocked;

        AutoThemePanel(Context context) {
            this.context = context;
            BottomSheet.Builder builder = new BottomSheet.Builder(context, false, getResourceProvider());
            // WRAP_CONTENT lets the sheet shrink when disabled. AT_MOST from BottomSheet
            // caps it on shorter displays; nested scrolling handles the remaining content.
            androidx.core.widget.NestedScrollView scroll = new org.telegram.ui.Components.OriGramSheetMotion.AnimatedNestedScrollView(context);
            scroll.setFillViewport(false);
            scroll.setVerticalScrollBarEnabled(false);
            content = new LinearLayout(context);
            content.setOrientation(LinearLayout.VERTICAL);
            content.setPadding(dp(12), dp(12), dp(12), dp(8));
            scroll.addView(content, new FrameLayout.LayoutParams(-1, -2));
            builder.setCustomView(scroll);
            sheet = builder.create();
            sheet.setOriGramDragHandle(true);
            sheet.setOriGramModalHostRequested(true);
            sheet.setApplyBottomPadding(false);
            sheet.setOriGramNavigationScroll(scroll);
            sheet.setOriGramWindowHost(ThemeActivity.this, null);
            sheet.setCanDismissWithSwipe(false);
            sheet.setAllowNestedScroll(false);
            // Content scrolls independently; only the grab handle resizes the panel.
            scroll.setNestedScrollingEnabled(false);

            modesLayout = new LinearLayout(context);
            modesLayout.setOrientation(LinearLayout.VERTICAL);
            content.addView(modesLayout, LayoutHelper.createLinear(-1, -2));
            int count = Build.VERSION.SDK_INT >= 29 ? 4 : 3;
            modeRows = new AutoThemeModeButton[count];
            LinearLayout buttonRow = null;
            for (int i = 0; i < count; i++) {
                final int mode = modes[i];
                if (i % 2 == 0) {
                    buttonRow = new LinearLayout(context);
                    buttonRow.setOrientation(LinearLayout.HORIZONTAL);
                    buttonRow.setLayoutDirection(LocaleController.isRTL ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
                    LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
                    if (i > 0) rowParams.topMargin = dp(6);
                    modesLayout.addView(buttonRow, rowParams);
                } else {
                    buttonRow.addView(new View(context), new LinearLayout.LayoutParams(dp(6), 1));
                }
                AutoThemeModeButton row = modeRows[i] = new AutoThemeModeButton(context, mode, names[i]);
                int modeIcon = mode == Theme.AUTO_NIGHT_TYPE_SCHEDULED ? R.drawable.msg_stories_timer
                        : mode == Theme.AUTO_NIGHT_TYPE_AUTOMATIC ? R.drawable.msg_brightness_high
                        : mode == Theme.AUTO_NIGHT_TYPE_SYSTEM ? R.drawable.msg_newphone
                        : R.drawable.msg_disable;
                org.telegram.ui.Components.OriGramInlineLabelIcon.apply(row, modeIcon);
                buttonRow.addView(row, new LinearLayout.LayoutParams(0, -2, 1f));
                row.setOnClickListener(v -> {
                    if (Theme.selectedAutoNightType == mode) return;
                    Theme.setAutoNightType(mode);
                    for (int j = 0; j < modeRows.length; j++) {
                        modeRows[j].updateColors();
                    }
                    rebuildDetails(true);
                    saveAndApply();
                    awaitingLocationFix = false;
                    if (mode == Theme.AUTO_NIGHT_TYPE_SCHEDULED && Theme.autoNightScheduleByLocation && !Theme.autoNightManualLocation && hasAutoThemeLocationPermission() && isGpsAvailable()) {
                        selectAutomaticLocation();
                    } else {
                        stopLocationUpdate();
                    }
                });
            }
            details = new LinearLayout(context);
            details.setOrientation(LinearLayout.VERTICAL);
            content.addView(details, LayoutHelper.createLinear(-1, -2));
            alternativeSection = new LinearLayout(context);
            alternativeSection.setOrientation(LinearLayout.VERTICAL);
            content.addView(alternativeSection, LayoutHelper.createLinear(-1, -2));
            rebuildDetails(false);
        }

        private class AutoThemeModeButton extends org.telegram.ui.Components.OriGramPressMotion.Text implements Theme.Colorable {
            private final int mode;
            private final boolean fixedChecked;
            private final boolean toggle;

            AutoThemeModeButton(Context context, int mode, int title) {
                this(context, mode, getString(title), false, false);
            }

            AutoThemeModeButton(Context context, int mode, CharSequence title, boolean fixedChecked, boolean toggle) {
                super(context);
                this.mode = mode;
                this.fixedChecked = fixedChecked;
                this.toggle = toggle;
                setText(title);
                setGravity(Gravity.CENTER);
                setTextSize(15);
                setTypeface(AndroidUtilities.bold());
                setMaxLines(2);
                setMinimumHeight(dp(48));
                setPadding(dp(8), dp(8), dp(8), dp(8));
                setClickable(true);
                setFocusable(true);
                updateColors();
            }

            @Override public void updateColors() {
                boolean checked = isChecked();
                int base = OriGramSettingsCapsules.controlSurfaceColor(getResourceProvider());
                setTextColor(OriGramSettingsCapsules.selectionLabelColor(getResourceProvider(), checked));
                setBackground(Theme.createSimpleSelectorRoundRectDrawable(dp(16), base,
                        Theme.getColor(Theme.key_listSelector, getResourceProvider()), 0xFF000000));
                setSelected(checked);
            }

            @Override public void addColorKeys(HashSet<Integer> keys) {
                keys.add(Theme.key_featuredStickers_addButton);
                keys.add(Theme.key_featuredStickers_addButtonPressed);
                keys.add(Theme.key_featuredStickers_buttonText);
                keys.add(Theme.key_windowBackgroundWhite);
                keys.add(Theme.key_windowBackgroundGray);
                keys.add(Theme.key_dialogBackground);
                keys.add(Theme.key_windowBackgroundWhiteBlackText);
                keys.add(Theme.key_listSelector);
            }

            private boolean isChecked() {
                return mode >= 0 ? Theme.selectedAutoNightType == mode : fixedChecked;
            }

            @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(info);
                info.setClassName(mode >= 0 ? "android.widget.RadioButton" : toggle ? "android.widget.Switch" : "android.widget.Button");
                info.setCheckable(mode >= 0 || toggle);
                if (mode >= 0 || toggle) info.setChecked(isChecked());
            }
        }

        private void setRowBackground(View row) {
            ThemeBind.selectorBackground(row, Theme.createSimpleSelectorRoundRectDrawable(dp(12),
                    Theme.getColor(Theme.key_dialogBackground, getResourceProvider()),
                    Theme.getColor(Theme.key_listSelector, getResourceProvider()), 0xFF000000),
                    ThemeBind.of(Theme.key_dialogBackground), ThemeBind.of(Theme.key_listSelector), getResourceProvider());
        }

        private void saveAndApply() {
            Theme.saveAutoNightThemeConfig();
            Theme.checkAutoNightThemeConditions(true);
            if (listAdapter != null && createNewThemeRow >= 0) {
                listAdapter.notifyItemChanged(createNewThemeRow);
            }
        }

        private void addHeader(int title) {
            HeaderCell header = new PersonalizationHeaderCell(context);
            header.setText(getString(title));
            header.getTextView().setGravity(Gravity.CENTER);
            details.addView(header, LayoutHelper.createLinear(-1, -2));
        }

        private String compactSunTimes() {
            // Reuse the translated native labels, without the location-permission paragraph.
            String full = getLocationSunString();
            int split = full.lastIndexOf("\n\n");
            if (split >= 0) {
                String times = full.substring(split + 2).trim();
                // The native string lists sunset first, then sunrise. Show the day in chronological order.
                String[] parts = times.split("\\s*\\n\\s*", 2);
                if (parts.length == 2 && !parts[0].isEmpty() && !parts[1].isEmpty()) {
                    return parts[1] + "   ·   " + parts[0];
                }
            }
            return "🌅 " + timeText(Theme.autoNightSunriseTime) + "   ·   🌇 " + timeText(Theme.autoNightSunsetTime);
        }

        private TextView addSunTimes() {
            TextView info = new TextView(context);
            info.setTextSize(13);
            info.setGravity(Gravity.CENTER);
            info.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText2, getResourceProvider()));
            info.setText(compactSunTimes());
            info.setPadding(dp(4), dp(6), dp(4), dp(2));
            details.addView(info, LayoutHelper.createLinear(-1, -2));
            return info;
        }

        private void rebuildDetails(boolean animate) {
            if (animate) sheet.smoothContainerViewLayout();
            details.removeAllViews();
            automaticLocationRow = manualLocationRow = null;
            sunInfo = null;
            int mode = Theme.selectedAutoNightType;
            alternativeSection.setVisibility(mode == Theme.AUTO_NIGHT_TYPE_NONE ? View.GONE : View.VISIBLE);
            if (mode == Theme.AUTO_NIGHT_TYPE_NONE) return;
            Theme.ensureDistinctAutoTheme();

            if (mode == Theme.AUTO_NIGHT_TYPE_SCHEDULED) {
                addHeader(R.string.AutoNightSchedule);
                boolean byLocation = Theme.autoNightScheduleByLocation;
                automaticLocationRow = new AutoThemeModeButton(context, -1, locationLabel(false),
                        byLocation && !Theme.autoNightManualLocation, true);
                details.addView(automaticLocationRow, LayoutHelper.createLinear(-1, -2));
                automaticLocationRow.setOnClickListener(v -> selectAutomaticLocation());
                manualLocationRow = new AutoThemeModeButton(context, -1, locationLabel(true),
                        byLocation && Theme.autoNightManualLocation, true);
                details.addView(manualLocationRow, LayoutHelper.createLinear(-1, -2, 0, 6, 0, 0));
                manualLocationRow.setOnClickListener(v -> chooseSunLocation());
                if (byLocation) sunInfo = addSunTimes();
                LinearLayout times = new LinearLayout(context);
                times.setOrientation(LinearLayout.HORIZONTAL);
                times.setLayoutDirection(LocaleController.isRTL ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
                details.addView(times, LayoutHelper.createLinear(-1, -2, 0, 6, 0, 0));
                addTimeButton(times, true);
                times.addView(new View(context), new LinearLayout.LayoutParams(dp(6), 1));
                addTimeButton(times, false);
            } else if (mode == Theme.AUTO_NIGHT_TYPE_AUTOMATIC) {
                AppearanceSlider slider = new AppearanceSlider(context, false, true);
                details.addView(slider, LayoutHelper.createLinear(-1, -2, 0, 8, 0, 0));
            }

            refreshAlternativeThemes();
        }

        private CharSequence locationLabel(boolean manual) {
            String title = org.telegram.messenger.OriGramSettingsStrings.ogText(manual ? "auto_theme_geo_manual" : "auto_theme_geo");
            if (!Theme.autoNightScheduleByLocation || Theme.autoNightManualLocation != manual) return title;
            String name = Theme.autoNightCityName;
            if (TextUtils.isEmpty(name) && Math.abs(Theme.autoNightLocationLatitude) <= 90 && Math.abs(Theme.autoNightLocationLongitude) <= 180) {
                name = String.format(java.util.Locale.US, "%.4f, %.4f", Theme.autoNightLocationLatitude, Theme.autoNightLocationLongitude);
            }
            if (TextUtils.isEmpty(name)) return title;
            android.text.SpannableString label = new android.text.SpannableString(title + "\n" + name);
            label.setSpan(new android.text.style.RelativeSizeSpan(0.82f), title.length() + 1, label.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            return label;
        }

        private boolean isGpsAvailable() {
            Activity activity = getParentActivity();
            if (activity == null) return false;
            try {
                LocationManager manager = (LocationManager) activity.getSystemService(Context.LOCATION_SERVICE);
                if (manager == null) return false;
                if (Build.VERSION.SDK_INT >= 28) return manager.isLocationEnabled();
                return manager.isProviderEnabled(LocationManager.GPS_PROVIDER) || manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER);
            } catch (Exception e) {
                FileLog.e(e);
                return false;
            }
        }

        private void showGpsRequiredDialog() {
            Activity activity = getParentActivity();
            if (activity == null) return;
            org.telegram.ui.Components.OriGramGpsRequiredSheet.show(activity, getResourceProvider(), ThemeActivity.this, sheet, () -> {
                awaitingLocationSettings = true;
                awaitingGpsSettings = true;
                try {
                    activity.startActivity(new Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS));
                } catch (Exception e) {
                    awaitingLocationSettings = awaitingGpsSettings = false;
                    FileLog.e(e);
                }
            });
        }

        private void selectAutomaticLocation() {
            if (Theme.selectedAutoNightType != Theme.AUTO_NIGHT_TYPE_SCHEDULED || awaitingLocationPermission || awaitingLocationFix) return;
            if (!isGpsAvailable()) {
                showGpsRequiredDialog();
                return;
            }
            if (!hasAutoThemeLocationPermission()) {
                if (locationPermissionBlocked) openLocationSettings();
                else requestLocationPermission();
                return;
            }
            locationPermissionBlocked = false;
            Location last = null;
            try {
                LocationManager manager = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
                for (String provider : new String[]{LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER}) {
                    Location candidate = manager.getLastKnownLocation(provider);
                    if (candidate != null && (last == null || candidate.getTime() > last.getTime())) last = candidate;
                }
            } catch (Exception e) {
                FileLog.e(e);
            }
            if (last != null && Math.abs(System.currentTimeMillis() - last.getTime()) < 5 * 60 * 1000L) {
                acceptAutomaticLocation(last);
                return;
            }
            awaitingLocationFix = true;
            final int generation = ++locationRequestGeneration;
            automaticLocationRow.setText(getString(R.string.Loading));
            startLocationUpdate();
            AndroidUtilities.runOnUIThread(() -> {
                if (autoThemePanel != this || !awaitingLocationFix || generation != locationRequestGeneration) return;
                awaitingLocationFix = false;
                stopLocationUpdate();
                refreshLocation();
            }, 20000);
        }

        private void acceptAutomaticLocation(Location location) {
            if (autoThemePanel != this || Theme.selectedAutoNightType != Theme.AUTO_NIGHT_TYPE_SCHEDULED) return;
            awaitingLocationFix = false;
            stopLocationUpdate();
            Theme.autoNightManualLocation = false;
            Theme.autoNightScheduleByLocation = true;
            rebuildDetails(true);
            applySunLocation(location.getLatitude(), location.getLongitude());
        }

        private void requestLocationPermission() {
            Activity activity = getParentActivity();
            if (activity == null || Build.VERSION.SDK_INT < 23 || awaitingLocationPermission
                    || autoThemePanel != this || Theme.selectedAutoNightType != Theme.AUTO_NIGHT_TYPE_SCHEDULED) return;
            awaitingLocationPermission = true;
            try {
                activity.requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION,
                        Manifest.permission.ACCESS_FINE_LOCATION}, AUTO_THEME_LOCATION_PERMISSION);
            } catch (Exception e) {
                FileLog.e(e);
                onLocationPermissionResult();
            }
        }

        private void openLocationSettings() {
            Activity activity = getParentActivity();
            if (activity == null) return;
            try {
                awaitingLocationSettings = true;
                activity.startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        android.net.Uri.parse("package:" + activity.getPackageName())));
            } catch (Exception e) {
                awaitingLocationSettings = false;
                FileLog.e(e);
            }
        }

        private void onLocationPermissionResult() {
            if (!awaitingLocationPermission) return;
            awaitingLocationPermission = false;
            if (Theme.selectedAutoNightType != Theme.AUTO_NIGHT_TYPE_SCHEDULED) return;
            if (hasAutoThemeLocationPermission()) {
                selectAutomaticLocation();
            } else {
                Activity activity = getParentActivity();
                locationPermissionBlocked = activity != null && Build.VERSION.SDK_INT >= 23
                        && !activity.shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_COARSE_LOCATION);
                rebuildDetails(true);
            }
        }

        private void chooseSunLocation() {
            if (openingManualMap) return;
            awaitingLocationFix = false;
            stopLocationUpdate();
            openingManualMap = true;
            sheet.dismiss();
        }

        private void openManualMap() {
            Activity activity = getParentActivity();
            if (activity == null) return;
            ChatAttachAlert picker = new ChatAttachAlert(activity, ThemeActivity.this, false, false, false, getResourceProvider());
            picker.setAutoThemeLocationPicker(Theme.autoNightLocationLatitude, Theme.autoNightLocationLongitude);
            picker.setAllowEnterCaption(false);
            picker.setDelegate((button, arg, notify, scheduleDate, repeat, effect, invert, forceDocument, stars) -> {});
            picker.setLocationActivityDelegate((media, type, notify, scheduleDate, payStars) -> {
                if (media == null || media.geo == null) return;
                stopLocationUpdate();
                Theme.autoNightManualLocation = true;
                Theme.autoNightScheduleByLocation = true;
                applySunLocation(media.geo.lat, media.geo._long);
            });
            picker.init();
            if (showDialog(picker, dialog -> {
                picker.onDestroy();
                AndroidUtilities.runOnUIThread(() -> {
                    if (!isPaused() && getParentActivity() != null && autoThemePanel == null) showAutoThemeSheet();
                });
            }) == null) {
                picker.onDestroy();
                if (!isPaused() && autoThemePanel == null) showAutoThemeSheet();
            }
        }

        private void refreshAlternativeThemes() {
            if (Theme.selectedAutoNightType == Theme.AUTO_NIGHT_TYPE_NONE) return;
            ArrayList<Theme.ThemeInfo> defaults = new ArrayList<>();
            ArrayList<Theme.ThemeInfo> custom = new ArrayList<>();
            for (Theme.ThemeInfo info : Theme.themes) {
                if (info.info != null && info.info.document == null) continue;
                if (info.pathToFile == null) defaults.add(info);
                else custom.add(info);
            }
            Collections.sort(defaults, (a, b) -> Integer.compare(a.sortIndex, b.sortIndex));
            if (alternativeThemes != null && defaults.equals(alternativeDefaults) && custom.equals(alternativeCustom)) {
                alternativeThemes.notifyDataSetChanged(alternativeThemes.getWidth());
                alternativeThemes.setDrawDivider(Theme.getCurrentNightTheme().hasAccentColors());
                alternativeThemes.invalidate();
                refreshAccents();
                return;
            }
            alternativeDefaults = defaults;
            alternativeCustom = custom;
            alternativeSection.removeAllViews();
            HeaderCell header = new PersonalizationHeaderCell(context);
            header.setText(getString(R.string.OriGramAlternativeTheme));
            header.getTextView().setGravity(Gravity.CENTER);
            header.setHeight(24);
            alternativeSection.addView(header, LayoutHelper.createLinear(-1, -2));
            ThemesHorizontalListCell themes = new ThemesHorizontalListCell(context, ThemeActivity.this,
                    THEME_TYPE_NIGHT, defaults, custom) {
                private boolean initialPositionSet;

                @Override
                protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                    int width = View.MeasureSpec.getSize(widthMeasureSpec);
                    if (!initialPositionSet && width > 0) {
                        initialPositionSet = true;
                        scrollToCurrentTheme(width, false);
                    }
                    super.onMeasure(widthMeasureSpec, heightMeasureSpec);
                }

                @Override
                protected void updateRows() {
                    Theme.saveAutoNightThemeConfig();
                    setDrawDivider(Theme.getCurrentNightTheme().hasAccentColors());
                    invalidate();
                    refreshAccents();
                }
            };
            ThemeBind.backgroundColor(themes, Theme.key_dialogBackground);
            themes.setDrawDivider(Theme.getCurrentNightTheme().hasAccentColors());
            alternativeThemes = themes;
            alternativeSection.addView(themes, LayoutHelper.createLinear(-1, ThemesHorizontalListCell.COMPACT_HEIGHT));

            accentContainer = new LinearLayout(context);
            accentContainer.setOrientation(LinearLayout.VERTICAL);
            alternativeSection.addView(accentContainer, LayoutHelper.createLinear(-1, -2));
            AutoThemeModeButton wallpaper = new AutoThemeModeButton(context, -1,
                    getString(R.string.ChatBackground), false, false);
            org.telegram.ui.Components.OriGramInlineLabelIcon.apply(wallpaper, R.drawable.msg_background);
            alternativeSection.addView(wallpaper, LayoutHelper.createLinear(-1, -2, 0, 6, 0, 0));
            wallpaper.setOnClickListener(v -> {
                if (openingAlternativeWallpaper || openingManualMap) return;
                openingAlternativeWallpaper = true;
                sheet.dismiss();
            });
            refreshAccents();
        }

        private void openAlternativeWallpaper() {
            Theme.ThemeInfo target = Theme.getCurrentNightTheme();
            if (target == null) return;
            WallpapersListActivity browser = new WallpapersListActivity(WallpapersListActivity.TYPE_ALL);
            browser.setCurrentAccount(currentAccount);
            browser.setWallpaperTargetTheme(target);
            BaseFragment.BottomSheetParams params = new BaseFragment.BottomSheetParams();
            params.occupyNavigationBar = true;
            params.allowNestedScroll = false;
            params.onDismiss = () -> AndroidUtilities.runOnUIThread(() -> {
                if (!isPaused() && getParentActivity() != null && autoThemePanel == null) showAutoThemeSheet();
            });
            if (showAsSheet(browser, params) == null && autoThemePanel == null) showAutoThemeSheet();
        }

        private String timeText(int minutes) {
            return String.format("%02d:%02d", minutes / 60, minutes % 60);
        }

        private void addTimeButton(LinearLayout row, boolean from) {
            int title = from ? R.string.AutoNightFrom : R.string.AutoNightTo;
            int minutes = from ? Theme.autoNightDayStartTime : Theme.autoNightDayEndTime;
            AutoThemeModeButton button = new AutoThemeModeButton(context, -1,
                    getString(title) + "\n" + timeText(minutes), !Theme.autoNightScheduleByLocation, false);
            row.addView(button, new LinearLayout.LayoutParams(0, -2, 1f));
            button.setOnClickListener(v -> showTimeSheet(from, button));
        }

        private void showTimeSheet(boolean from, AutoThemeModeButton button) {
            int title = from ? R.string.AutoNightFrom : R.string.AutoNightTo;
            int current = from ? Theme.autoNightDayStartTime : Theme.autoNightDayEndTime;
            LinearLayout panel = new LinearLayout(context);
            panel.setOrientation(LinearLayout.VERTICAL);
            panel.setPadding(dp(12), dp(12), dp(12), dp(8));
            PersonalizationHeaderCell header = new PersonalizationHeaderCell(context);
            header.setText(getString(title));
            header.getTextView().setGravity(Gravity.CENTER);
            panel.addView(header, LayoutHelper.createLinear(-1, -2));

            LinearLayout wheels = new LinearLayout(context);
            wheels.setOrientation(LinearLayout.HORIZONTAL);
            wheels.setGravity(Gravity.CENTER);
            wheels.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            panel.addView(wheels, LayoutHelper.createLinear(-1, 150));
            org.telegram.ui.Components.NumberPicker hours = new org.telegram.ui.Components.NumberPicker(context, 22, getResourceProvider());
            hours.setMinValue(0);
            hours.setMaxValue(23);
            hours.setFormatter(value -> String.format(Locale.getDefault(), "%02d", value));
            hours.setValue(current / 60);
            hours.setWrapSelectorWheel(true);
            org.telegram.ui.Components.NumberPicker minutes = new org.telegram.ui.Components.NumberPicker(context, 22, getResourceProvider());
            minutes.setMinValue(0);
            minutes.setMaxValue(59);
            minutes.setFormatter(value -> String.format(Locale.getDefault(), "%02d", value));
            minutes.setValue(current % 60);
            minutes.setWrapSelectorWheel(true);
            wheels.addView(hours, new LinearLayout.LayoutParams(dp(88), -1));
            TextView colon = new TextView(context);
            colon.setText(":");
            colon.setTextSize(22);
            colon.setGravity(Gravity.CENTER);
            ThemeBind.textColor(colon, Theme.key_dialogTextBlack, getResourceProvider());
            wheels.addView(colon, new LinearLayout.LayoutParams(dp(20), -1));
            wheels.addView(minutes, new LinearLayout.LayoutParams(dp(88), -1));

            LinearLayout actions = new LinearLayout(context);
            actions.setOrientation(LinearLayout.HORIZONTAL);
            actions.setLayoutDirection(LocaleController.isRTL ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
            panel.addView(actions, LayoutHelper.createLinear(-1, -2, 0, 6, 0, 0));
            AutoThemeModeButton cancel = new AutoThemeModeButton(context, -1, getString(R.string.Cancel), false, false);
            AutoThemeModeButton save = new AutoThemeModeButton(context, -1, getString(R.string.Save), true, false);
            actions.addView(cancel, new LinearLayout.LayoutParams(0, -2, 1f));
            actions.addView(new View(context), new LinearLayout.LayoutParams(dp(6), 1));
            actions.addView(save, new LinearLayout.LayoutParams(0, -2, 1f));

            BottomSheet picker = new BottomSheet.Builder(context, false, getResourceProvider())
                    .setCustomView(panel).create();
            picker.setOriGramDragHandle(true);
            picker.setOriGramWindowHost(ThemeActivity.this, sheet);
            cancel.setOnClickListener(v -> picker.dismiss());
            save.setOnClickListener(v -> {
                hours.finishScroll();
                minutes.finishScroll();
                int time = hours.getValue() * 60 + minutes.getValue();
                if (from) Theme.autoNightDayStartTime = time;
                else Theme.autoNightDayEndTime = time;
                awaitingLocationFix = false;
                stopLocationUpdate();
                Theme.autoNightScheduleByLocation = false;
                picker.dismiss();
                rebuildDetails(true);
                saveAndApply();
            });
            // Keep the auto-theme sheet underneath; both share the Activity Back dispatcher
            // on supported devices. Older devices retain the existing dialog behavior.
            picker.attachOriGramModalChild(ThemeActivity.this, sheet);
            picker.show();
        }

        private void refreshLocation() {
            if (automaticLocationRow != null && !awaitingLocationFix) automaticLocationRow.setText(locationLabel(false));
            if (manualLocationRow != null) manualLocationRow.setText(locationLabel(true));
            if (sunInfo != null) sunInfo.setText(compactSunTimes());
        }

        private void refreshAccents() {
            if (accentContainer == null) return;
            Theme.ThemeInfo night = Theme.getCurrentNightTheme();
            boolean sameTheme = renderedAccentTheme == night;
            int oldScrollX = sameTheme && accentScroll != null ? accentScroll.getScrollX() : 0;
            if (!night.hasAccentColors() || night.themeAccents == null || night.themeAccents.isEmpty()) {
                accentContainer.removeAllViews();
                accentScroll = null;
                accentSwatches = null;
                renderedAccentTheme = night;
                return;
            }
            // Theme reveal sends themeAccentListUpdated even when no accent has changed.
            // Reuse the current swatches instead of recreating and centering the carousel.
            boolean reuse = sameTheme && accentScroll != null && accentScroll.getParent() == accentContainer
                    && accentSwatches != null && accentSwatches.getChildCount() == night.themeAccents.size() + 1;
            if (reuse) {
                for (int i = 0; i < night.themeAccents.size(); i++) {
                    View child = accentSwatches.getChildAt(i);
                    if (!(child instanceof InnerAccentView) || ((InnerAccentView) child).currentAccent != night.themeAccents.get(i)) {
                        reuse = false;
                        break;
                    }
                }
            }
            if (reuse) {
                for (int i = 0; i < night.themeAccents.size(); i++) {
                    InnerAccentView swatch = (InnerAccentView) accentSwatches.getChildAt(i);
                    if (swatch.checked != (night.currentAccentId == swatch.currentAccent.id)) swatch.updateCheckedState(true);
                    else swatch.invalidate();
                }
                InnerCustomAccentView custom = (InnerCustomAccentView) accentSwatches.getChildAt(night.themeAccents.size());
                custom.setTheme(night);
                custom.invalidate();
                return;
            }
            accentContainer.removeAllViews();
            android.widget.HorizontalScrollView scroll = new android.widget.HorizontalScrollView(context) {
                @Override
                protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                    if (getChildCount() != 0 && getChildAt(0) instanceof LinearLayout) {
                        LinearLayout row = (LinearLayout) getChildAt(0);
                        int width = MeasureSpec.getSize(widthMeasureSpec) - getPaddingLeft() - getPaddingRight();
                        int count = row.getChildCount();
                        for (int i = 0; i < count; i++) {
                            View child = row.getChildAt(i);
                            int slot = accentSlotWidth(width, count, i);
                            if (child.getLayoutParams().width != slot) {
                                child.getLayoutParams().width = slot;
                                child.requestLayout();
                            }
                        }
                    }
                    super.onMeasure(widthMeasureSpec, heightMeasureSpec);
                }
            };
            scroll.setHorizontalScrollBarEnabled(false);
            LinearLayout accents = new LinearLayout(context);
            accents.setOrientation(LinearLayout.HORIZONTAL);
            scroll.addView(accents, new FrameLayout.LayoutParams(-2, -2));
            accentContainer.addView(scroll, LayoutHelper.createLinear(-1, 62));
            accentScroll = scroll;
            accentSwatches = accents;
            renderedAccentTheme = night;
            for (Theme.ThemeAccent accent : night.themeAccents) {
                InnerAccentView swatch = new InnerAccentView(context);
                swatch.setThemeAndColor(night, accent);
                accents.addView(swatch, LayoutHelper.createLinear(62, 62));
                swatch.setOnClickListener(v -> {
                    if (night.currentAccentId == accent.id) {
                        openAccentEditor(night, accent.id >= 100);
                    } else {
                        if (Theme.getActiveTheme() == night && Theme.selectedAutoNightType != Theme.AUTO_NIGHT_TYPE_NONE) {
                            Theme.switchThemeWithReveal(night, true, accent.id, swatch);
                        } else {
                            night.setCurrentAccentId(accent.id);
                            Theme.saveThemeAccents(night, true, false, true, false);
                        }
                        EmojiThemes.saveCustomTheme(night, accent.id);
                        Theme.saveAutoNightThemeConfig();
                        for (int i = 0; i < accents.getChildCount(); i++) {
                            View child = accents.getChildAt(i);
                            if (child instanceof InnerAccentView) ((InnerAccentView) child).updateCheckedState(true);
                        }
                    }
                });
                if (!sameTheme && night.currentAccentId == accent.id) {
                    scroll.post(() -> {
                        if (accentScroll == scroll && (swatch.getLeft() < 0 || swatch.getRight() > scroll.getWidth())) {
                            scroll.scrollTo(Math.max(0, swatch.getLeft() - (scroll.getWidth() - swatch.getWidth()) / 2), 0);
                        }
                    });
                }
            }
            InnerCustomAccentView custom = new InnerCustomAccentView(context);
            custom.setTheme(night);
            accents.addView(custom, LayoutHelper.createLinear(62, 62));
            custom.setOnClickListener(v -> openAccentEditor(night, false));
            if (sameTheme) {
                scroll.post(() -> {
                    if (accentScroll == scroll) scroll.scrollTo(oldScrollX, 0);
                });
            }
        }

        private void openAccentEditor(Theme.ThemeInfo night, boolean edit) {
            sheet.dismiss();
            presentFragment(new ThemePreviewActivity(night, false, ThemePreviewActivity.SCREEN_TYPE_ACCENT_COLOR, edit, true));
        }
    }

    private class ThemeEditorButtonCell extends LinearLayout {
        private final FrameLayout editorButton;
        private final FrameLayout autoButton;
        private final TextView editorLabel;
        private final TextView autoLabel;

        ThemeEditorButtonCell(Context context) {
            super(context);
            setOrientation(LinearLayout.HORIZONTAL);
            setLayoutDirection(LocaleController.isRTL ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
            setPadding(dp(10), dp(4), dp(10), dp(8));

            // RecyclerListView only checks direct clickable children when dispatching taps.
            editorButton = new org.telegram.ui.Components.OriGramPressMotion.Frame(context);
            autoButton = new org.telegram.ui.Components.OriGramPressMotion.Frame(context);
            addView(editorButton, new LinearLayout.LayoutParams(0, -1, 1f));
            View gap = new View(context);
            addView(gap, new LinearLayout.LayoutParams(dp(6), -1));
            addView(autoButton, new LinearLayout.LayoutParams(0, -1, 1f));
            editorLabel = addLabel(context, editorButton, R.string.OriGramEditorShort);
            autoLabel = addLabel(context, autoButton, R.string.OriGramAutoThemeShort);
            org.telegram.ui.Components.OriGramInlineLabelIcon.apply(editorLabel, R.drawable.msg_colors);
            org.telegram.ui.Components.OriGramInlineLabelIcon.apply(autoLabel, R.drawable.menu_night_mode_24);
            editorButton.setOnClickListener(v -> createNewTheme());
            autoButton.setOnClickListener(v -> showAutoThemeSheet());
            setLayoutParams(new RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(60)));
            updateColors();
        }

        private TextView addLabel(Context context, FrameLayout button, int title) {
            button.setFocusable(true);
            button.setContentDescription(getString(title));
            TextView label = new TextView(context);
            label.setText(getString(title));
            label.setTextSize(14);
            label.setTypeface(AndroidUtilities.bold());
            label.setGravity(Gravity.CENTER);
            label.setMaxLines(2);
            label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            button.addView(label, LayoutHelper.createFrame(-1, -1, Gravity.CENTER, 8, 0, 8, 0));
            return label;
        }

        void updateColors() {
            int surface = Theme.getColor(Theme.key_windowBackgroundGray, getResourceProvider());
            int accent = Theme.getColor(Theme.key_windowBackgroundWhiteBlueText4, getResourceProvider());
            int pressed = Theme.getColor(Theme.key_listSelector, getResourceProvider());
            editorButton.setBackground(Theme.createSimpleSelectorRoundRectDrawable(dp(16), surface, pressed, 0xFF000000));
            autoButton.setBackground(Theme.createSimpleSelectorRoundRectDrawable(dp(16), surface, pressed, 0xFF000000));
            editorLabel.setTextColor(accent);
            autoLabel.setTextColor(accent);
            autoButton.setSelected(Theme.selectedAutoNightType != Theme.AUTO_NIGHT_TYPE_NONE);
            int mode = Theme.selectedAutoNightType;
            int modeName = mode == Theme.AUTO_NIGHT_TYPE_SCHEDULED ? R.string.AutoNightScheduled
                    : mode == Theme.AUTO_NIGHT_TYPE_AUTOMATIC ? R.string.AutoNightAdaptive
                    : mode == Theme.AUTO_NIGHT_TYPE_SYSTEM ? R.string.AutoNightSystemDefault : R.string.AutoNightDisabled;
            autoButton.setContentDescription(getString(R.string.OriGramAutoThemeShort) + ": " + getString(modeName));
        }
    }

    private static abstract class TintRecyclerListView extends RecyclerListView {
        TintRecyclerListView(Context context) {
            super(context);
        }
    }

    @Override
    public ArrayList<ThemeDescription> getThemeDescriptions() {
        ArrayList<ThemeDescription> themeDescriptions = new ArrayList<>();

        themeDescriptions.add(new ThemeDescription(listView, ThemeDescription.FLAG_CELLBACKGROUNDCOLOR, new Class[]{TextSettingsCell.class, TextCheckCell.class, HeaderCell.class, ThemeEditorButtonCell.class, BrightnessControlCell.class, ThemeTypeCell.class, TextSizeCell.class, BubbleRadiusCell.class, ChatListCell.class, NotificationsCheckCell.class, ThemesHorizontalListCell.class, TintRecyclerListView.class, TextCell.class, PeerColorActivity.ChangeNameColorCell.class, SwipeGestureSettingsView.class, DefaultThemesPreviewCell.class, AppIconsSelectorCell.class}, null, null, null, Theme.key_windowBackgroundWhite));

        themeDescriptions.add(new ThemeDescription(listView, ThemeDescription.FLAG_LISTGLOWCOLOR, null, null, null, null, Theme.key_actionBarDefault));






        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{TextCell.class}, new String[]{"textView"}, null, null, null, Theme.key_windowBackgroundWhiteBlueText4));
        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{TextCell.class}, new String[]{"imageView"}, null, null, null, Theme.key_windowBackgroundWhiteBlueText4));

        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{TextCheckCell.class}, new String[]{"checkBox"}, null, null, null, Theme.key_switchTrack));
        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{TextCheckCell.class}, new String[]{"checkBox"}, null, null, null, Theme.key_switchTrackChecked));





        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{ChatListCell.class}, null, null, null, Theme.key_radioBackground));
        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{ChatListCell.class}, null, null, null, Theme.key_radioBackgroundChecked));

        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{NotificationsCheckCell.class}, new String[]{"checkBox"}, null, null, null, Theme.key_switchTrack));
        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{NotificationsCheckCell.class}, new String[]{"checkBox"}, null, null, null, Theme.key_switchTrackChecked));
        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{TextSizeCell.class}, null, null, null, Theme.key_chat_messageTextIn));
        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{TextSizeCell.class}, null, null, null, Theme.key_chat_inReplyLine));
        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{TextSizeCell.class}, null, null, null, Theme.key_chat_outReplyLine));
        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{TextSizeCell.class}, null, null, null, Theme.key_chat_inReplyNameText));
        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{TextSizeCell.class}, null, null, null, Theme.key_chat_outReplyNameText));
        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{TextSizeCell.class}, null, null, null, Theme.key_chat_inReplyMessageText));
        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{TextSizeCell.class}, null, null, null, Theme.key_chat_outReplyMessageText));
        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{TextSizeCell.class}, null, null, null, Theme.key_chat_inReplyMediaMessageSelectedText));
        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{TextSizeCell.class}, null, null, null, Theme.key_chat_outReplyMediaMessageSelectedText));
        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{TextSizeCell.class}, null, null, null, Theme.key_chat_inTimeText));
        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{TextSizeCell.class}, null, null, null, Theme.key_chat_outTimeText));
        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{TextSizeCell.class}, null, null, null, Theme.key_chat_inTimeSelectedText));
        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{TextSizeCell.class}, null, null, null, Theme.key_chat_outTimeSelectedText));

        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{AppIconsSelectorCell.class}, null, null, null, Theme.key_windowBackgroundWhiteHintText));
        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{AppIconsSelectorCell.class}, null, null, null, Theme.key_windowBackgroundWhiteValueText));
        themeDescriptions.addAll(SimpleThemeDescription.createThemeDescriptions(() -> {
            for (int i = 0; i < listView.getChildCount(); i++) {
                View ch = listView.getChildAt(i);
                if (ch instanceof AppIconsSelectorCell) {
                    ((AppIconsSelectorCell) ch).getAdapter().notifyDataSetChanged();
                } else if (ch instanceof ThemeEditorButtonCell) {
                    ((ThemeEditorButtonCell) ch).updateColors();
                } else if (ch instanceof PeerColorActivity.ChangeNameColorCell) {
                    ((PeerColorActivity.ChangeNameColorCell) ch).updateColors();
                }
            }
            for (int i = 0; i < listView.getCachedChildCount(); i++) {
                View ch = listView.getCachedChildAt(i);
                if (ch instanceof AppIconsSelectorCell) {
                    ((AppIconsSelectorCell) ch).getAdapter().notifyDataSetChanged();
                } else if (ch instanceof ThemeEditorButtonCell) {
                    ((ThemeEditorButtonCell) ch).updateColors();
                } else if (ch instanceof PeerColorActivity.ChangeNameColorCell) {
                    ((PeerColorActivity.ChangeNameColorCell) ch).updateColors();
                }
            }
            for (int i = 0; i < listView.getHiddenChildCount(); i++) {
                View ch = listView.getHiddenChildAt(i);
                if (ch instanceof AppIconsSelectorCell) {
                    ((AppIconsSelectorCell) ch).getAdapter().notifyDataSetChanged();
                } else if (ch instanceof ThemeEditorButtonCell) {
                    ((ThemeEditorButtonCell) ch).updateColors();
                } else if (ch instanceof PeerColorActivity.ChangeNameColorCell) {
                    ((PeerColorActivity.ChangeNameColorCell) ch).updateColors();
                }
            }
            for (int i = 0; i < listView.getAttachedScrapChildCount(); i++) {
                View ch = listView.getAttachedScrapChildAt(i);
                if (ch instanceof AppIconsSelectorCell) {
                    ((AppIconsSelectorCell) ch).getAdapter().notifyDataSetChanged();
                } else if (ch instanceof ThemeEditorButtonCell) {
                    ((ThemeEditorButtonCell) ch).updateColors();
                } else if (ch instanceof PeerColorActivity.ChangeNameColorCell) {
                    ((PeerColorActivity.ChangeNameColorCell) ch).updateColors();
                }
            }
        }, Theme.key_windowBackgroundWhiteHintText, Theme.key_windowBackgroundWhiteBlackText, Theme.key_windowBackgroundWhiteValueText,
                Theme.key_windowBackgroundGray, Theme.key_windowBackgroundWhiteBlueText4, Theme.key_listSelector));

        return themeDescriptions;
    }

    boolean lastIsDarkTheme;

    public void checkCurrentDayNight() {
        if (currentType != THEME_TYPE_THEMES_BROWSER) {
            return;
        }
        boolean toDark = !Theme.isCurrentThemeDay();
        if (lastIsDarkTheme != toDark) {
            lastIsDarkTheme = toDark;
            sunDrawable.setCustomEndFrame(toDark ? sunDrawable.getFramesCount() - 1 : 0);
            menuItem.getIconView().playAnimation();
        }
        if (themeListRow2 >= 0) {
            for (int i = 0; i < listView.getChildCount(); i++) {
                if (listView.getChildAt(i) instanceof DefaultThemesPreviewCell) {
                    DefaultThemesPreviewCell cell = (DefaultThemesPreviewCell) listView.getChildAt(i);
                    cell.updateDayNightMode();
                }
            }
        }
    }

    /** theme editor: colors this page shows (former ThemeDescription keys) */
    @Override
    public void addThemeColorKeys(HashSet<Integer> keys) {
        super.addThemeColorKeys(keys);
        keys.add(Theme.key_windowBackgroundWhiteBlackText);
        keys.add(Theme.key_windowBackgroundWhite);
        keys.add(Theme.key_chat_mediaSentCheck);
        keys.add(Theme.key_chat_outSentCheckReadSelected);
        keys.add(Theme.key_chat_outSentCheckRead);
        keys.add(Theme.key_chat_outSentCheckSelected);
        keys.add(Theme.key_chat_outSentCheck);
        keys.add(Theme.key_chat_messageTextOut);
        keys.add(Theme.key_chat_inBubbleShadow);
        keys.add(Theme.key_chat_outBubbleShadow);
        keys.add(Theme.key_chat_outBubbleSelected);
        keys.add(Theme.key_chat_outBubbleGradient3);
        keys.add(Theme.key_chat_outBubbleGradient2);
        keys.add(Theme.key_chat_outBubbleGradient1);
        keys.add(Theme.key_chat_outBubble);
        keys.add(Theme.key_chat_inBubbleSelected);
        keys.add(Theme.key_chat_inBubble);
        keys.add(Theme.key_windowBackgroundWhiteGrayText2);
        keys.add(Theme.key_player_progressBackground);
        keys.add(Theme.key_player_progress);
        keys.add(Theme.key_featuredStickers_addedIcon);
        keys.add(Theme.key_windowBackgroundWhiteGrayIcon);
        keys.add(Theme.key_windowBackgroundWhiteBlueHeader);
        keys.add(Theme.key_windowBackgroundWhiteValueText);
        keys.add(Theme.key_windowBackgroundWhiteGrayText4);
        keys.add(Theme.key_divider);
        keys.add(Theme.key_actionBarDefaultSelector);
        keys.add(Theme.key_actionBarDefaultTitle);
        keys.add(Theme.key_actionBarDefaultIcon);
        keys.add(Theme.key_actionBarDefault);
    }
}
