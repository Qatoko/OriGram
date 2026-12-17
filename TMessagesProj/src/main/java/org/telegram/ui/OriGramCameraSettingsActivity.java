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
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.HeaderCell;
import org.telegram.ui.Cells.TextCheckCell;
import org.telegram.ui.Cells.TextInfoPrivacyCell;
import org.telegram.ui.Cells.TextSettingsCell;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.RLottieDrawable;
import org.telegram.ui.Components.OriGramCameraGestures;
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
    private static final int PREVIEW=0, HEADER=1, VALUE=2, CHECK=3, INFO=4;
    private static final int[] BITRATES={750000,1000000,1200000,RoundVideoBitratePolicy.ADAPTIVE};
    private final ArrayList<Row> rows=new ArrayList<>();
    private RecyclerListView list;
    private Adapter adapter;
    private Preview preview;
    private static class Row {
        final int type,title;
        Supplier<String> value;
        Supplier<Boolean> checked;
        Runnable action;
        Row(int type,int title){this.type=type;this.title=title;}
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
        list.setSections();list.setSectionsDrawBackground(true);list.setVerticalScrollBarEnabled(false);
        list.setLayoutManager(new LinearLayoutManager(context));
        list.setAdapter(adapter=new Adapter(context));
        list.setOnItemClickListener((v,p)->{if(p>=0&&p<rows.size()&&rows.get(p).action!=null)rows.get(p).action.run();});
        root.addView(list,LayoutHelper.createFrame(-1,-1));
        return root;
    }
    private void header(int title){rows.add(new Row(HEADER,title));}
    private void info(int title){rows.add(new Row(INFO,title));}
    private void value(int title,Supplier<String> val,Runnable action){Row r=new Row(VALUE,title);r.value=val;r.action=action;rows.add(r);}
    private void check(int title,Supplier<Boolean> val,Runnable action){Row r=new Row(CHECK,title);r.checked=val;r.action=()->{action.run();refresh();};rows.add(r);}
    private void refresh(){if(preview!=null)preview.reload();if(adapter!=null)adapter.notifyItemRangeChanged(1,Math.max(0,rows.size()-1));}
    private String[] strings(int... ids){String[] a=new String[ids.length];for(int i=0;i<ids.length;i++)a[i]=getString(ids[i]);return a;}
    private void choose(int title,CharSequence[] choices,IntConsumer change){
        if(getParentActivity()==null)return;
        BottomSheet.Builder b=new BottomSheet.Builder(getParentActivity(),false,getResourceProvider());
        b.setTitle(getString(title));b.setItems(choices,(d,i)->{change.accept(i);refresh();});
        BottomSheet sheet=b.create();sheet.setOriGramDragHandle(true);sheet.setOriGramModalHostRequested(true);showDialog(sheet);
    }
    private void gesture(int title,EnumSetting<RoundVideoDoubleTap> setting){
        value(title,()->gestureLabel(setting.get()),()->{
            RoundVideoDoubleTap[] a=RoundVideoDoubleTap.values();String[] labels=new String[a.length];
            for(int i=0;i<a.length;i++)labels[i]=gestureLabel(a[i]);
            choose(title,labels,i->setting.set(a[i]));
        });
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
        value(title,()->setting.get()+"%",()->{String[] a=new String[values.length];for(int i=0;i<a.length;i++)a[i]=values[i]+"%";choose(title,a,i->setting.set(values[i]));});
    }
    private void buildRows(){
        rows.clear();rows.add(new Row(PREVIEW,0));
        header(R.string.OriGramCameraGestures);
        gesture(R.string.OriGramCameraSingleTap,SharedSettings.roundVideoSingleTap);
        gesture(R.string.OriGramRoundVideoDoubleTap,SharedSettings.roundVideoDoubleTap);
        gesture(R.string.OriGramCameraSwipeUp,SharedSettings.roundVideoSwipeUp);
        gesture(R.string.OriGramCameraSwipeDown,SharedSettings.roundVideoSwipeDown);
        gesture(R.string.OriGramCameraSwipeLeft,SharedSettings.roundVideoSwipeLeft);
        gesture(R.string.OriGramCameraSwipeRight,SharedSettings.roundVideoSwipeRight);
        check(R.string.OriGramCameraHaptics,SharedSettings.roundVideoHaptics::get,()->SharedSettings.roundVideoHaptics.set(!SharedSettings.roundVideoHaptics.get()));
        header(R.string.OriGramCameraControls);
        check(R.string.OriGramCameraCameraButton,()->SharedSettings.roundVideoShowSwitch.get()||!SharedSettings.roundVideoHasGesture(RoundVideoDoubleTap.SWITCH_CAMERA),()->{if(SharedSettings.roundVideoHasGesture(RoundVideoDoubleTap.SWITCH_CAMERA))SharedSettings.roundVideoShowSwitch.set(!SharedSettings.roundVideoShowSwitch.get());});
        check(R.string.OriGramCameraFlashButton,()->SharedSettings.roundVideoShowFlash.get()||!SharedSettings.roundVideoHasGesture(RoundVideoDoubleTap.FLASH),()->{if(SharedSettings.roundVideoHasGesture(RoundVideoDoubleTap.FLASH))SharedSettings.roundVideoShowFlash.set(!SharedSettings.roundVideoShowFlash.get());});
        check(R.string.OriGramCameraResetButton,()->SharedSettings.roundVideoShowReset.get()||!SharedSettings.roundVideoHasGesture(RoundVideoDoubleTap.RESET_ZOOM),()->{if(SharedSettings.roundVideoHasGesture(RoundVideoDoubleTap.RESET_ZOOM))SharedSettings.roundVideoShowReset.set(!SharedSettings.roundVideoShowReset.get());});
        check(R.string.OriGramCameraReverseButtons,SharedSettings.roundVideoReverseButtons::get,()->SharedSettings.roundVideoReverseButtons.set(!SharedSettings.roundVideoReverseButtons.get()));
        value(R.string.OriGramCameraControlPosition,()->strings(R.string.OriGramCameraLeft,R.string.OriGramCameraCenter,R.string.OriGramCameraRight)[SharedSettings.roundVideoControlPosition.get().ordinal()],()->choose(R.string.OriGramCameraControlPosition,strings(R.string.OriGramCameraLeft,R.string.OriGramCameraCenter,R.string.OriGramCameraRight),i->SharedSettings.roundVideoControlPosition.set(SharedSettings.RoundVideoControlPosition.values()[i])));
        info(R.string.OriGramCameraButtonsInfo);
        header(R.string.OriGramCameraZoom);
        check(R.string.OriGramRoundVideoKeepZoom,SharedSettings.roundVideoKeepZoom::get,()->SharedSettings.roundVideoKeepZoom.set(!SharedSettings.roundVideoKeepZoom.get()));
        check(R.string.OriGramCameraRememberZoom,SharedSettings.roundVideoRememberZoom::get,()->SharedSettings.roundVideoRememberZoom.set(!SharedSettings.roundVideoRememberZoom.get()));
        percentages(R.string.OriGramCameraSensitivity,SharedSettings.roundVideoZoomSensitivity,50,75,100,125,150,200);
        header(R.string.OriGramCameraRecording);
        value(R.string.RoundVideoOutputResolution,()->SharedSettings.roundVideoOutputResolution.get().getSize()+"p",()->choose(R.string.RoundVideoOutputResolution,new String[]{"480p","360p"},i->SharedSettings.roundVideoOutputResolution.set(i==0?RoundVideoSession.OutputResolution.P480:RoundVideoSession.OutputResolution.P360)));
        value(R.string.RoundVideoCameraResolution,()->strings(R.string.RoundVideoCameraResolutionHigh,R.string.RoundVideoCameraResolutionMedium,R.string.RoundVideoCameraResolutionLow)[SharedSettings.roundVideoCameraResolution.get().ordinal()],()->choose(R.string.RoundVideoCameraResolution,strings(R.string.RoundVideoCameraResolutionHigh,R.string.RoundVideoCameraResolutionMedium,R.string.RoundVideoCameraResolutionLow),i->SharedSettings.roundVideoCameraResolution.set(RoundVideoSession.CameraResolution.values()[i])));
        value(R.string.RoundVideoFrameRate,()->SharedSettings.roundVideoFrameRate.get().getValue()+" FPS",()->choose(R.string.RoundVideoFrameRate,new String[]{"30 FPS","60 FPS"},i->SharedSettings.roundVideoFrameRate.set(i==0?RoundVideoSession.FrameRate.FPS_30:RoundVideoSession.FrameRate.FPS_60)));
        value(R.string.RoundVideoBitrate,()->bitrate(SharedSettings.roundVideoVideoBitrate.get()),()->{String[] a=new String[BITRATES.length];for(int i=0;i<a.length;i++)a[i]=bitrate(BITRATES[i]);choose(R.string.RoundVideoBitrate,a,i->SharedSettings.roundVideoVideoBitrate.set(BITRATES[i]));});
        value(R.string.OriGramCameraInitialCamera,()->strings(R.string.OriGramCameraLastCamera,R.string.OriGramCameraFront,R.string.OriGramCameraBack)[SharedSettings.roundVideoInitialCamera.get().ordinal()],()->choose(R.string.OriGramCameraInitialCamera,strings(R.string.OriGramCameraLastCamera,R.string.OriGramCameraFront,R.string.OriGramCameraBack),i->SharedSettings.roundVideoInitialCamera.set(SharedSettings.RoundVideoInitialCamera.values()[i])));
        info(R.string.OriGramRoundVideoAdaptiveBitrateInfo);
        info(R.string.RoundVideoGeneralInfo);
        header(R.string.OriGramCameraAppearance);
        percentages(R.string.OriGramCameraCircleSize,SharedSettings.roundVideoCircleSize,70,80,90,100);
        percentages(R.string.OriGramCameraBackgroundDim,SharedSettings.roundVideoBackgroundDim,0,25,50,75,100);
    }
    private class Adapter extends RecyclerListView.SelectionAdapter{
        final Context context;Adapter(Context c){context=c;}
        @Override public int getItemCount(){return rows.size();}
        @Override public int getItemViewType(int p){return rows.get(p).type;}
        @Override public boolean isEnabled(RecyclerView.ViewHolder h){int p=h.getAdapterPosition();return p>=0&&p<rows.size()&&rows.get(p).action!=null;}
        @NonNull @Override public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent,int type){
            View v;
            switch(type){
                case PREVIEW:v=preview=new Preview(context);break;
                case HEADER:v=new HeaderCell(context);break;
                case CHECK:v=new TextCheckCell(context);break;
                case INFO:v=new TextInfoPrivacyCell(context);break;
                default:v=new TextSettingsCell(context);break;
            }
            v.setLayoutParams(new RecyclerView.LayoutParams(-1,type==PREVIEW?dp(246):-2));
            return new RecyclerListView.Holder(v);
        }
        @Override public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder,int p){
            Row r=rows.get(p);boolean divider=p+1<rows.size()&&(rows.get(p+1).type==CHECK||rows.get(p+1).type==VALUE);
            switch(r.type){
                case HEADER:((HeaderCell)holder.itemView).setText(getString(r.title));break;
                case CHECK:((TextCheckCell)holder.itemView).setTextAndCheck(getString(r.title),r.checked.get(),divider);break;
                case VALUE:((TextSettingsCell)holder.itemView).setTextAndValue(getString(r.title),r.value.get(),divider);break;
                case INFO:((TextInfoPrivacyCell)holder.itemView).setText(getString(r.title));break;
                case PREVIEW:((Preview)holder.itemView).reload();break;
            }
        }
    }
    private class Preview extends FrameLayout{
        final View scene;
        final LinearLayout controls;
        final ImageView flip,flash,reset;
        final TextView label,pause;
        final OriGramCameraGestures gestures;
        final RLottieDrawable flipIcon,flashOn,flashOff;
        boolean rear,lit,paused;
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
            flipIcon=new RLottieDrawable(R.raw.roundcamera_flip,dp(24),dp(24));
            flipIcon.setCallback(flip);flipIcon.setCurrentFrame(flipIcon.getFramesCount()-1);flip.setImageDrawable(flipIcon);
            flashOn=new RLottieDrawable(R.raw.roundcamera_flash_on,dp(24),dp(24));
            flashOff=new RLottieDrawable(R.raw.roundcamera_flash_off,dp(24),dp(24));
            flashOn.setCallback(flash);flashOff.setCallback(flash);
            flashOn.setCurrentFrame(flashOn.getFramesCount()-1);flashOff.setCurrentFrame(flashOff.getFramesCount()-1);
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
        void reload(){
            gestures.reload();
            if(controls.indexOfChild(flip)!=(SharedSettings.roundVideoReverseButtons.get()?1:0)){controls.removeView(flip);controls.addView(flip,SharedSettings.roundVideoReverseButtons.get()?1:0,LayoutHelper.createLinear(44,44));}
            switch(SharedSettings.roundVideoInitialCamera.get()){case FRONT:rear=false;break;case BACK:rear=true;break;default:break;}
            FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)controls.getLayoutParams();
            lp.gravity=Gravity.BOTTOM|Gravity.LEFT;lp.rightMargin=dp(4);
            switch(SharedSettings.roundVideoControlPosition.get()){case CENTER:lp.gravity=Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL;break;case RIGHT:lp.gravity=Gravity.BOTTOM|Gravity.RIGHT;lp.rightMargin=dp(56);break;}
            controls.setLayoutParams(lp);update();
        }
        void perform(RoundVideoDoubleTap a){
            if(a==RoundVideoDoubleTap.NONE||paused)return;
            if(SharedSettings.roundVideoHaptics.get())performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            switch(a){case SWITCH_CAMERA:rear=!rear;zoom=0;lit=false;flipIcon.setCurrentFrame(0);flipIcon.start();break;case RESET_ZOOM:zoom=0;break;case ZOOM_IN:zoom=Math.min(1,zoom+.15f);break;case ZOOM_OUT:zoom=Math.max(0,zoom-.15f);break;case FLASH:lit=!lit;break;case PAUSE:paused=true;break;}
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
