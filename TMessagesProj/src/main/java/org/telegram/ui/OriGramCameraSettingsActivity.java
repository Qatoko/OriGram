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
import org.telegram.ui.Components.OriGramSettingsCapsules;
import org.telegram.ui.Components.OriGramPreviewLayout;
import org.telegram.ui.ActionBar.SimpleActionBarMenuOverlay;
import org.telegram.ui.Components.OriGramToggleButton;
import org.telegram.utils.recorder.round.RoundVideoSession;
import org.telegram.utils.recorder.round.RoundVideoBitratePolicy;
import org.telegram.utils.settings.SharedSettings;
import org.telegram.utils.settings.SharedSettings.RoundVideoDoubleTap;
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
        final int title;
        Supplier<String> value;
        String[] choices;
        IntConsumer choose;
        Supplier<Boolean> checked;
        Supplier<Boolean> enabled;
        Runnable action, reset;
        Row(int title) { this.title = title; }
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
    private void info(int title) { add(new Row(title)); }

    private void value(int title, Supplier<String> val, String[] choices, IntConsumer change) {
        Row row = new Row(title);
        row.value = val;
        row.choices = choices;
        row.choose = change;
        add(row);
    }

    private void check(int title, Supplier<Boolean> val, Runnable action) {
        check(title, val, () -> true, action);
    }

    private void check(int title, Supplier<Boolean> val, Supplier<Boolean> enabled, Runnable action) {
        Row row = new Row(title);
        row.checked = val;
        row.enabled = enabled;
        row.action = action;
        add(row);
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

    private void gesture(int title, EnumSetting<RoundVideoDoubleTap> setting) {
        RoundVideoDoubleTap[] actions = RoundVideoDoubleTap.values();
        String[] labels = new String[actions.length];
        for (int i = 0; i < actions.length; i++) labels[i] = gestureLabel(actions[i]);
        value(title, () -> gestureLabel(setting.get()), labels, i -> setting.set(actions[i]));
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
    private void percentages(int title,IntSetting setting,int... values){
        String[] labels = new String[values.length];
        for (int i = 0; i < values.length; i++) labels[i] = values[i] + "%";
        value(title, () -> setting.get() + "%", labels, i -> setting.set(values[i]));
    }
    private void buildRows(){
        sections.clear();
        header(R.string.OriGramCameraGestures);
        gesture(R.string.OriGramCameraSingleTap,SharedSettings.roundVideoSingleTap);
        gesture(R.string.OriGramRoundVideoDoubleTap,SharedSettings.roundVideoDoubleTap);
        gesture(R.string.OriGramCameraSwipeUp,SharedSettings.roundVideoSwipeUp);
        gesture(R.string.OriGramCameraSwipeDown,SharedSettings.roundVideoSwipeDown);
        gesture(R.string.OriGramCameraSwipeLeft,SharedSettings.roundVideoSwipeLeft);
        gesture(R.string.OriGramCameraSwipeRight,SharedSettings.roundVideoSwipeRight);
        check(R.string.OriGramCameraHaptics,SharedSettings.roundVideoHaptics::get,()->SharedSettings.roundVideoHaptics.set(!SharedSettings.roundVideoHaptics.get()));
        header(R.string.OriGramCameraControls);
        check(R.string.OriGramCameraCameraButton, () -> SharedSettings.roundVideoShowSwitch.get() || !SharedSettings.roundVideoHasGesture(RoundVideoDoubleTap.SWITCH_CAMERA),
                () -> SharedSettings.roundVideoHasGesture(RoundVideoDoubleTap.SWITCH_CAMERA),
                () -> { if (SharedSettings.roundVideoHasGesture(RoundVideoDoubleTap.SWITCH_CAMERA)) SharedSettings.roundVideoShowSwitch.set(!SharedSettings.roundVideoShowSwitch.get()); });
        check(R.string.OriGramCameraFlashButton, () -> SharedSettings.roundVideoShowFlash.get() || !SharedSettings.roundVideoHasGesture(RoundVideoDoubleTap.FLASH),
                () -> SharedSettings.roundVideoHasGesture(RoundVideoDoubleTap.FLASH),
                () -> { if (SharedSettings.roundVideoHasGesture(RoundVideoDoubleTap.FLASH)) SharedSettings.roundVideoShowFlash.set(!SharedSettings.roundVideoShowFlash.get()); });
        check(R.string.OriGramCameraResetButton, () -> SharedSettings.roundVideoShowReset.get() || !SharedSettings.roundVideoHasGesture(RoundVideoDoubleTap.RESET_ZOOM),
                () -> SharedSettings.roundVideoHasGesture(RoundVideoDoubleTap.RESET_ZOOM),
                () -> { if (SharedSettings.roundVideoHasGesture(RoundVideoDoubleTap.RESET_ZOOM)) SharedSettings.roundVideoShowReset.set(!SharedSettings.roundVideoShowReset.get()); });
        check(R.string.OriGramCameraReverseButtons,SharedSettings.roundVideoReverseButtons::get,()->SharedSettings.roundVideoReverseButtons.set(!SharedSettings.roundVideoReverseButtons.get()));
        String[] positions = strings(R.string.OriGramCameraLeft,R.string.OriGramCameraCenter,R.string.OriGramCameraRight);
        value(R.string.OriGramCameraControlPosition, () -> positions[SharedSettings.roundVideoControlPosition.get().ordinal()],
                positions, i -> SharedSettings.roundVideoControlPosition.set(SharedSettings.RoundVideoControlPosition.values()[i]));
        info(R.string.OriGramCameraButtonsInfo);
        header(R.string.OriGramCameraZoom);
        check(R.string.OriGramRoundVideoKeepZoom,SharedSettings.roundVideoKeepZoom::get,()->SharedSettings.roundVideoKeepZoom.set(!SharedSettings.roundVideoKeepZoom.get()));
        check(R.string.OriGramCameraRememberZoom,SharedSettings.roundVideoRememberZoom::get,()->SharedSettings.roundVideoRememberZoom.set(!SharedSettings.roundVideoRememberZoom.get()));
        percentages(R.string.OriGramCameraSensitivity,SharedSettings.roundVideoZoomSensitivity,50,75,100,125,150,200);
        header(R.string.OriGramCameraRecording);
        value(R.string.RoundVideoOutputResolution, () -> SharedSettings.roundVideoOutputResolution.get().getSize()+"p",
                new String[]{"360p","480p"}, i -> SharedSettings.roundVideoOutputResolution.set(i == 0 ? RoundVideoSession.OutputResolution.P360 : RoundVideoSession.OutputResolution.P480));
        RoundVideoSession.CameraResolution[] resolutionValues = {
                RoundVideoSession.CameraResolution.LOW,
                RoundVideoSession.CameraResolution.MEDIUM,
                RoundVideoSession.CameraResolution.HIGH
        };
        String[] resolutions = strings(R.string.RoundVideoCameraResolutionLow,
                R.string.RoundVideoCameraResolutionMedium, R.string.RoundVideoCameraResolutionHigh);
        value(R.string.RoundVideoCameraResolution, () -> {
            RoundVideoSession.CameraResolution current = SharedSettings.roundVideoCameraResolution.get();
            for (int i = 0; i < resolutionValues.length; i++) {
                if (resolutionValues[i] == current) return resolutions[i];
            }
            return "";
        }, resolutions, i -> SharedSettings.roundVideoCameraResolution.set(resolutionValues[i]));
        value(R.string.RoundVideoFrameRate, () -> SharedSettings.roundVideoFrameRate.get().getValue()+" FPS",
                new String[]{"30 FPS","60 FPS"}, i -> SharedSettings.roundVideoFrameRate.set(i == 0 ? RoundVideoSession.FrameRate.FPS_30 : RoundVideoSession.FrameRate.FPS_60));
        String[] bitrates = new String[BITRATES.length];
        for (int i = 0; i < bitrates.length; i++) bitrates[i] = bitrate(BITRATES[i]);
        value(R.string.RoundVideoBitrate, () -> bitrate(SharedSettings.roundVideoVideoBitrate.get()),
                bitrates, i -> SharedSettings.roundVideoVideoBitrate.set(BITRATES[i]));
        String[] cameras = strings(R.string.OriGramCameraLastCamera,R.string.OriGramCameraFront,R.string.OriGramCameraBack);
        value(R.string.OriGramCameraInitialCamera, () -> cameras[SharedSettings.roundVideoInitialCamera.get().ordinal()],
                cameras, i -> SharedSettings.roundVideoInitialCamera.set(SharedSettings.RoundVideoInitialCamera.values()[i]));
        info(R.string.OriGramRoundVideoAdaptiveBitrateInfo);
        info(R.string.RoundVideoGeneralInfo);
        header(R.string.OriGramCameraAppearance);
        percentages(R.string.OriGramCameraCircleSize,SharedSettings.roundVideoCircleSize,70,80,90,100);
        percentages(R.string.OriGramCameraBackgroundDim,SharedSettings.roundVideoBackgroundDim,0,25,50,75,100);
        for (Section section : sections) for (Row row : section.rows) {
            if (row.title == R.string.OriGramCameraSingleTap) row.reset = SharedSettings.roundVideoSingleTap::reset;
            if (row.title == R.string.OriGramRoundVideoDoubleTap) row.reset = SharedSettings.roundVideoDoubleTap::reset;
            if (row.title == R.string.OriGramCameraSwipeUp) row.reset = SharedSettings.roundVideoSwipeUp::reset;
            if (row.title == R.string.OriGramCameraSwipeDown) row.reset = SharedSettings.roundVideoSwipeDown::reset;
            if (row.title == R.string.OriGramCameraSwipeLeft) row.reset = SharedSettings.roundVideoSwipeLeft::reset;
            if (row.title == R.string.OriGramCameraSwipeRight) row.reset = SharedSettings.roundVideoSwipeRight::reset;
            if (row.title == R.string.OriGramCameraHaptics) row.reset = SharedSettings.roundVideoHaptics::reset;
            if (row.title == R.string.OriGramCameraCameraButton) row.reset = SharedSettings.roundVideoShowSwitch::reset;
            if (row.title == R.string.OriGramCameraFlashButton) row.reset = SharedSettings.roundVideoShowFlash::reset;
            if (row.title == R.string.OriGramCameraResetButton) row.reset = SharedSettings.roundVideoShowReset::reset;
            if (row.title == R.string.OriGramCameraReverseButtons) row.reset = SharedSettings.roundVideoReverseButtons::reset;
            if (row.title == R.string.OriGramCameraControlPosition) row.reset = SharedSettings.roundVideoControlPosition::reset;
            if (row.title == R.string.OriGramRoundVideoKeepZoom) row.reset = SharedSettings.roundVideoKeepZoom::reset;
            if (row.title == R.string.OriGramCameraRememberZoom) row.reset = SharedSettings.roundVideoRememberZoom::reset;
            if (row.title == R.string.OriGramCameraSensitivity) row.reset = SharedSettings.roundVideoZoomSensitivity::reset;
            if (row.title == R.string.RoundVideoOutputResolution) row.reset = SharedSettings.roundVideoOutputResolution::reset;
            if (row.title == R.string.RoundVideoCameraResolution) row.reset = SharedSettings.roundVideoCameraResolution::reset;
            if (row.title == R.string.RoundVideoFrameRate) row.reset = SharedSettings.roundVideoFrameRate::reset;
            if (row.title == R.string.RoundVideoBitrate) row.reset = SharedSettings.roundVideoVideoBitrate::reset;
            if (row.title == R.string.OriGramCameraInitialCamera) row.reset = SharedSettings.roundVideoInitialCamera::reset;
            if (row.title == R.string.OriGramCameraCircleSize) row.reset = SharedSettings.roundVideoCircleSize::reset;
            if (row.title == R.string.OriGramCameraBackgroundDim) row.reset = SharedSettings.roundVideoBackgroundDim::reset;
        }
    }
    /** Meaningful setting glyphs, shared by the standalone and inline editors. */
    private static int rowIcon(int title) {
        if (title == R.string.OriGramCameraSingleTap) return R.drawable.ori_settings_outline_tap;
        if (title == R.string.OriGramRoundVideoDoubleTap) return R.drawable.ori_settings_outline_double_tap;
        if (title == R.string.OriGramCameraSwipeUp) return R.drawable.origram_menu_arrow_up;
        if (title == R.string.OriGramCameraSwipeDown) return R.drawable.origram_menu_arrow_down;
        if (title == R.string.OriGramCameraSwipeLeft) return R.drawable.origram_control_swipe_left;
        if (title == R.string.OriGramCameraSwipeRight) return R.drawable.origram_control_swipe_right;
        if (title == R.string.OriGramCameraHaptics) return R.drawable.ori_native_weather_haptics;
        if (title == R.string.OriGramCameraCameraButton) return R.drawable.msg_photo_rotate;
        if (title == R.string.OriGramCameraFlashButton) return R.drawable.ori_settings_outline_flash;
        if (title == R.string.OriGramCameraResetButton) return R.drawable.msg_zoomout;
        if (title == R.string.OriGramCameraReverseButtons) return R.drawable.arrows_select;
        if (title == R.string.OriGramCameraControlPosition) return R.drawable.msg_customize;
        if (title == R.string.OriGramRoundVideoKeepZoom) return R.drawable.msg_pinnedlist;
        if (title == R.string.OriGramCameraRememberZoom) return R.drawable.msg_archive;
        if (title == R.string.OriGramCameraSensitivity) return R.drawable.msg_speed;
        if (title == R.string.RoundVideoOutputResolution) return R.drawable.ori_native_resize;
        if (title == R.string.RoundVideoCameraResolution) return R.drawable.msg_camera;
        if (title == R.string.RoundVideoFrameRate) return R.drawable.msg2_animations;
        if (title == R.string.RoundVideoBitrate) return R.drawable.msg2_data;
        if (title == R.string.OriGramCameraInitialCamera) return R.drawable.msg_photo_rotate;
        if (title == R.string.OriGramCameraCircleSize) return R.drawable.origram_control_roundness;
        if (title == R.string.OriGramCameraBackgroundDim) return R.drawable.msg_brightness_high;
        return 0;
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
                    toggle.setLabelIcon(rowIcon(row.title));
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
                } else if (row.choices != null) {
                    OriGramDropdown dropdown = new OriGramDropdown(context, getResourceProvider(), getString(row.title),
                            row.choices, i -> row.choices[i].equals(row.value.get()), i -> {
                        row.choose.accept(i);
                        refresh();
                    }, false, null);
                    dropdown.setLabelIcon(rowIcon(row.title));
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
                host.addView(control, new LinearLayout.LayoutParams(-1, -2));
                controls.add(control);
            }
            OriGramSettingsCapsules.wrap(host, getResourceProvider(),
                    OriGramSettingsCapsules.heading(context, getResourceProvider(), getString(section.title)),
                    controls.toArray(new View[0]));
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
        host.addView(preview, new FrameLayout.LayoutParams(-1, dp(300)));
        return host;
    }
}
