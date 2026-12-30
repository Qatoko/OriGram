package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Color;
import android.graphics.Path;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.MotionEvent;
import android.view.HapticFeedbackConstants;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ImageView;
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
import org.telegram.ui.Components.VideoMessageGlyph;
import org.telegram.ui.Components.OriGramCameraGestures;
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
    private Preview preview;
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
                getResourceProvider(), getString(R.string.OriGramCameraCamera), close, false);
        FrameLayout sample = new FrameLayout(context);
        preview = new Preview(context);
        preview.label.setVisibility(View.GONE);
        sample.addView(preview, new FrameLayout.LayoutParams(-1, dp(246)));
        editor.setSample(sample);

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
            preview.resetDemo();
            refresh();
        });
        editor.setOnDispose(() -> {
            preview.gestures.reset();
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
        if (preview != null) preview.reload();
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
                preview = new Preview(context);
                preview.setLayoutParams(new RecyclerView.LayoutParams(-1, dp(246)));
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
                preview = (Preview) holder.itemView;
                preview.reload();
            } else {
                ((SectionHolder) holder).refreshControls();
            }
        }
    }
    static View createOverviewSample(Context context, Theme.ResourcesProvider provider, int account) {
        OriGramCameraSettingsActivity sample = new OriGramCameraSettingsActivity();
        sample.setCurrentAccount(account);
        sample.setResourceProvider(provider);
        FrameLayout host = new FrameLayout(context);
        Preview preview = sample.new Preview(context);
        preview.label.setVisibility(View.GONE);
        host.addView(preview, new FrameLayout.LayoutParams(-1, dp(246)));
        return host;
    }

    private class Preview extends FrameLayout{
        final View scene;
        final LinearLayout controls;
        final ImageView flip,flash,reset;
        final TextView label,pause;
        final OriGramCameraGestures gestures;
        final VideoMessageGlyph flipIcon,flashOn,flashOff;
        boolean rear,lit,paused;
        SharedSettings.RoundVideoInitialCamera lastInitialCamera;
        float zoom,startZoom;
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path clip=new Path();
        Preview(Context context){
            super(context);
            setPadding(dp(12),dp(6),dp(12),dp(6));
            scene=new View(context){@Override protected void onDraw(Canvas c){drawScene(c,getWidth(),getHeight());}};
            addView(scene,LayoutHelper.createFrame(-1,-1,Gravity.FILL,0,0,0,0));
            controls=new LinearLayout(context);controls.setOrientation(LinearLayout.HORIZONTAL);controls.setPadding(dp(6),0,dp(6),0);
            addView(controls,LayoutHelper.createFrame(-2,44,Gravity.BOTTOM|Gravity.LEFT,4,0,4,8));
            flip=button(context,R.drawable.msg_reset,R.string.OriGramRoundVideoSwitchCamera,()->perform(RoundVideoDoubleTap.SWITCH_CAMERA));
            flash=button(context,R.drawable.msg_reset,R.string.OriGramCameraFlash,()->perform(RoundVideoDoubleTap.FLASH));
            reset=button(context,R.drawable.msg_zoomout,R.string.OriGramRoundVideoResetZoom,()->perform(RoundVideoDoubleTap.RESET_ZOOM));
            flipIcon=new VideoMessageGlyph(VideoMessageGlyph.FLIP);
            flip.setImageDrawable(flipIcon);
            flashOn=new VideoMessageGlyph(VideoMessageGlyph.FLASH);
            flashOff=new VideoMessageGlyph(VideoMessageGlyph.FLASH);
            flashOff.setOff(true,false);
            label=new TextView(context);label.setTextSize(12);label.setGravity(Gravity.CENTER);label.setText(getString(R.string.OriGramCameraPreview));
            addView(label,LayoutHelper.createFrame(-1,32,Gravity.TOP,4,2,4,0));
            pause=new TextView(context);pause.setTextSize(16);pause.setGravity(Gravity.CENTER);pause.setText("Ⅱ");pause.setContentDescription(getString(R.string.OriGramCameraPause));
            pause.setOnClickListener(v->{paused=!paused;update();});addView(pause,LayoutHelper.createFrame(44,44,Gravity.BOTTOM|Gravity.RIGHT,0,0,4,8));
            gestures=new OriGramCameraGestures(scene,new OriGramCameraGestures.Callback(){
                @Override public boolean enabled(){return !paused;}
                @Override public void action(RoundVideoDoubleTap action){perform(action);}
                @Override public void pinchStart(){startZoom=zoom;}
                @Override public void pinch(float scale){zoom=Math.max(0,Math.min(1,startZoom+(scale-1)*(1+startZoom*3)*SharedSettings.roundVideoZoomSensitivity.get()/450f));update();}
                @Override public void pinchEnd(){if(!SharedSettings.roundVideoKeepZoom.get()){zoom=0;update();}}
            });
            scene.setOnTouchListener((v,e)->{
                if(e.getActionMasked()==MotionEvent.ACTION_DOWN){
                    if(Math.hypot(e.getX()-v.getWidth()/2f,e.getY()-(v.getHeight()-dp(20))/2f)>radius(v.getWidth()))return false;
                    if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(true);
                }
                boolean result=gestures.onTouch(e);
                if((e.getActionMasked()==MotionEvent.ACTION_UP||e.getActionMasked()==MotionEvent.ACTION_CANCEL)&&getParent()!=null)getParent().requestDisallowInterceptTouchEvent(false);
                return result;
            });
            rear=SharedSettings.roundVideoLastCamera.get()==RoundVideoSession.CameraFacing.BACK;
            reload();
        }
        ImageView button(Context c,int icon,int desc,Runnable action){
            ImageView v=new ImageView(c);v.setScaleType(ImageView.ScaleType.CENTER);v.setImageResource(icon);v.setContentDescription(getString(desc));v.setOnClickListener(w->action.run());controls.addView(v,LayoutHelper.createLinear(44,44));return v;
        }
        void resetDemo() {
            gestures.reset();
            rear = SharedSettings.roundVideoLastCamera.get() == RoundVideoSession.CameraFacing.BACK;
            lit = paused = false;
            zoom = startZoom = 0;
            lastInitialCamera = null;
        }
        void reload(){
            gestures.reload();
            if(controls.indexOfChild(flip)!=(SharedSettings.roundVideoReverseButtons.get()?1:0)){controls.removeView(flip);controls.addView(flip,SharedSettings.roundVideoReverseButtons.get()?1:0,LayoutHelper.createLinear(44,44));}
            SharedSettings.RoundVideoInitialCamera initial = SharedSettings.roundVideoInitialCamera.get();
            if (lastInitialCamera != initial) {
                lastInitialCamera = initial;
                switch(initial){case FRONT:rear=false;break;case BACK:rear=true;break;default:break;}
            }
            FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)controls.getLayoutParams();
            lp.gravity=Gravity.BOTTOM|Gravity.LEFT;lp.rightMargin=dp(4);
            switch(SharedSettings.roundVideoControlPosition.get()){case CENTER:lp.gravity=Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL;break;case RIGHT:lp.gravity=Gravity.BOTTOM|Gravity.RIGHT;lp.rightMargin=dp(56);break;}
            controls.setLayoutParams(lp);update();
        }
        void perform(RoundVideoDoubleTap a){
            if(a==RoundVideoDoubleTap.NONE||paused)return;
            if(SharedSettings.roundVideoHaptics.get())performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            switch(a){case SWITCH_CAMERA:rear=!rear;zoom=0;lit=false;flipIcon.spin();break;case RESET_ZOOM:zoom=0;break;case ZOOM_IN:zoom=Math.min(1,zoom+.15f);break;case ZOOM_OUT:zoom=Math.max(0,zoom-.15f);break;case FLASH:lit=!lit;break;case PAUSE:paused=true;break;}
            update();
        }
        void update(){
            int fg=Theme.getColor(Theme.key_windowBackgroundWhiteBlackText,getResourceProvider()),bg=Theme.getColor(Theme.key_windowBackgroundWhite,getResourceProvider());
            int accent=Theme.getColor(Theme.key_featuredStickers_addButton,getResourceProvider());
            controls.setBackground(Theme.createRoundRectDrawable(dp(22),bg));pause.setBackground(Theme.createRoundRectDrawable(dp(22),bg));
            label.setTextColor(fg);pause.setTextColor(fg);pause.setText(paused?"▶":"Ⅱ");
            flip.setColorFilter(fg);reset.setColorFilter(fg);flash.setImageDrawable(lit?flashOn:flashOff);flash.setColorFilter(lit?accent:fg);
            flip.setVisibility(SharedSettings.roundVideoShowSwitch.get()||!SharedSettings.roundVideoHasGesture(RoundVideoDoubleTap.SWITCH_CAMERA)?VISIBLE:GONE);
            flash.setVisibility(SharedSettings.roundVideoShowFlash.get()||!SharedSettings.roundVideoHasGesture(RoundVideoDoubleTap.FLASH)?VISIBLE:GONE);
            reset.setVisibility(zoom>.001f&&(SharedSettings.roundVideoShowReset.get()||!SharedSettings.roundVideoHasGesture(RoundVideoDoubleTap.RESET_ZOOM))?VISIBLE:GONE);
            flip.setEnabled(!paused);flash.setEnabled(!paused);reset.setEnabled(!paused);
            scene.invalidate();
        }
        float radius(int w){return Math.max(0,Math.min(w/2f-dp(12),dp(76))*SharedSettings.roundVideoCircleSize.get()/100f);}
        void drawScene(Canvas c,int w,int h){
            int bg=Theme.getColor(Theme.key_windowBackgroundGray,getResourceProvider()),accent=Theme.getColor(Theme.key_featuredStickers_addButton,getResourceProvider());
            paint.setColor(bg);c.drawRoundRect(0,0,w,h,dp(18),dp(18),paint);
            paint.setColor(Color.BLACK);paint.setAlpha(Math.round(115*SharedSettings.roundVideoBackgroundDim.get()/100f));c.drawRoundRect(0,0,w,h,dp(18),dp(18),paint);paint.setAlpha(255);
            float cx=w/2f,cy=(h-dp(20))/2f,r=radius(w);
            clip.reset();clip.addCircle(cx,cy,r,Path.Direction.CW);c.save();c.clipPath(clip);c.scale(1+zoom*3,1+zoom*3,cx,cy);
            paint.setColor(rear?0xff94b5bb:0xff9aa98b);c.drawRect(cx-r,cy-r,cx+r,cy+r,paint);
            paint.setColor(rear?0xffd9bb8f:0xffd3c09d);c.drawCircle(cx+r*.45f,cy-r*.4f,r*.25f,paint);
            paint.setColor(rear?0xff526f78:0xff566f54);c.drawOval(cx-r*1.5f,cy,cx+r*.7f,cy+r*1.5f,paint);
            paint.setColor(rear?0xff3d5965:0xff43563d);c.drawOval(cx-r*.1f,cy+r*.1f,cx+r*1.7f,cy+r*1.6f,paint);
            if(lit){paint.setColor(0x44ffffff);c.drawRect(cx-r,cy-r,cx+r,cy+r,paint);}
            c.restore();paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(2));paint.setColor(accent);c.drawCircle(cx,cy,r+dp(3),paint);paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.WHITE);paint.setTextSize(dp(12));paint.setTextAlign(Paint.Align.CENTER);c.drawText(String.format(Locale.US,"%.1f×",1+zoom*3),cx,cy+r-dp(12),paint);paint.setTextAlign(Paint.Align.LEFT);
        }
        @Override protected void onDetachedFromWindow(){gestures.reset();super.onDetachedFromWindow();}
    }
}
