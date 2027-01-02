package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.OriGramDropdown;
import org.telegram.ui.Components.OriGramCapsuleSlider;
import org.telegram.ui.Components.OriGramSettingsCapsules;
import org.telegram.ui.Components.OriGramPreviewLayout;
import org.telegram.ui.ActionBar.SimpleActionBarMenuOverlay;
import org.telegram.ui.Components.OriGramToggleButton;
import org.telegram.utils.recorder.round.RoundVideoSession;
import org.telegram.utils.recorder.round.RoundVideoBitratePolicy;
import org.telegram.utils.settings.SharedSettings;
import org.telegram.utils.settings.SharedSettings.RoundVideoDoubleTap;
import org.telegram.utils.settings.BooleanSetting;
import org.telegram.utils.settings.EnumSetting;
import org.telegram.utils.settings.IntSetting;
import java.util.ArrayList;
import java.util.Locale;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

/** Personalization of the round-video camera; the preview never opens hardware. */
public final class OriGramCameraSettingsActivity extends BaseFragment {
    private static final int PREVIEW = 0;
    private static final int[] BITRATES={750000,1000000,1200000,RoundVideoBitratePolicy.ADAPTIVE};
    private final ArrayList<Section> sections = new ArrayList<>();
    private RecyclerListView list;
    private Adapter adapter;
    private org.telegram.ui.Components.InstantCameraView2 preview;
    private final ArrayList<SectionHolder> inlineSections = new ArrayList<>();
    private static final class Section {
        final int title;
        final ArrayList<Row> rows = new ArrayList<>();
        Section(int title) { this.title = title; }
    }

