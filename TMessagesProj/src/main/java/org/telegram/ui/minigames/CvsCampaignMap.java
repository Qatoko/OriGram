package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.telegram.messenger.OriGramSettingsStrings;

/** Route follows the existing sequential catalogue; actual Views own accessibility and taps. */
final class CvsCampaignMap extends LinearLayout {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    private final CvsStoryLevel[] levels=CvsStoryLevel.values();
    private final CvsCampaignProgress progress;
    private final View[] nodes=new View[levels.length];
    private View frontier;
    private int dp(float v){return CvsGameUi.dp(getContext(),v);}
    private static String text(String key){return OriGramSettingsStrings.ogText(key);}
    CvsCampaignMap(Context context,CvsCampaignProgress progress,CvsMenuView.LevelListener listener){
        super(context);this.progress=progress;
        setOrientation(VERTICAL);setLayoutDirection(View.LAYOUT_DIRECTION_LTR);setWillNotDraw(false);
        for(int i=0;i<levels.length;i++){
            CvsStoryLevel level=levels[i];
            CvsMapProgress.State state=CvsMapProgress.state(level,progress);
            boolean ready=state!=CvsMapProgress.State.LOCKED,boss=level==CvsStoryLevel.DAY_6||level==CvsStoryLevel.FINAL_10;
            LinearLayout row=new LinearLayout(context);row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBaselineAligned(false);row.setMinimumHeight(dp(108));
            row.setPadding(0,dp(8),0,dp(8));
            LinearLayout cell=new LinearLayout(context);cell.setGravity(Gravity.CENTER);
            View node=new Node(context,level,state,boss);nodes[i]=node;
            cell.addView(node,new LayoutParams(dp(boss?72:62),dp(boss?72:62)));
            LinearLayout info=new LinearLayout(context);info.setOrientation(VERTICAL);
            info.setGravity(Gravity.CENTER);info.setPadding(dp(4),dp(8),dp(4),dp(8));
            info.setBackground(CvsGameUi.shape(context,ready?0xff222d32:0xff1a2328,
                    state==CvsMapProgress.State.NEXT?0xff527b6b:0xff334047,14));
            String name=text("cvs_story_level_"+level.number);
            String reward=level.rewardClass.isEmpty()?"+"+level.coins+" "+text("cvs_story_coins"):text("cvs_class_"+level.rewardClass.toLowerCase(java.util.Locale.ROOT));
            String status=text(state==CvsMapProgress.State.COMPLETE?"cvs_story_completed":
                    state==CvsMapProgress.State.NEXT?"cvs_story_play":"cvs_story_locked");
            info.addView(label(name,15,ready?0xffe6edf0:0xffaeb9c4),new LayoutParams(-1,-2));
            if(level==CvsStoryLevel.DAY_6)info.addView(label(text("pvs_map_boss"),12,0xffd5b875),new LayoutParams(-1,-2));
            info.addView(label(level.rewardClass.isEmpty()?reward:(state==CvsMapProgress.State.COMPLETE?text("cvs_story_unlocked"):text("pvs_map_reward"))+" · "+reward,
                    11,0xffaeb9c4),new LayoutParams(-1,-2));
            if((i&1)==0){row.addView(cell,new LayoutParams(0,-2,1));row.addView(info,new LayoutParams(0,-2,1));}
            else{row.addView(info,new LayoutParams(0,-2,1));row.addView(cell,new LayoutParams(0,-2,1));}
            row.setContentDescription(text("cvs_story_level")+" "+level.number+" · "+name+" · "+status+" · "+reward);
            row.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
            row.setFocusable(ready);row.setEnabled(ready);
            if(ready)row.setOnClickListener(v->listener.level(level));
            addView(row,new LayoutParams(-1,-2));
            if(state==CvsMapProgress.State.NEXT||frontier==null)frontier=row;
            if(progress.completed>=levels.length&&i==levels.length-1)frontier=row;
        }
    }
    View frontier(){return frontier;}
    private TextView label(String value,int sp,int tint){
        TextView t=new TextView(getContext());t.setText(value);t.setTextSize(sp);t.setGravity(Gravity.CENTER);
        t.setTextColor(tint);t.setPadding(0,dp(2),0,dp(2));
        t.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        return t;
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(3));
        for(int i=0;i<levels.length-1;i++){
            View a=getChildAt(i),b=getChildAt(i+1);
            float x=getWidth()*((i&1)==0?.25f:.75f),nx=getWidth()-x;
            float y=a.getTop()+a.getHeight()*.5f,ny=b.getTop()+b.getHeight()*.5f;
            float mid=(y+ny)*.5f;
            p.setColor(CvsMapProgress.connected(levels[i],levels[i+1],progress)?0xff80cbb2:0xff3a4b50);
            path.rewind();path.moveTo(x,y);path.cubicTo(x,mid,nx,mid,nx,ny);c.drawPath(path,p);
        }
        p.setStyle(Paint.Style.FILL);
    }
    private static final class Node extends View {
        private final CvsStoryLevel level;
        private final CvsMapProgress.State state;
        private final boolean boss;
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path=new Path();
        Node(Context c,CvsStoryLevel level,CvsMapProgress.State state,boolean boss){
            super(c);this.level=level;this.state=state;this.boss=boss;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        @Override protected void onDraw(Canvas c){
            float s=Math.min(getWidth(),getHeight())/64f;
            int save=c.save();c.translate(getWidth()*.5f,getHeight()*.5f);c.scale(s,s);
            boolean next=state==CvsMapProgress.State.NEXT,done=state==CvsMapProgress.State.COMPLETE;
            int tint=next?0xffa5e5ce:done?0xff80cbb2:0xff768789;
            p.setStyle(Paint.Style.FILL);p.setColor(next?0xff2e4943:done?0xff253b35:0xff192328);
            if(boss)c.drawRoundRect(-27,-27,27,27,12,12,p);else c.drawCircle(0,0,27,p);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(next?2.8f:1.6f);p.setColor(tint);
            if(boss)c.drawRoundRect(-27,-27,27,27,12,12,p);else c.drawCircle(0,0,27,p);
            if(next){
                p.setStrokeWidth(1.2f);p.setColor(0x6680cbb2);
                if(boss)c.drawRoundRect(-31,-31,31,31,15,15,p);else c.drawCircle(0,0,31,p);
            }
            p.setColor(tint);p.setStyle(Paint.Style.FILL);
            p.setTextAlign(Paint.Align.CENTER);p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextSize(20);
            c.drawText(Integer.toString(level.number),0,-2-(p.ascent()+p.descent())*.5f,p);
            p.setStrokeWidth(1.8f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
            p.setStyle(Paint.Style.STROKE);
            if(done){path.rewind();path.moveTo(-5,15);path.lineTo(-1,19);path.lineTo(6,12);c.drawPath(path,p);}
            else if(next){path.rewind();path.moveTo(-3,12);path.lineTo(4,16);path.lineTo(-3,20);path.close();p.setStyle(Paint.Style.FILL);c.drawPath(path,p);}
            else{c.drawRoundRect(-5,14,5,21,1,1,p);c.drawArc(-3,9,3,17,180,180,false,p);}
            c.restoreToCount(save);
        }
    }
}
