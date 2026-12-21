package org.telegram.ui.minigames;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.telegram.messenger.OriGramPvSPacks;
import org.telegram.messenger.OriGramSettingsStrings;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.FileLog;

/** An honest visual test of the downloaded authored model, separate from the
 * temporary combat roster. No downloads or game progress mutations here. */
final class FvsModelLab {
    private static String text(String key){return OriGramSettingsStrings.ogText(key);}
    private static int dp(Context c,float n){return CvsGameUi.dp(c,n);}
    static void open(Activity a){
        if(a.isFinishing()||a.isDestroyed())return;
        LinearLayout content=new LinearLayout(a);content.setOrientation(LinearLayout.VERTICAL);
        Preview preview=new Preview(a);
        content.addView(preview,new LinearLayout.LayoutParams(-1,dp(a,136)));
        TextView status=new TextView(a);status.setTextColor(FvsUi.MUTED);status.setGravity(Gravity.CENTER);status.setTextSize(12);
        status.setText(text("fvs_model_preview_note"));content.addView(status,new LinearLayout.LayoutParams(-1,-2));
        String[] keys={"fvs_motion_idle","fvs_motion_move","fvs_motion_action","fvs_motion_hit","fvs_motion_death","fvs_model_brace"};
        Button[] buttons=new Button[keys.length];LinearLayout row=null;
        for(int i=0;i<keys.length;i++){
            if(i%3==0){row=new LinearLayout(a);content.addView(row,new LinearLayout.LayoutParams(-1,dp(a,34)));}
            final int clip=i;Button b=new Button(a);b.setText(text(keys[i]));b.setTextSize(12);FvsUi.action(b,FvsUi.FREEDOM);
            buttons[i]=b;row.addView(b,new LinearLayout.LayoutParams(0,-1,1));
            b.setOnClickListener(v->{for(int j=0;j<buttons.length;j++)buttons[j].setSelected(j==clip);preview.play(clip);});
        }
        android.app.Dialog dialog=CvsGameDialog.content(a,text("fvs_model_plukh"),content);
        if(dialog==null)return;
        buttons[0].setSelected(true);
    }
    private static final class Preview extends View {
        private static final float[] DURATION={1.8f,.9f,.9f,.38f,1.25f,1.8f};
        private final FvsPlukhBattleArt art=new FvsPlukhBattleArt();
        private final FvsBookIllustration illustration=new FvsBookIllustration();
        private int clip;
        private float time;
        private long previous;
        private boolean queued;
        private final Runnable tick=()->{queued=false;if(active())invalidate();};
        Preview(Context c){super(c);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
        
        void play(int value){clip=value;time=0;wake();}
        private boolean active(){return isAttachedToWindow()&&isShown()&&getWindowVisibility()==VISIBLE&&hasWindowFocus();}
        private boolean looping(){return clip==0||clip==1||clip==5;}
        private void stop(){if(tick!=null)removeCallbacks(tick);queued=false;previous=0;}
        private void wake(){stop();invalidate();}
        @Override protected void onDraw(Canvas c){
            float w=getWidth(),h=getHeight();
            if(w<12||h<12)return;
            
            long now=SystemClock.uptimeMillis();boolean run=active();
            if(run){if(previous!=0)time+=Math.min(.05f,(now-previous)/1000f);previous=now;}else previous=0;
            float duration=DURATION[clip];
            if(looping())time%=duration;else time=Math.min(duration,time);
            int saved=illustration.begin(c,w,h,FvsUnit.SPAMMER,FvsUnit.Role.DEFENSE,true);
            try{
                if(illustration.scale>0)art.drawPose(c,illustration.x,illustration.ground,illustration.scale,false,clip,time/duration,1,0,0,0,true);
            }finally{illustration.end(c,saved);}
            if(run&&(looping()||time<duration)&&!queued){queued=true;postOnAnimation(tick);}
        }
        @Override protected void onAttachedToWindow(){super.onAttachedToWindow();wake();}
        @Override protected void onDetachedFromWindow(){stop();super.onDetachedFromWindow();}
        @Override protected void onVisibilityChanged(View v,int visibility){super.onVisibilityChanged(v,visibility);if(tick!=null)wake();}
        @Override protected void onWindowVisibilityChanged(int visibility){super.onWindowVisibilityChanged(visibility);if(tick!=null)wake();}
        @Override public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);wake();}
    }
}