    private static final class Row {
        final int title, icon;
        final Runnable reset;
        Supplier<String> value;
        String[] choices;
        IntConsumer choose;
        IntSetting numericSetting;
        int[] numericValues;
        Supplier<Boolean> checked;
        Supplier<Boolean> enabled;
        Supplier<Boolean> visible;
        Runnable action;
        Row(int title, int icon, Runnable reset) {
            this.title = title;
            this.icon = icon;
            this.reset = reset;
        }
    }
    @Override protected boolean useSimpleActionBar(){return true;}
    @Override public boolean isSupportEdgeToEdge(){return true;}
    @Override protected RecyclerListView getListViewForSimpleGlass(){return list;}
    @Override public View createView(Context context){
        setHasOwnBackground(true);
        simpleActionBar.setBackButtonImage(R.drawable.ic_ab_back);
        simpleActionBar.setTitle(getString(R.string.OriGramCameraCamera));
        simpleActionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick(){
            @Override public void onItemClick(int id){if(id==-1)finishFragment();}
        });
        buildRows();
        FrameLayout root=new FrameLayout(context);fragmentView=root;
        list=new RecyclerListView(context);
        root.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundGray, getResourceProvider()));
        list.setVerticalScrollBarEnabled(false);
        list.setLayoutManager(new LinearLayoutManager(context));
        // The small, fixed sections contain their own shared clickable controls.
        // Refresh them in place, rather than rebinding the menu anchor during a selection.
        list.setItemAnimator(null);
        root.addView(list,LayoutHelper.createFrame(-1,-1));
        list.setAdapter(adapter=new Adapter(context));
        return root;
    }
    OriGramPreviewLayout.SinglePage createInline(Context context, Runnable close, SimpleActionBarMenuOverlay overlay) {
        buildRows();
        OriGramPreviewLayout.SinglePage editor = new OriGramPreviewLayout.SinglePage(context,
                getResourceProvider(), getString(R.string.OriGramCameraCamera), close, true);
        preview = org.telegram.ui.Components.InstantCameraView2.createSettingsPreview(context, getResourceProvider());
        editor.setSample(preview);

        LinearLayout controls = new LinearLayout(context);
        controls.setOrientation(LinearLayout.VERTICAL);
        controls.setPadding(dp(OriGramSettingsCapsules.SECTION_SIDE_DP), 0,
                dp(OriGramSettingsCapsules.SECTION_SIDE_DP), 0);
        inlineSections.clear();
        for (Section section : sections) {
            LinearLayout host = new LinearLayout(context);
            host.setOrientation(LinearLayout.VERTICAL);
            controls.addView(host, new LinearLayout.LayoutParams(-1, -2));
            SectionHolder holder = new SectionHolder(host, section, overlay, editor);
            inlineSections.add(holder);
            holder.refreshControls();
        }
        editor.setControls(controls);
        editor.setResetAction(getResourceProvider(), () -> {
            SharedSettings.resetRoundVideoSettings();
            preview.resetSettingsPreview();
            refresh();
        });
        editor.setOnDispose(() -> {
            preview.releaseSettingsPreview();
            for (SectionHolder holder : inlineSections) holder.dispose();
            inlineSections.clear();
        });
        return editor;
    }

    private void header(int title) { sections.add(new Section(title)); }
    private void add(Row row) { sections.get(sections.size() - 1).rows.add(row); }
    private void info(int title, Supplier<Boolean> visible) {
        Row row = new Row(title, 0, null);
        row.visible = visible;
        add(row);
    }

    private Row lastRow() {
        ArrayList<Row> rows = sections.get(sections.size() - 1).rows;
        return rows.get(rows.size() - 1);
    }

    private static int visibleCameraButtons() {
        int count = 0;
        if (SharedSettings.roundVideoControlVisible(SharedSettings.roundVideoShowSwitch, RoundVideoDoubleTap.SWITCH_CAMERA)) count++;
        if (SharedSettings.roundVideoControlVisible(SharedSettings.roundVideoShowFlash, RoundVideoDoubleTap.FLASH)) count++;
        if (SharedSettings.roundVideoControlVisible(SharedSettings.roundVideoShowReset, RoundVideoDoubleTap.RESET_ZOOM)) count++;
        return count;
    }

    private void value(int title, int icon, Runnable reset, Supplier<String> val, String[] choices, IntConsumer change) {
        Row row = new Row(title, icon, reset);
        row.value = val;
        row.choices = choices;
        row.choose = change;
        add(row);
    }

    private void check(int title, int icon, BooleanSetting setting) {
        check(title, icon, setting, setting::get, () -> true, setting::toggle);
    }

    private void check(int title, int icon, BooleanSetting setting, Supplier<Boolean> val,
                       Supplier<Boolean> enabled, Runnable action) {
        Row row = new Row(title, icon, setting::reset);
        row.checked = val;
        row.enabled = enabled;
        row.action = action;
        add(row);
    }

    private void cameraButton(int title, int icon, BooleanSetting setting, RoundVideoDoubleTap gesture) {
        check(title, icon, setting,
                () -> SharedSettings.roundVideoControlVisible(setting, gesture),
                () -> SharedSettings.roundVideoHasGesture(gesture),
                () -> { if (SharedSettings.roundVideoHasGesture(gesture)) setting.toggle(); });
    }

    private void refresh() {
        if (preview != null) preview.reloadSettingsPreview();
        for (SectionHolder holder : inlineSections) holder.refreshControls();
        if (list == null) return;
        for (int i = 0; i < list.getChildCount(); i++) {
            RecyclerView.ViewHolder holder = list.getChildViewHolder(list.getChildAt(i));
            if (holder instanceof SectionHolder) ((SectionHolder) holder).refreshControls();
        }
    }

    private String[] strings(int... ids) {
        String[] labels = new String[ids.length];
        for (int i = 0; i < ids.length; i++) labels[i] = getString(ids[i]);
        return labels;
    }

    private void gesture(int title, int icon, EnumSetting<RoundVideoDoubleTap> setting) {
        RoundVideoDoubleTap[] actions = RoundVideoDoubleTap.values();
        String[] labels = new String[actions.length];
        for (int i = 0; i < actions.length; i++) labels[i] = gestureLabel(actions[i]);
        value(title, icon, setting::reset, () -> gestureLabel(setting.get()), labels, i -> setting.set(actions[i]));
    }
    private static String gestureLabel(RoundVideoDoubleTap a){
        switch(a){
            case SWITCH_CAMERA:return getString(R.string.OriGramRoundVideoSwitchCamera);
            case RESET_ZOOM:return getString(R.string.OriGramRoundVideoResetZoom);
            case ZOOM_IN:return getString(R.string.OriGramCameraZoomIn);
            case ZOOM_OUT:return getString(R.string.OriGramCameraZoomOut);
            case FLASH:return getString(R.string.OriGramCameraFlash);
            case PAUSE:return getString(R.string.OriGramCameraPause);
            default:return getString(R.string.OriGramRoundVideoTapNone);
        }
    }
    private static String bitrate(int n){if(n==RoundVideoBitratePolicy.ADAPTIVE)return getString(R.string.OriGramRoundVideoAdaptiveBitrate);return n%1000000==0?(n/1000000)+" Mbps":n>1000000?String.format(Locale.US,"%.1f Mbps",n/1000000f):(n/1000)+" kbps";}
    private void percentages(int title, int icon, IntSetting setting, int... values){
        Row row = new Row(title, icon, setting::reset);
        row.numericSetting = setting;
        row.numericValues = values.clone();
        add(row);
    }

    private static int nearestIndex(int[] values, int current) {
        int closest = 0;
        for (int i = 1; i < values.length; i++) {
            if (Math.abs((long) values[i] - current) < Math.abs((long) values[closest] - current)) closest = i;
        }
        return closest;
    }

    private void buildRows(){
        sections.clear();
        header(R.string.OriGramCameraGestures);
        gesture(R.string.OriGramCameraSingleTap, R.drawable.ori_settings_outline_tap, SharedSettings.roundVideoSingleTap);
        gesture(R.string.OriGramRoundVideoDoubleTap, R.drawable.ori_settings_outline_double_tap, SharedSettings.roundVideoDoubleTap);
        gesture(R.string.OriGramCameraSwipeUp, R.drawable.origram_menu_arrow_up, SharedSettings.roundVideoSwipeUp);
        gesture(R.string.OriGramCameraSwipeDown, R.drawable.origram_menu_arrow_down, SharedSettings.roundVideoSwipeDown);
        gesture(R.string.OriGramCameraSwipeLeft, R.drawable.origram_control_swipe_left, SharedSettings.roundVideoSwipeLeft);
        gesture(R.string.OriGramCameraSwipeRight, R.drawable.origram_control_swipe_right, SharedSettings.roundVideoSwipeRight);
        check(R.string.OriGramCameraHaptics, R.drawable.ori_native_weather_haptics, SharedSettings.roundVideoHaptics);
        header(R.string.OriGramCameraControls);
        cameraButton(R.string.OriGramCameraCameraButton, R.drawable.msg_photo_rotate, SharedSettings.roundVideoShowSwitch, RoundVideoDoubleTap.SWITCH_CAMERA);
        cameraButton(R.string.OriGramCameraFlashButton, R.drawable.ori_settings_outline_flash, SharedSettings.roundVideoShowFlash, RoundVideoDoubleTap.FLASH);
        cameraButton(R.string.OriGramCameraResetButton, R.drawable.msg_zoomout, SharedSettings.roundVideoShowReset, RoundVideoDoubleTap.RESET_ZOOM);
        check(R.string.OriGramCameraReverseButtons, R.drawable.arrows_select, SharedSettings.roundVideoReverseButtons);
        lastRow().visible = () -> visibleCameraButtons() > 1;
        String[] positions = strings(R.string.OriGramCameraLeft,R.string.OriGramCameraCenter,R.string.OriGramCameraRight);
        value(R.string.OriGramCameraControlPosition, R.drawable.msg_customize, SharedSettings.roundVideoControlPosition::reset, () -> positions[SharedSettings.roundVideoControlPosition.get().ordinal()],
                positions, i -> SharedSettings.roundVideoControlPosition.set(SharedSettings.RoundVideoControlPosition.values()[i]));
        lastRow().visible = () -> visibleCameraButtons() > 0;
        info(R.string.OriGramCameraButtonsInfo, () -> !SharedSettings.roundVideoHasGesture(RoundVideoDoubleTap.SWITCH_CAMERA)
                || !SharedSettings.roundVideoHasGesture(RoundVideoDoubleTap.FLASH)
                || !SharedSettings.roundVideoHasGesture(RoundVideoDoubleTap.RESET_ZOOM));
        header(R.string.OriGramCameraZoom);
        check(R.string.OriGramRoundVideoKeepZoom, R.drawable.msg_pinnedlist, SharedSettings.roundVideoKeepZoom);
        check(R.string.OriGramCameraRememberZoom, R.drawable.msg_archive, SharedSettings.roundVideoRememberZoom);
        percentages(R.string.OriGramCameraSensitivity, R.drawable.msg_speed, SharedSettings.roundVideoZoomSensitivity,50,75,100,125,150,200);
        header(R.string.OriGramCameraRecording);
        value(R.string.RoundVideoOutputResolution, R.drawable.ori_native_resize, SharedSettings.roundVideoOutputResolution::reset, () -> SharedSettings.roundVideoOutputResolution.get().getSize()+"p",
                new String[]{"360p","480p"}, i -> SharedSettings.roundVideoOutputResolution.set(i == 0 ? RoundVideoSession.OutputResolution.P360 : RoundVideoSession.OutputResolution.P480));
        RoundVideoSession.CameraResolution[] resolutionValues = {
                RoundVideoSession.CameraResolution.LOW,
                RoundVideoSession.CameraResolution.MEDIUM,
                RoundVideoSession.CameraResolution.HIGH
        };
        String[] resolutions = strings(R.string.RoundVideoCameraResolutionLow,
                R.string.RoundVideoCameraResolutionMedium, R.string.RoundVideoCameraResolutionHigh);
        value(R.string.RoundVideoCameraResolution, R.drawable.msg_camera, SharedSettings.roundVideoCameraResolution::reset, () -> {
            RoundVideoSession.CameraResolution current = SharedSettings.roundVideoCameraResolution.get();
            for (int i = 0; i < resolutionValues.length; i++) {
                if (resolutionValues[i] == current) return resolutions[i];
            }
            return "";
        }, resolutions, i -> SharedSettings.roundVideoCameraResolution.set(resolutionValues[i]));
        value(R.string.RoundVideoFrameRate, R.drawable.msg2_animations, SharedSettings.roundVideoFrameRate::reset, () -> SharedSettings.roundVideoFrameRate.get().getValue()+" FPS",
                new String[]{"30 FPS","60 FPS"}, i -> SharedSettings.roundVideoFrameRate.set(i == 0 ? RoundVideoSession.FrameRate.FPS_30 : RoundVideoSession.FrameRate.FPS_60));
        String[] bitrates = new String[BITRATES.length];
        for (int i = 0; i < bitrates.length; i++) bitrates[i] = bitrate(BITRATES[i]);
        value(R.string.RoundVideoBitrate, R.drawable.msg2_data, SharedSettings.roundVideoVideoBitrate::reset, () -> bitrate(SharedSettings.roundVideoVideoBitrate.get()),
                bitrates, i -> SharedSettings.roundVideoVideoBitrate.set(BITRATES[i]));
        String[] cameras = strings(R.string.OriGramCameraLastCamera,R.string.OriGramCameraFront,R.string.OriGramCameraBack);
        value(R.string.OriGramCameraInitialCamera, R.drawable.msg_photo_rotate, SharedSettings.roundVideoInitialCamera::reset, () -> cameras[SharedSettings.roundVideoInitialCamera.get().ordinal()],
                cameras, i -> SharedSettings.roundVideoInitialCamera.set(SharedSettings.RoundVideoInitialCamera.values()[i]));
        info(R.string.OriGramRoundVideoAdaptiveBitrateInfo, () -> SharedSettings.roundVideoVideoBitrate.get() == RoundVideoBitratePolicy.ADAPTIVE);
        info(R.string.RoundVideoGeneralInfo, () -> SharedSettings.roundVideoFrameRate.get() == RoundVideoSession.FrameRate.FPS_60);
        header(R.string.OriGramCameraAppearance);
        percentages(R.string.OriGramCameraBackgroundDim, R.drawable.msg_brightness_high, SharedSettings.roundVideoBackgroundDim,0,25,50,75,100);
    }

    private final class SectionHolder extends RecyclerView.ViewHolder {
        final ArrayList<Runnable> bindings = new ArrayList<>();
        final ArrayList<OriGramDropdown> dropdowns = new ArrayList<>();

        SectionHolder(LinearLayout host, Section section, SimpleActionBarMenuOverlay overlay, OriGramPreviewLayout.SinglePage editor) {
            super(host);
            Context context = host.getContext();
            ArrayList<View> controls = new ArrayList<>();
            for (Row row : section.rows) {
                View control;
                if (row.checked != null) {
                    OriGramToggleButton toggle = new OriGramToggleButton(context, getResourceProvider(), getString(row.title));
                    toggle.setLabelIcon(row.icon);
                    toggle.setOnClickListener(v -> {
                        if (!row.enabled.get()) return;
                        row.action.run();
                        refresh();
                    });
                    bindings.add(() -> {
                        toggle.setChecked(row.checked.get());
                        toggle.setEnabled(row.enabled.get());
                    });
                    control = toggle;
                } else if (row.numericSetting != null) {
                    int[] values = row.numericValues;
                    OriGramCapsuleSlider slider = new OriGramCapsuleSlider(context, getResourceProvider(), getString(row.title),
                            i -> values[i] + "%", i -> {
                        row.numericSetting.set(values[i]);
                        refresh();
                    }, false, false);
                    slider.setLabelIcon(row.icon);
                    bindings.add(() -> {
                        slider.setState(0, values.length - 1, nearestIndex(values, row.numericSetting.get()));
                        slider.updateColors();
                    });
                    control = slider;
                } else if (row.choices != null) {
                    OriGramDropdown dropdown = new OriGramDropdown(context, getResourceProvider(), getString(row.title),
                            row.choices, i -> row.choices[i].equals(row.value.get()), i -> {
                        row.choose.accept(i);
                        refresh();
                    }, false, null);
                    dropdown.setLabelIcon(row.icon);
                    dropdown.setStandaloneOverlay(overlay);
                    dropdowns.add(dropdown);
                    dropdown.setMenuMaxHeightDp(320);
                    bindings.add(() -> {
                        dropdown.refresh();
                        // Older/custom numeric values need not be present in the preset list.
                        boolean matched = false;
                        String value = row.value.get();
                        for (String choice : row.choices) matched |= choice.equals(value);
                        if (!matched) dropdown.setDisplayedValue(value);
                    });
                    control = dropdown;
                } else {
                    TextView info = new TextView(context);
                    info.setText(getString(row.title));
                    info.setTextSize(13);
                    info.setGravity(Gravity.CENTER);
                    info.setPadding(dp(8), dp(4), dp(8), dp(4));
                    info.setTextColor(OriGramSettingsCapsules.secondaryTextColor(getResourceProvider()));
                    control = info;
                }
                if (editor != null && row.reset != null) editor.registerReset(control, () -> {
                    row.reset.run();
                    refresh();
                });
                control.setTag(row.title);
                if (row.visible != null) bindings.add(() -> control.setVisibility(row.visible.get() ? View.VISIBLE : View.GONE));
                host.addView(control, new LinearLayout.LayoutParams(-1, -2));
                controls.add(control);
            }
            OriGramSettingsCapsules.Group group = OriGramSettingsCapsules.wrap(host, getResourceProvider(),
                    OriGramSettingsCapsules.heading(context, getResourceProvider(), getString(section.title)),
                    controls.toArray(new View[0]));
            if (group == null) return;
            if (section.title == R.string.OriGramCameraGestures) {
                compact(group, R.string.OriGramCameraSingleTap, R.string.OriGramRoundVideoDoubleTap);
                compact(group, R.string.OriGramCameraSwipeUp, R.string.OriGramCameraSwipeDown);
                compact(group, R.string.OriGramCameraSwipeLeft, R.string.OriGramCameraSwipeRight);
            } else if (section.title == R.string.OriGramCameraControls) {
                compact(group, R.string.OriGramCameraCameraButton, R.string.OriGramCameraFlashButton, R.string.OriGramCameraResetButton);
            } else if (section.title == R.string.OriGramCameraZoom) {
                compact(group, R.string.OriGramRoundVideoKeepZoom, R.string.OriGramCameraRememberZoom);
            } else if (section.title == R.string.OriGramCameraRecording) {
                compact(group, R.string.RoundVideoOutputResolution, R.string.RoundVideoCameraResolution);
                compact(group, R.string.RoundVideoFrameRate, R.string.RoundVideoBitrate);
            }
        }

        private void compact(LinearLayout group, int... titles) {
            View[] row = new View[titles.length];
            for (int i = 0; i < titles.length; i++) {
                row[i] = group.findViewWithTag(titles[i]);
                if (row[i] == null) return;
            }
            OriGramSettingsCapsules.compactRow(group, row);
        }

        void refreshControls() {
            for (Runnable binding : bindings) binding.run();
        }

        void dispose() {
            for (OriGramDropdown dropdown : dropdowns) dropdown.setStandaloneOverlay(null);
        }
    }

    private class Adapter extends RecyclerListView.SelectionAdapter {
        final Context context;
        Adapter(Context context) { this.context = context; }
        @Override public int getItemCount() { return sections.size() + 1; }
        // Each section has a fixed, distinct control tree.
        @Override public int getItemViewType(int position) { return position; }
        @Override public boolean isEnabled(RecyclerView.ViewHolder holder) { return false; }
        @NonNull @Override public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            if (type == PREVIEW) {
                preview = org.telegram.ui.Components.InstantCameraView2.createSettingsPreview(context, getResourceProvider());
                preview.setLayoutParams(new RecyclerView.LayoutParams(-1, dp(300)));
                return new RecyclerListView.Holder(preview);
            }
            LinearLayout host = new LinearLayout(context);
            host.setOrientation(LinearLayout.VERTICAL);
            host.setPadding(dp(OriGramSettingsCapsules.SECTION_SIDE_DP), 0,
                    dp(OriGramSettingsCapsules.SECTION_SIDE_DP), 0);
            host.setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
            return new SectionHolder(host, sections.get(type - 1), getSimpleMenuOverlay(), null);
        }

        @Override public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            if (position == PREVIEW) {
                preview = (org.telegram.ui.Components.InstantCameraView2) holder.itemView;
                preview.reloadSettingsPreview();
            } else {
                ((SectionHolder) holder).refreshControls();
            }
        }
    }
    static View createOverviewSample(Context context, Theme.ResourcesProvider provider, int account) {
        FrameLayout host = new FrameLayout(context);
        org.telegram.ui.Components.InstantCameraView2 preview =
                org.telegram.ui.Components.InstantCameraView2.createSettingsPreview(context, provider);
        preview.setSettingsOverview(true);
        host.addView(preview, new FrameLayout.LayoutParams(-1, dp(300)));
        return host;
    }
}
