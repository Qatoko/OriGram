package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.telegram.messenger.OriGramSettingsStrings;

/** A close-up room with physical upgrade objects, local previews and a mentor.
 * Nothing is purchased by opening or inspecting the room. */
final class FvsUpgradeRoom extends LinearLayout {
    private final FvsWalletStore store;
    private final FvsCurrency currency;
    private final FvsRoomUpgrade.Kind kind;
    private final boolean freedom;
    private final CvsAudio audio;
    private final Runnable changed;
    private final CvsGuideView guide;
    private final TextView details,panelSpeech;
    private final Balance balance;
    private final LinearLayout panel,stage;
    private final ObjectView preview;
    private final Button purchase;
    private final ObjectView[] objects=new ObjectView[2];
    private FvsUnit.Role selected;
    private int quotedLevel;
    private boolean ready;
    private long nextPurchase;
    private final int tint,wall,wood;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    private static String text(String key){return OriGramSettingsStrings.ogText(key);}
    private int dp(float v){return CvsGameUi.dp(getContext(),v);}
    FvsUpgradeRoom(Context c,FvsWorldCamera.Zone zone,boolean shop,FvsWalletStore store,
                   CvsAudio audio,Runnable close,Runnable changed){
        super(c);this.store=store;this.audio=audio;this.changed=changed;
        freedom=zone==FvsWorldCamera.Zone.FREEDOM;
        currency=freedom?FvsCurrency.KEYS:FvsCurrency.EYES;
        kind=shop?FvsRoomUpgrade.Kind.RELOAD:FvsRoomUpgrade.Kind.SUPPLY;
        tint=freedom?0xff557e69:0xff637b80;wall=freedom?0xffd5ceb1:0xffb7c4c0;wood=freedom?0xff9f896d:0xff829397;
        setOrientation(VERTICAL);setClickable(true);setWillNotDraw(false);setLayoutDirection(LAYOUT_DIRECTION_LTR);
        LinearLayout header=new LinearLayout(c);header.setGravity(Gravity.CENTER_VERTICAL);
        header.setBackgroundColor(0xff665747);addView(header,new LayoutParams(-1,dp(34)));
        Button back=button("‹");back.setContentDescription(text("cvs_menu_back"));
        header.addView(back,new LayoutParams(dp(42),-1));back.setOnClickListener(v->close.run());
        TextView title=label(text(shop?"fvs_faction_shop":"fvs_faction_home"),16,0xfff0e5cd);
        title.setTypeface(Typeface.DEFAULT_BOLD);header.addView(title,new LayoutParams(0,-1,1));
        balance=new Balance(c);header.addView(balance,new LayoutParams(dp(94),-1));
        stage=new LinearLayout(c);stage.setGravity(Gravity.CENTER_VERTICAL);stage.setPadding(dp(10),dp(3),dp(12),dp(3));
        addView(stage,new LayoutParams(-1,0,1));
        LinearLayout mentor=new LinearLayout(c);mentor.setOrientation(VERTICAL);mentor.setGravity(Gravity.CENTER);
        stage.addView(mentor,new LayoutParams(0,-1,.88f));
        guide=new CvsGuideView(c,freedom?CvsCampaign.CHATS:CvsCampaign.BOTS,true);
        mentor.addView(guide,new LayoutParams(-1,0,1));
        TextView name=label(text(freedom?"cvs_guide_pasha":"cvs_guide_rkz"),12,0xff4b5148);
        mentor.addView(name,new LayoutParams(-1,dp(32)));
        guide.setContentDescription(text(shop?"fvs_room_shop_intro":"fvs_room_home_intro"));
        guide.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        for(int i=0;i<2;i++){
            final FvsUnit.Role role=i==0?FvsUnit.Role.DEFENSE:FvsUnit.Role.ATTACK;
            LinearLayout stand=new LinearLayout(c);stand.setOrientation(VERTICAL);stand.setGravity(Gravity.CENTER);
            LayoutParams lp=new LayoutParams(0,-1,1);lp.leftMargin=dp(8);stage.addView(stand,lp);
            ObjectView object=new ObjectView(c,false);objects[i]=object;
            object.role=role;object.level=level(role);
            object.setContentDescription(text(itemKey(role)));object.setFocusable(true);
            object.setOnClickListener(v->select(role));stand.addView(object,new LayoutParams(-1,0,1));
            TextView titleView=label(text(itemKey(role)),13,0xff413c32);titleView.setTypeface(Typeface.DEFAULT_BOLD);
            FvsUi.fit(titleView,9,13,2);stand.addView(titleView,new LayoutParams(-1,dp(32)));
        }
        panel=new LinearLayout(c);panel.setGravity(Gravity.CENTER_VERTICAL);
        panel.setPadding(dp(8),dp(5),dp(8),dp(5));panel.setBackground(surface(0xffe6d9bb,10));
        addView(panel,new LayoutParams(-1,dp(105)));panel.setVisibility(GONE);
        preview=new ObjectView(c,true);panel.addView(preview,new LayoutParams(0,-1,1));
        LinearLayout explanation=new LinearLayout(c);explanation.setOrientation(VERTICAL);explanation.setGravity(Gravity.CENTER);
        panel.addView(explanation,new LayoutParams(0,-1,2.1f));
        details=label("",13,0xff473e32);FvsUi.fit(details,9,13,3);
        explanation.addView(details,new LayoutParams(-1,0,.8f));
        panelSpeech=label("",11,0xff5d5140);FvsUi.fit(panelSpeech,8,11,4);
        explanation.addView(panelSpeech,new LayoutParams(-1,0,1.2f));
        LinearLayout actions=new LinearLayout(c);actions.setOrientation(VERTICAL);actions.setGravity(Gravity.CENTER);
        panel.addView(actions,new LayoutParams(0,-1,.9f));
        purchase=button("");actions.addView(purchase,new LayoutParams(-1,dp(42)));
        purchase.setOnClickListener(v->buy());
        Button cancel=button(text("fvs_room_close_preview"));actions.addView(cancel,new LayoutParams(-1,dp(32)));
        cancel.setOnClickListener(v->dismissPanel());
    }
    void setReady(boolean value){ready=value;}
    private String itemKey(FvsUnit.Role role){
        return "fvs_room_"+(kind==FvsRoomUpgrade.Kind.SUPPLY?"supply":"reload")+"_"+(role==FvsUnit.Role.DEFENSE?"defense":"attack");
    }
    private int level(FvsUnit.Role role){return store.upgradeLevel(currency,role,kind);}
    private GradientDrawable surface(int color,int radius){
        GradientDrawable bg=new GradientDrawable();bg.setColor(color);bg.setCornerRadius(dp(radius));return bg;
    }
    private TextView label(String value,int size,int color){
        TextView t=new TextView(getContext());t.setText(value);t.setTextColor(color);t.setTextSize(size);t.setGravity(Gravity.CENTER);
        t.setIncludeFontPadding(false);return t;
    }
    private Button button(String value){
        Button b=new Button(getContext());b.setText(value);b.setTextSize(13);FvsAlmanacArt.plaque(b,tint);
        b.setMinHeight(0);b.setMinimumHeight(0);b.setMinWidth(0);b.setMinimumWidth(0);b.setPadding(dp(3),0,dp(3),0);
        FvsUi.fit(b,9,13,2);return b;
    }
    private void select(FvsUnit.Role role){
        if(!ready)return;
        selected=role;
        ObjectView object=objects[role==FvsUnit.Role.DEFENSE?0:1];
        object.animate().cancel();object.setScaleX(.94f);object.setScaleY(.94f);
        object.animate().scaleX(1).scaleY(1).setDuration(210).start();
        if(audio!=null)audio.play(CvsSoundCue.SELECT);
        refresh();
        guide.react(CvsGuideView.Pose.EXPLAIN);
        if(panel.getVisibility()!=VISIBLE){
            panel.setVisibility(VISIBLE);panel.setTranslationY(panel.getLayoutParams().height);
            panel.animate().translationY(0).setDuration(220).start();
        }
    }
    private String effect(int current){
        if(kind==FvsRoomUpgrade.Kind.SUPPLY)return "+"+FvsRoomUpgrade.supply(current);
        return String.format(java.util.Locale.getDefault(),"−%.2f %s",.25f*current,text("fvs_room_seconds"));
    }
    private void refresh(){
        balance.invalidate();
        for(ObjectView v:objects){v.level=level(v.role);v.invalidate();}
        if(selected==null)return;
        quotedLevel=level(selected);int next=Math.min(FvsRoomUpgrade.MAX,quotedLevel+1);
        int price=FvsRoomUpgrade.price(quotedLevel);
        preview.role=selected;preview.level=next;preview.invalidate();
        details.setText(text(itemKey(selected))+"\n"+text("fvs_room_level")+" "+quotedLevel+" → "+next+"\n"+effect(quotedLevel)+" → "+effect(next));
        panelSpeech.setText(text((freedom?"cvs_guide_pasha":"cvs_guide_rkz"))+": "+text((freedom?"fvs_room_bez_":"fvs_room_zap_")+(kind==FvsRoomUpgrade.Kind.SUPPLY?"supply":"reload")));
        purchase.setEnabled(price>0&&store.balance(currency)>=price);
        purchase.setText(price==0?text("fvs_room_max"):store.balance(currency)<price?text("fvs_room_short")+" · "+price:
                text(quotedLevel==0?"fvs_room_buy":"fvs_room_upgrade")+" · "+price);
    }
    private void buy(){
        if(!ready||selected==null)return;
        if(android.os.SystemClock.uptimeMillis()<nextPurchase)return;
        nextPurchase=android.os.SystemClock.uptimeMillis()+350;
        boolean ok=store.upgrade(currency,selected,kind,quotedLevel);
        if(audio!=null)audio.play(ok?CvsSoundCue.PLACE:CvsSoundCue.REJECT);
        refresh();if(ok){changed.run();guide.react(CvsGuideView.Pose.HAPPY);}
        else guide.react(CvsGuideView.Pose.SERIOUS);
    }
    boolean dismissPanel(){
        if(selected==null)return false;
        selected=null;panel.animate().cancel();panel.setTranslationY(0);panel.setVisibility(GONE);
        guide.setPose(CvsGuideView.Pose.CALM);
        for(ObjectView v:objects)v.invalidate();
        return true;
    }
    @Override protected void onMeasure(int ws,int hs){
        int height=MeasureSpec.getSize(hs)-getPaddingTop()-getPaddingBottom();
        panel.getLayoutParams().height=Math.min(dp(112),Math.max(dp(80),height*36/100));
        super.onMeasure(ws,hs);
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);int w=getWidth(),h=getHeight();if(w<=0||h<=0)return;
        p.setColor(wall);c.drawRect(0,0,w,h,p);
        if(stage.getHeight()<=0)return;
        // Room architecture follows the measured stage, including when the
        // bottom preview opens. The hero and object feet share its ground.
        int n=c.save();c.translate(0,stage.getTop());c.scale(w/1000f,stage.getHeight()/500f);
        c.clipRect(0,0,1000,500);
        p.setColor(wall);c.drawRect(0,0,1000,500,p);
        poly(c,wood,0,0,155,70,155,260,0,345);
        poly(c,wood,1000,0,845,70,845,260,1000,345);
        poly(c,freedom?0xffc7b89a:0xff9fafa9,0,345,155,260,845,260,1000,345,1000,500,0,500);
        p.setColor(wood);c.drawRect(155,248,845,260,p);
        int floor=c.save();
        path.rewind();path.moveTo(0,345);path.lineTo(155,260);path.lineTo(845,260);
        path.lineTo(1000,345);path.lineTo(1000,500);path.lineTo(0,500);path.close();c.clipPath(path);
        p.setStrokeWidth(1.6f);p.setColor(0x44796c57);
        for(int i=0;i<8;i++)c.drawLine(155+i*98,260,-80+i*165,500,p);
        for(int i=1;i<5;i++){float y=260+i*i*12;c.drawLine(0,y,1000,y,p);}
        c.restoreToCount(floor);
        // Back wall fixtures use the same material language as the exterior.
        p.setColor(0xff697e76);c.drawRoundRect(180,103,325,195,5,5,p);
        p.setColor(0xffa4beb7);c.drawRect(187,110,318,188,p);
        p.setColor(0xff697e76);c.drawRect(250,110,255,188,p);
        if(kind==FvsRoomUpgrade.Kind.RELOAD){
            // Workshop's fixed wall rack with tools and cable hooks.
            p.setColor(freedom?0xffa39173:0xff899d9a);c.drawRoundRect(430,105,814,205,5,5,p);
            p.setColor(0xff6d786c);c.drawRect(439,194,805,202,p);
            for(int i=0;i<5;i++){float x=462+i*72;p.setColor(0xff62746e);c.drawCircle(x,126,4,p);c.drawRoundRect(x-4,130,x+4,169,3,3,p);c.drawCircle(x,171,8,p);}
        }else{
            // Home's shelves and storage cubbies are attached to the wall.
            p.setColor(0xff776a55);c.drawRect(435,171,804,181,p);c.drawRect(446,181,455,197,p);c.drawRect(784,181,793,197,p);
            for(int i=0;i<4;i++){float x=461+i*77;p.setColor(freedom?0xffb6a17d:0xff8c9f96);c.drawRoundRect(x,128+(i%2)*8,x+54,171,3,3,p);p.setColor(0xff6a776a);c.drawRoundRect(x+17,143,x+37,149,2,2,p);}
        }
        c.restoreToCount(n);
    }
    private void poly(Canvas c,int color,float... xy){
        path.rewind();path.moveTo(xy[0],xy[1]);for(int i=2;i<xy.length;i+=2)path.lineTo(xy[i],xy[i+1]);
        path.close();p.setColor(color);c.drawPath(path,p);
    }
    private final class Balance extends View{
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);private final Path q=new Path();
        Balance(Context c){super(c);}
        @Override protected void onDraw(Canvas c){
            FvsCurrencyArt.draw(c,paint,q,currency,dp(15),getHeight()*.5f,dp(9),1);
            paint.setTypeface(Typeface.DEFAULT_BOLD);paint.setTextAlign(Paint.Align.LEFT);paint.setColor(0xfff0e5cd);paint.setTextSize(dp(14));
            c.drawText(Integer.toString(store.balance(currency)),dp(29),getHeight()*.5f-(paint.ascent()+paint.descent())*.5f,paint);
        }
    }
    private final class ObjectView extends View{
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path q=new Path();
        private final boolean demo;
        FvsUnit.Role role=FvsUnit.Role.DEFENSE;
        int level;
        ObjectView(Context c,boolean demo){super(c);this.demo=demo;}
        private void box(Canvas c,float l,float t,float r,float b,float radius,int color){
            paint.setColor(color);c.drawRoundRect(l,t,r,b,radius,radius,paint);
        }
        private void oval(Canvas c,float l,float t,float r,float b,int color){paint.setColor(color);c.drawOval(l,t,r,b,paint);}
        private void glyph(Canvas c,float x,float y,float size){
            paint.setColor(role==FvsUnit.Role.DEFENSE?0xffe5cb7d:0xff91d6bb);
            if(role==FvsUnit.Role.DEFENSE){
                q.rewind();for(int i=0;i<10;i++){
                    double a=i*Math.PI/5-Math.PI/2;float r=i%2==0?size:size*.44f;
                    float xx=x+(float)Math.cos(a)*r,yy=y+(float)Math.sin(a)*r;
                    if(i==0)q.moveTo(xx,yy);else q.lineTo(xx,yy);
                }q.close();c.drawPath(q,paint);
            }else{
                paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(2.5f);paint.setStrokeCap(Paint.Cap.ROUND);
                for(int i=1;i<=3;i++)c.drawArc(x-i*size/3,y-i*size/3,x+i*size/3,y+i*size/3,218,104,false,paint);
                paint.setStyle(Paint.Style.FILL);c.drawCircle(x,y,2,paint);
            }
        }
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);float scale=Math.min(getWidth()/180f,getHeight()/150f);if(scale<=0)return;
            int n=c.save();c.translate((getWidth()-180*scale)*.5f,getHeight()-150*scale);c.scale(scale,scale);
            float time=(android.os.SystemClock.uptimeMillis()%120000L)/1000f;
            float pulse=.5f+.5f*(float)Math.sin(time*3);
            // The object's selection ring sits on its footprint, not its silhouette.
            if(!demo&&selected==role)oval(c,10,120,170,149,0x8069b18a);
            else oval(c,18,125,162,148,0x385d574a);
            int base=freedom?0xff78654c:0xff576e71;
            box(c,25,112,155,140,4,base);box(c,20,106,160,119,4,wood);
            if(kind==FvsRoomUpgrade.Kind.SUPPLY){
                box(c,37,44,143,109,7,base);box(c,42,49,138,104,4,freedom?0xffa18d67:0xff8fa5a0);
                box(c,40,44,140,56,4,tint);
                for(int i=0;i<4;i++){box(c,49+i*24,62,69+i*24,91,3,0xff475950);
                    if(i<level+1)glyph(c,59+i*24,77,8);}
                if(demo){float f=time%1.6f/1.6f;glyph(c,90,44-24*f,10);}
            }else{
                box(c,47,45,133,109,7,base);box(c,52,50,128,100,4,0xff415751);
                float cycle=FvsRoomUpgrade.reload(3.5f,level);
                float f=(time%cycle)/cycle;
                box(c,60,78,120,87,3,0xff718278);
                box(c,60,78,60+60*f,87,3,0xffa7d5a5);
                glyph(c,90,63,12);
                box(c,72,29,108,43,3,wood);oval(c,86,33,94,41,0xffbfd69f);
            }
            for(int i=0;i<3;i++)oval(c,64+i*22,121,74+i*22,131,i<level?0xffb5d899:0xff514f47);
            paint.setTypeface(Typeface.DEFAULT_BOLD);paint.setTextAlign(Paint.Align.CENTER);paint.setTextSize(12);
            paint.setColor(0xffeee0c2);c.drawText(Integer.toString(level)+"/"+FvsRoomUpgrade.MAX,90,104,paint);
            if(!demo&&level<FvsRoomUpgrade.MAX){paint.setColor((Math.round(130+100*pulse)<<24)|0x00d7e5a9);c.drawCircle(145,38,5,paint);}
            c.restoreToCount(n);
            if(isAttachedToWindow()&&isShown()&&getWindowVisibility()==VISIBLE&&hasWindowFocus())postInvalidateDelayed(demo?33:100);
        }
        @Override public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);if(focus)invalidate();}
        @Override protected void onVisibilityChanged(View v,int visibility){super.onVisibilityChanged(v,visibility);if(visibility==VISIBLE)invalidate();}
    }
}
