package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.telegram.messenger.OriGramSettingsStrings;

/** The preview owns a non-running raid; no currency or progress is changed here. */
final class CvsRaidPicker extends LinearLayout {
    interface Listener {void start(int[] deck);}
    private final CvsTeamSelection selection;
    private final Button[] cards;
    private final TextView order,description;
    private final Preview preview;
    private final CvsRoster.Fighter[] allies;
    private static String text(String key){return OriGramSettingsStrings.ogText(key);}
    private int dp(int n){return CvsGameUi.dp(getContext(),n);}
    CvsRaidPicker(Context c,CvsRaid raid,CvsRoster.Fighter[] allies,Runnable back,Runnable audio,Listener start){
        this(c,raid,allies,CvsRoute.SAFETY_ATTACK,back,audio,start);
    }
    CvsRaidPicker(Context c,CvsRaid raid,CvsRoster.Fighter[] allies,CvsRoute route,Runnable back,Runnable audio,Listener start){
        super(c);this.allies=allies;setOrientation(VERTICAL);setBackgroundColor(0xff14191e);
        selection=new CvsTeamSelection(raid.unlocked,raid.unlocked);
        for(int i=0;i<raid.unlocked;i++)selection.toggle(i);
        cards=new Button[raid.unlocked];
        LinearLayout header=row(c);
        CvsHudButton exit=new CvsHudButton(c,CvsHudButton.Icon.BACK);
        exit.setContentDescription(text("cvs_menu_back"));exit.setOnClickListener(v->back.run());
        header.addView(exit,new LayoutParams(dp(46),dp(46)));
        header.addView(label(text("pvs_raid_pick"),17),new LayoutParams(0,-2,1));
        CvsHudButton music=new CvsHudButton(c,CvsHudButton.Icon.MUSIC);
        music.setContentDescription(text("cvs_audio_settings"));music.setOnClickListener(v->audio.run());
        header.addView(music,new LayoutParams(dp(46),dp(46)));addView(header,new LayoutParams(-1,-2));
        addView(label(text("pvs_raid_scout")+" · "+text(route.missionTitle(raid.mission)),14),new LayoutParams(-1,-2));
        preview=new Preview(c,raid,this::inspect);
        LinearLayout middle=row(c);middle.setBaselineAligned(false);
        addView(middle,new LayoutParams(-1,0,1));
        middle.addView(preview,new LayoutParams(0,-1,1));
        LinearLayout panel=new LinearLayout(c);panel.setOrientation(VERTICAL);
        panel.setPadding(dp(8),dp(6),dp(8),dp(8));panel.setBackground(CvsGameUi.shape(c,0xff192328,0xff192328,18));
        middle.addView(panel,new LayoutParams(0,-1,1.45f));
        order=label("",15);panel.addView(order,new LayoutParams(-1,-2));
        description=label(text("pvs_raid_inspect_hint"),13);
        android.widget.ScrollView detail=new android.widget.ScrollView(c);detail.addView(description,new android.widget.ScrollView.LayoutParams(-1,-2));
        panel.addView(detail,new LayoutParams(-1,dp(44)));
        android.widget.HorizontalScrollView rosterScroll=new android.widget.HorizontalScrollView(c);rosterScroll.setHorizontalScrollBarEnabled(false);rosterScroll.setFillViewport(true);
        LinearLayout roster=row(c);roster.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL);
        rosterScroll.addView(roster,new android.widget.HorizontalScrollView.LayoutParams(-2,-1));
        panel.addView(rosterScroll,new LayoutParams(-1,0,1));
        for(int i=0;i<cards.length;i++){
            final int id=i;
            Button b=new Button(c);CvsHudButton.styleText(b);b.setTextSize(13);b.setPadding(dp(3),dp(4),dp(3),dp(4));
            b.setOnClickListener(v->{preview.clearSelection();String detailText=text("pvs_raid_unit_desc_"+id);if(route==CvsRoute.FREEDOM_ATTACK&&id==CvsRaid.Unit.PING.ordinal())detailText+="\n"+text("fvs_ping_independent");if(route==CvsRoute.SAFETY_ATTACK&&id==CvsRaid.Unit.RAM.ordinal())detailText+="\n"+text("fvs_ram_cover");description.setText(detailText);if(id!=0){selection.toggle(id);refresh();}});
            cards[i]=b;LayoutParams lp=new LayoutParams(dp(116),dp(58));lp.setMargins(dp(2),dp(2),dp(2),dp(2));roster.addView(b,lp);
        }
        Button go=new Button(c);CvsHudButton.styleText(go);go.setText(text("pvs_story_start"));
        go.setOnClickListener(v->{int[] deck=new int[selection.count()];for(int i=0;i<deck.length;i++)deck[i]=selection.at(i);start.start(deck);});
        panel.addView(go,new LayoutParams(-1,dp(40)));refresh();
    }
    private void inspect(int type){description.setText(text("pvs_raid_guard_"+type));((android.widget.ScrollView)description.getParent()).scrollTo(0,0);}
    private LinearLayout row(Context c){LinearLayout r=new LinearLayout(c);r.setGravity(Gravity.CENTER);r.setLayoutDirection(LAYOUT_DIRECTION_LTR);return r;}
    private TextView label(String value,int sp){
        TextView t=new TextView(getContext());t.setGravity(Gravity.CENTER);t.setTextColor(0xffdce9e9);t.setTextSize(sp);t.setText(value);return t;
    }
    private void refresh(){
        StringBuilder names=new StringBuilder(text("pvs_raid_deck")).append(": ");
        for(int j=0;j<selection.count();j++){if(j>0)names.append(" · ");names.append(text("pvs_unit_"+selection.at(j)));}
        order.setText(names);
        for(int i=0;i<cards.length;i++){
            int pos=selection.position(i);
            String name=text("pvs_unit_"+i);
            CvsWifiArt.price(cards[i],(pos>=0?(pos+1)+". ":"")+name,CvsRaid.UNITS[i].cost);
            CvsWifiArt.portrait(cards[i],allies[i]);
            cards[i].setSelected(pos>=0);cards[i].setAlpha(pos>=0?1:.5f);
            cards[i].setTextColor(pos>=0?0xffffda8b:0xffe6edf0);
            if(i==0)cards[i].setContentDescription(name+" · "+text("pvs_raid_ping_required"));
        }
    }
    private static final class Preview extends View {
        final CvsRaid raid;
        final CvsCharacterRig rig=new CvsCharacterRig();
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        final java.util.function.IntConsumer inspect;
        final CvsPreviewDecor decor=new CvsPreviewDecor("RAID");
        int selected=-1;
        Preview(Context c,CvsRaid raid,java.util.function.IntConsumer inspect){super(c);this.raid=raid;this.inspect=inspect;setFocusable(true);setClickable(true);setContentDescription(text("pvs_inspect_enemies"));}
        void clearSelection(){selected=-1;setContentDescription(text("pvs_inspect_enemies"));invalidate();}
        private void choose(int index){selected=index;int type=raid.guards[index/3][index%3].type;setContentDescription(text("pvs_raid_guard_"+type));inspect.accept(type);invalidate();}
        @Override public boolean performClick(){super.performClick();for(int i=1;i<=15;i++){int index=(selected+i)%15;if(raid.guards[index/3][index%3].hp>0){choose(index);break;}}return true;}
        @Override public boolean onTouchEvent(android.view.MotionEvent e){
            if(e.getActionMasked()==android.view.MotionEvent.ACTION_UP){
                float w=getWidth(),h=getHeight();if(w<=0||h<=0)return true;
                float lane=w/5f,size=Math.min(lane*.34f,h/11f*.56f),best=1;int index=-1;
                for(int r=0;r<5;r++)for(int j=0;j<3;j++)if(raid.guards[r][j].hp>0){
                    float dx=(e.getX()-(r+.5f)*lane)/Math.max(size,lane*.35f);
                    float dy=(e.getY()-CvsRaid.botY(CvsRaid.position(j),h)+size*.20f)/Math.max(size*1.35f,h/11f*.5f);
                    float d=dx*dx+dy*dy;if(d<=best){best=d;index=r*3+j;}
                }
                if(index>=0)choose(index);
            }
            return true;
        }
        @Override protected void onDraw(Canvas c){
            float w=getWidth(),h=getHeight();if(w<=0||h<=0)return;
            float lane=w/5f,step=h/11f,size=Math.min(lane*.34f,step*.56f);
            float t=android.os.SystemClock.uptimeMillis()%120000/1000f;
            decor.draw(c,w,h,t);
            for(int r=0;r<5;r++){
                float x=(r+.5f)*lane;
                p.setColor(0xb322393b);c.drawRoundRect(x-lane*.47f,3,x+lane*.47f,h-3,6,6,p);
                p.setColor(0xff47645c);c.drawRoundRect(x-lane*.4f,step*.12f,x+lane*.4f,step*.42f,4,4,p);
                p.setColor(0xffb49a70);c.drawRoundRect(x-lane*.4f,h-step*.42f,x+lane*.4f,h-step*.12f,4,4,p);
                for(int j=0;j<3;j++){
                    CvsRaid.Guard g=raid.guards[r][j];if(g.hp<=0)continue;
                    float y=CvsRaid.botY(CvsRaid.position(j),h);
                    if(selected==r*3+j){p.setColor(0x6686d7bd);c.drawRoundRect(x-lane*.42f,y-size*1.3f,x+lane*.42f,y+size,8,8,p);}
                    int save=c.save();c.translate(x,y+size*.84f);c.scale(size/36,size/36);
                    rig.fighter(c,g.role(),CvsCharacterRig.View.FRONT,null,g.type==CvsRaid.BLOGGER?0xffe6c46c:g.type==2?0xff90b8e4:0xff80cbb2,t+r,0,0,0,0,255);
                    c.restoreToCount(save);
                }
            }
            if(isShown()&&hasWindowFocus())postInvalidateDelayed(33);
        }
        @Override public void onWindowFocusChanged(boolean focused){super.onWindowFocusChanged(focused);if(focused)invalidate();}
    }
}
