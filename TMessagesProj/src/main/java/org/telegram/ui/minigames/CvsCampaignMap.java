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
    private final View[] nodes=new View[levels.length],rows=new View[levels.length];
    private final View[] extraNodes=new View[levels.length],extraRows=new View[levels.length];
    private View frontier;
    private static final float[] OFFSETS={.85f,1.30f,.65f,1.1f,1.45f,.8f,1.2f};
    private static final int[] HEIGHTS={112,148,100,132,165,104,122};
    private static int tint(CvsStoryLevel l){
        switch(l.chapter()){
            case "DAY":return 0xffe4c47f;
            case "NIGHT":return 0xffa6a4e8;
            case "FOG":return 0xffa7d1b3;
            case "WATER":return 0xff83c9e8;
            default:return 0xffe0a0a9;
        }
    }
    private static int terrain(CvsStoryLevel l){
        switch(l.chapter()){
            case "DAY":return 0xff31372b;
            case "NIGHT":return 0xff292840;
            case "FOG":return 0xff293a35;
            case "WATER":return 0xff203843;
            default:return 0xff3d2932;
        }
    }
    private static boolean left(int i){return i%7==0||i%7==1||i%7==4;}
    private int dp(float v){return CvsGameUi.dp(getContext(),v);}
    private static String text(String key){return OriGramSettingsStrings.ogText(key);}
    CvsCampaignMap(Context context,CvsCampaignProgress progress,CvsMenuView.LevelListener listener,java.util.function.IntConsumer modes){
        super(context);this.progress=progress;
        setOrientation(VERTICAL);setLayoutDirection(View.LAYOUT_DIRECTION_LTR);setWillNotDraw(false);
        for(int i=0;i<levels.length;i++){
            CvsStoryLevel level=levels[i];
            CvsMapProgress.State state=CvsMapProgress.state(level,progress);
            boolean ready=state!=CvsMapProgress.State.LOCKED,boss=level==CvsStoryLevel.DAY_6||level==CvsStoryLevel.FINAL_10;
            LinearLayout row=new LinearLayout(context);rows[i]=row;row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBaselineAligned(false);row.setMinimumHeight(dp(HEIGHTS[i%HEIGHTS.length]+(i>0&&!levels[i-1].chapter().equals(level.chapter())?30:0)));
            row.setPadding(0,dp(8),0,dp(8));
            LinearLayout cell=new LinearLayout(context);cell.setGravity(Gravity.CENTER);
            View node=new Node(context,level,state,boss);nodes[i]=node;
            cell.addView(node,new LayoutParams(dp(boss?72:62),dp(boss?72:62)));
            LinearLayout info=new LinearLayout(context);info.setOrientation(VERTICAL);
            info.setGravity(Gravity.CENTER);info.setPadding(dp(4),dp(8),dp(4),dp(8));
            info.setBackground(CvsGameUi.shape(context,terrain(level),
                    state==CvsMapProgress.State.NEXT?tint(level):0xff41484b,14));
            String name=text("cvs_story_level_"+level.number);
            String reward=level.rewardClass.isEmpty()?text("pvs_batteries")+" +"+level.batteries:text("cvs_class_"+level.rewardClass.toLowerCase(java.util.Locale.ROOT));
            String status=text(state==CvsMapProgress.State.COMPLETE?"cvs_story_completed":
                    state==CvsMapProgress.State.NEXT?"cvs_story_play":"cvs_story_locked");
            info.addView(label(name,15,ready?0xffe6edf0:0xffaeb9c4),new LayoutParams(-1,-2));
            if(level==CvsStoryLevel.DAY_6)info.addView(label(text("pvs_map_boss"),12,0xffd5b875),new LayoutParams(-1,-2));
            info.addView(label(level.rewardClass.isEmpty()?reward:(state==CvsMapProgress.State.COMPLETE?text("cvs_story_unlocked"):text("pvs_map_reward"))+" · "+reward,
                    11,0xffaeb9c4),new LayoutParams(-1,-2));
            float weight=OFFSETS[i%OFFSETS.length];
            if(left(i)){row.addView(cell,new LayoutParams(0,-2,weight));row.addView(info,new LayoutParams(0,-2,1.4f));}
            else{row.addView(info,new LayoutParams(0,-2,1.4f));row.addView(cell,new LayoutParams(0,-2,weight));}
            row.setContentDescription(text("cvs_story_level")+" "+CvsCampaignStops.displayNumber(level.number)+" · "+name+" · "+status+" · "+reward);
            row.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
            row.setFocusable(ready);row.setEnabled(ready);
            if(ready)row.setOnClickListener(v->listener.level(level));
            addView(row,new LayoutParams(-1,-2));
            if(state==CvsMapProgress.State.NEXT||frontier==null)frontier=row;
            int choice=CvsCampaignStops.after(level.number);
            if(choice!=0){
                addStop(context,i,choice,modes);
                if(choice==1&&CvsCampaignStops.available(choice,progress))frontier=extraRows[i];
            }
        }
    }
    private void addStop(Context c,int index,int choice,java.util.function.IntConsumer modes){
        boolean ready=CvsCampaignStops.available(choice,progress);
        boolean endless=choice==1;
        LinearLayout row=new LinearLayout(c);extraRows[index]=row;
        row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(6),dp(12),dp(6),dp(12));
        row.setMinimumHeight(dp(endless?152:116));
        LinearLayout cell=new LinearLayout(c);cell.setGravity(Gravity.CENTER);
        TextView node=label(endless?"∞":Integer.toString(CvsCampaignStops.displayNumber(levels[index].number)+1),endless?40:23,ready?0xffffdca1:0xff9ca7ac);
        node.setBackground(CvsGameUi.shape(c,ready?0xff443829:0xff242c32,ready?0xffc7a46d:0xff596268,18));
        cell.addView(node,new LayoutParams(dp(endless?82:66),dp(endless?82:66)));extraNodes[index]=node;
        LinearLayout info=new LinearLayout(c);info.setOrientation(VERTICAL);info.setGravity(Gravity.CENTER);
        info.setPadding(dp(4),dp(8),dp(4),dp(8));
        info.setBackground(CvsGameUi.shape(c,0xff302e3e,ready?0xffaa9ecf:0xff454550,14));
        info.addView(label(text("pvs_mode_"+choice),15,ready?0xfff0e2c6:0xffaeb9c4),new LayoutParams(-1,-2));
        info.addView(label(text(endless?"pvs_map_endless":"pvs_map_trial"),12,0xffbbacd7),new LayoutParams(-1,-2));
        if(left(index)){row.addView(info,new LayoutParams(0,-2,1.4f));row.addView(cell,new LayoutParams(0,-2,1));}
        else{row.addView(cell,new LayoutParams(0,-2,1));row.addView(info,new LayoutParams(0,-2,1.4f));}
        row.setEnabled(ready);row.setFocusable(ready);row.setContentDescription(node.getText()+" · "+text("pvs_mode_"+choice)+" · "+text(ready?"cvs_story_play":"cvs_story_locked"));
        if(ready)row.setOnClickListener(v->modes.accept(choice));
        addView(row,new LayoutParams(-1,-2));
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
        p.setStyle(Paint.Style.FILL);
        for(int i=0;i<levels.length;i++){
            View row=rows[i];if(row==null)continue;
            p.setColor(terrain(levels[i]));
            float y=row.getTop(),h=row.getHeight(),w=getWidth();
            c.drawRoundRect(0,y+dp(2),w,y+h-dp(2),dp(18),dp(18),p);
            p.setColor((tint(levels[i])&0x00ffffff)|0x23000000);
            float x=left(i)?w*.14f:w*.86f;
            if(levels[i].chapter().equals("WATER")){
                for(int j=0;j<3;j++)c.drawOval(x-dp(22),y+h*(.2f+j*.25f),x+dp(22),y+h*(.2f+j*.25f)+dp(4),p);
            }else if(levels[i].chapter().equals("NIGHT")){
                c.drawCircle(x,y+h*.18f,dp(9),p);c.drawCircle(w-x,y+h*.82f,dp(3),p);
            }else if(levels[i].chapter().equals("FOG")){
                c.drawOval(x-dp(32),y+h*.1f,x+dp(32),y+h*.3f,p);
            }else{
                for(int j=0;j<3;j++)c.drawRoundRect(x+j*dp(8)-dp(12),y+h*.68f-j*dp(4),x+j*dp(8)-dp(6),y+h*.9f,dp(2),dp(2),p);
            }
        }
        p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(3));
        for(int i=0;i<levels.length;i++){
            View row=rows[i],node=nodes[i];
            if(extraNodes[i]!=null){
                View next=extraNodes[i],nextRow=extraRows[i];
                p.setColor(CvsCampaignStops.available(CvsCampaignStops.after(levels[i].number),progress)?0xffc7a46d:0xff657276);
                connect(c,row,node,nextRow,next,i);
                row=nextRow;node=next;
            }
            if(i+1<levels.length){
                p.setColor(CvsMapProgress.connected(levels[i],levels[i+1],progress)?tint(levels[i]):0xff657276);
                connect(c,row,node,rows[i+1],nodes[i+1],i);
            }
        }
        p.setStyle(Paint.Style.FILL);
    }
    private void connect(Canvas c,View a,View node,View b,View next,int i){
            View ac=(View)node.getParent(),bc=(View)next.getParent();
            float x=ac.getLeft()+node.getLeft()+node.getWidth()*.5f;
            float nx=bc.getLeft()+next.getLeft()+next.getWidth()*.5f;
            float y=a.getTop()+ac.getTop()+node.getTop()+node.getHeight()*.5f;
            float ny=b.getTop()+bc.getTop()+next.getTop()+next.getHeight()*.5f;
            float mid=(y+ny)*.5f;
            path.rewind();path.moveTo(x,y);
            if(Math.abs(x-nx)<dp(20)){path.cubicTo(x+(left(i)?dp(20):-dp(20)),mid,nx,mid,nx,ny);}
            else if(i%3==0){path.lineTo(x,mid);path.lineTo(nx,mid);path.lineTo(nx,ny);}
            else path.cubicTo(x,mid,nx,mid,nx,ny);
            c.drawPath(path,p);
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
            int tint=next||done?CvsCampaignMap.tint(level):0xffa0a6a8;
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
            c.drawText(Integer.toString(CvsCampaignStops.displayNumber(level.number)),0,-2-(p.ascent()+p.descent())*.5f,p);
            p.setStrokeWidth(1.8f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
            p.setStyle(Paint.Style.STROKE);
            if(done){path.rewind();path.moveTo(-5,15);path.lineTo(-1,19);path.lineTo(6,12);c.drawPath(path,p);}
            else if(next){path.rewind();path.moveTo(-3,12);path.lineTo(4,16);path.lineTo(-3,20);path.close();p.setStyle(Paint.Style.FILL);c.drawPath(path,p);}
            else{c.drawRoundRect(-5,14,5,21,1,1,p);c.drawArc(-3,9,3,17,180,180,false,p);}
            c.restoreToCount(save);
        }
    }
}
