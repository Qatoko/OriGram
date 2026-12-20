package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** In-game speech layer. A tap reveals OR advances, never both.
 * Targets are live views, not hardcoded screen positions. */
final class CvsDialogueScene extends FrameLayout {
    static final class Line {
        final String text;
        final View target;
        final CvsGuideView.Pose pose;
        Line(String text){this(text,null,CvsGuideView.Pose.EXPLAIN);}
        Line(String text,View target){this(text,target,target==null?CvsGuideView.Pose.EXPLAIN:CvsGuideView.Pose.POINT);}
        Line(String text,View target,CvsGuideView.Pose pose){this.text=text;this.target=target;this.pose=pose;}
    }
    private final Line[] lines;
    private final Runnable finished;
    private final CvsGuideView portrait;
    private final CvsAudio audio;
    private final CvsCampaign mentor;
    private final LinearLayout row;
    private final TextView message;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path shade=new Path();
    private final RectF hole=new RectF();
    private final int[] location=new int[2],origin=new int[2];
    private final int accent,slop;
    private int index,shown;
    private boolean running,closed,down,placed;
    private float downX,downY;
    private long next;
    private final Runnable tick=new Runnable(){
        @Override public void run(){
            if(!running||closed||!isAttachedToWindow())return;
            String value=lines[index].text;
            long now=SystemClock.uptimeMillis();
            if(shown<value.length()){
                if(now>=next){
                    int cp=value.codePointAt(shown);
                    shown=value.offsetByCodePoints(shown,1);
                    int delay=cp==','||cp==':'||cp==';'?70:cp=='.'||cp=='!'||cp=='?'||cp=='\n'?125:23;
                    if(audio!=null){
                        if(shown>=value.length())audio.stopGuide(CvsDialogueScene.this);
                        else if(delay>23)audio.pauseGuide(CvsDialogueScene.this);
                        else if(!Character.isWhitespace(cp))audio.speakGuide(CvsDialogueScene.this,mentor,lines[index].pose,true,0);
                    }
                    next=now+delay;renderText();
                }
                postDelayed(this,Math.max(1,next-now));
            }
        }
    };
    CvsDialogueScene(Context context,CvsCampaign mentor,String name,Line[] lines,Runnable finished,CvsAudio audio){
        super(context);
        if(lines.length==0)throw new IllegalArgumentException("Empty dialogue");
        this.lines=lines.clone();this.finished=finished;this.mentor=mentor;this.audio=audio;accent=mentor.accent;
        slop=ViewConfiguration.get(context).getScaledTouchSlop();
        setWillNotDraw(false);setClickable(true);setFocusable(true);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        row=new LinearLayout(context);row.setGravity(Gravity.BOTTOM);row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutDirection(LAYOUT_DIRECTION_LTR);row.setPadding(dp(6),0,dp(12),0);
        portrait=new CvsGuideView(context,mentor);
        row.addView(portrait,new LinearLayout.LayoutParams(dp(136),dp(166)));
        LinearLayout bubble=new LinearLayout(context);bubble.setOrientation(LinearLayout.VERTICAL);
        bubble.setPadding(dp(14),dp(12),dp(14),dp(12));
        bubble.setBackground(CvsGameUi.shape(context,0xffedf0ef,accent,20));
        TextView title=new TextView(context);title.setText(name);title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextSize(14);title.setTextColor(0xff344a4b);
        bubble.addView(title,new LinearLayout.LayoutParams(-1,-2));
        message=new TextView(context);message.setTextSize(16);message.setTextColor(0xff18262b);
        message.setLineSpacing(dp(2),1f);message.setPadding(0,dp(5),0,0);
        bubble.addView(message,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(0,-2,1);bp.bottomMargin=dp(18);
        row.addView(bubble,bp);
        LayoutParams rp=new LayoutParams(-1,-2,Gravity.TOP);
        addView(row,rp);
        showLine();
    }
    private int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
    private void renderText(){
        String value=lines[index].text;
        SpannableString display=new SpannableString(value);
        if(shown<value.length())display.setSpan(new ForegroundColorSpan(Color.TRANSPARENT),shown,value.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        message.setText(display);portrait.setSpeaking(running&&shown<value.length());
    }
    private void showLine(){
        if(audio!=null)audio.stopGuide(this);
        removeCallbacks(tick);shown=0;next=SystemClock.uptimeMillis()+80;
        portrait.setPose(lines[index].pose);
        setContentDescription(lines[index].text);renderText();
        requestLayout();invalidate();
        if(running)post(tick);
    }
    void setRunning(boolean value){
        if(running==value)return;
        running=value;removeCallbacks(tick);if(!value&&audio!=null)audio.stopGuide(this);
        portrait.setAnimated(value);
        portrait.setSpeaking(value&&shown<lines[index].text.length());
        if(value&&!closed){next=SystemClock.uptimeMillis()+23;post(tick);}
    }
    @Override protected void onAttachedToWindow(){
        super.onAttachedToWindow();
        row.setTranslationX(-dp(36));row.setAlpha(0f);
        row.animate().translationX(0).alpha(1f).setDuration(220).start();
        if(running){removeCallbacks(tick);post(tick);}
    }
    @Override protected void onDetachedFromWindow(){
        if(audio!=null)audio.stopGuide(this);
        removeCallbacks(tick);row.animate().cancel();portrait.setSpeaking(false);running=false;
        super.onDetachedFromWindow();
    }
    private boolean locate(){
        View target=lines[index].target;
        if(target==null||!target.isShown()||target.getWidth()==0||target.getHeight()==0){hole.setEmpty();return false;}
        target.getLocationInWindow(location);getLocationInWindow(origin);
        float x=location[0]-origin[0],y=location[1]-origin[1];
        hole.set(x-dp(3),y-dp(3),x+target.getWidth()+dp(3),y+target.getHeight()+dp(3));
        return hole.intersect(0,0,getWidth(),getHeight());
    }
    @Override protected void onSizeChanged(int w,int h,int oldw,int oldh){
        super.onSizeChanged(w,h,oldw,oldh);placed=false;
    }
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
        super.onLayout(changed,l,t,r,b);
        boolean target=locate();
        float y=target&&hole.centerY()>getHeight()*.5f?dp(12):Math.max(0,getHeight()-row.getHeight()-dp(18));
        if(!placed){row.setTranslationY(y);placed=true;}
        else if(Math.abs(row.getTranslationY()-y)>dp(1)){
            row.animate().translationY(y).setDuration(220).start();
        }
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        boolean target=locate();
        shade.rewind();shade.setFillType(Path.FillType.EVEN_ODD);
        shade.addRect(0,0,getWidth(),getHeight(),Path.Direction.CW);
        if(target)shade.addRoundRect(hole,dp(10),dp(10),Path.Direction.CW);
        paint.setStyle(Paint.Style.FILL);paint.setColor(0x980b1117);c.drawPath(shade,paint);
        if(target){
            paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(2));paint.setColor(accent);
            c.drawRoundRect(hole,dp(10),dp(10),paint);paint.setStyle(Paint.Style.FILL);
        }
    }
    @Override public boolean onInterceptTouchEvent(MotionEvent event){return true;}
    @Override public boolean onTouchEvent(MotionEvent event){
        switch(event.getActionMasked()){
            case MotionEvent.ACTION_DOWN:down=running;downX=event.getX();downY=event.getY();return true;
            case MotionEvent.ACTION_MOVE:
                if(Math.abs(event.getX()-downX)>slop||Math.abs(event.getY()-downY)>slop)down=false;
                return true;
            case MotionEvent.ACTION_UP:if(down&&running)performClick();down=false;return true;
            case MotionEvent.ACTION_CANCEL:
            case MotionEvent.ACTION_POINTER_DOWN:down=false;return true;
            default:return true;
        }
    }
    @Override public boolean performClick(){
        super.performClick();
        if(closed||!running)return false;
        if(shown<lines[index].text.length()){
            shown=lines[index].text.length();removeCallbacks(tick);if(audio!=null)audio.stopGuide(this);renderText();
        }else if(index+1<lines.length){index++;showLine();}
        else complete();
        return true;
    }
    void complete(){
        if(closed)return;
        closed=true;removeCallbacks(tick);if(audio!=null)audio.stopGuide(this);portrait.setSpeaking(false);finished.run();
    }
}
