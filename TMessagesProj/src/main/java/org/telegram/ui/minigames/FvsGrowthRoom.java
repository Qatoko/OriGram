package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.view.View;
import android.view.ViewGroup;
import org.telegram.messenger.OriGramSettingsStrings;

/** The shared growth room is a preview until combat hooks and campaign rewards exist. */
final class FvsGrowthRoom extends ViewGroup {
    private static final float[][] NODES={{.30f,.27f},{.16f,.44f},{.44f,.44f},{.30f,.65f}};
    private static final String[] IDS={"last","patience","diversity","recycle"};
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path q=new Path();
    private final Button[] buds=new Button[IDS.length];
    private final Button exit;
    private final TextView balance,title,description,notice;
    private final ScrollView book;
    private final FvsWalletStore wallet;
    private int selected;
    private static String text(String key){return OriGramSettingsStrings.ogText(key);}
    private int dp(float v){return CvsGameUi.dp(getContext(),v);}
    FvsGrowthRoom(Context c,FvsWalletStore wallet,Runnable back){
        super(c);this.wallet=wallet;setWillNotDraw(false);setClipChildren(true);
        exit=button("↑  "+text("fvs_world_courtyard"));exit.setOnClickListener(v->back.run());addView(exit,new LayoutParams(0,0));
        balance=label("",15,FvsAlmanacArt.PAPER);addView(balance,new LayoutParams(0,0));
        for(int i=0;i<buds.length;i++){
            final int index=i;
            buds[i]=button(text("fvs_growth_"+IDS[i]));
            buds[i].setOnClickListener(v->choose(index));
            addView(buds[i],new LayoutParams(0,0));
        }
        book=new ScrollView(c);book.setFillViewport(true);FvsAlmanacArt.book(book);
        LinearLayout page=new LinearLayout(c);page.setOrientation(LinearLayout.VERTICAL);
        page.setGravity(Gravity.CENTER_HORIZONTAL);page.setPadding(dp(13),dp(10),dp(13),dp(10));
        book.addView(page,new ScrollView.LayoutParams(-1,-2));addView(book,new LayoutParams(0,0));
        title=label("",16,FvsAlmanacArt.INK);page.addView(title,new LinearLayout.LayoutParams(-1,-2));
        description=label("",13,FvsAlmanacArt.INK);page.addView(description,new LinearLayout.LayoutParams(-1,-2));
        notice=label(text("fvs_growth_preview"),11,FvsAlmanacArt.MUTED_INK);page.addView(notice,new LinearLayout.LayoutParams(-1,-2));
        choose(0);refresh();
    }
    private Button button(String text){
        Button b=new Button(getContext());b.setText(text);b.setTextSize(12);FvsAlmanacArt.plaque(b,0xff98c399);return b;
    }
    private TextView label(String value,int sp,int tint){
        TextView t=new TextView(getContext());t.setText(value);t.setTextColor(tint);t.setTextSize(sp);t.setGravity(Gravity.CENTER);
        t.setIncludeFontPadding(false);t.setPadding(0,dp(4),0,dp(4));return t;
    }
    private void choose(int index){
        selected=index;for(int i=0;i<buds.length;i++)buds[i].setSelected(i==index);
        title.setText(text("fvs_growth_"+IDS[index]));
        description.setText(text("fvs_growth_"+IDS[index]+"_desc"));book.scrollTo(0,0);invalidate();
    }
    void useWorldBalance(){balance.setVisibility(INVISIBLE);}
    private void refresh(){balance.setText(text("fvs_growth_seeds")+": "+wallet.earnedSeeds());}
    @Override protected void onVisibilityChanged(View v,int visibility){super.onVisibilityChanged(v,visibility);if(balance!=null&&visibility==VISIBLE)refresh();}
    private void measure(View v,int w,int h){v.measure(MeasureSpec.makeMeasureSpec(Math.max(1,w),MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(Math.max(1,h),MeasureSpec.EXACTLY));}
    @Override protected void onMeasure(int ws,int hs){
        int w=MeasureSpec.getSize(ws),h=MeasureSpec.getSize(hs);setMeasuredDimension(w,h);
        measure(exit,(int)(w*.19f),Math.min(dp(42),(int)(h*.15f)));
        measure(balance,(int)(w*.34f),Math.min(dp(38),(int)(h*.13f)));
        for(Button bud:buds)measure(bud,(int)(w*.19f),Math.min(dp(45),(int)(h*.17f)));
        measure(book,(int)(w*.36f),(int)(h*.72f));
    }
    private void place(View v,float x,float y){int w=v.getMeasuredWidth(),h=v.getMeasuredHeight();int l=Math.round(getWidth()*x-w*.5f),t=Math.round(getHeight()*y-h*.5f);v.layout(l,t,l+w,t+h);}
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
        place(exit,.12f,.09f);place(balance,.75f,.09f);
        for(int i=0;i<buds.length;i++)place(buds[i],NODES[i][0],NODES[i][1]);
        place(book,.78f,.55f);
    }
    private void branch(Canvas c,float x,float y,float a,float b,float width,int color){
        p.setColor(color);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(width);p.setStrokeCap(Paint.Cap.ROUND);
        q.rewind();q.moveTo(x,y);q.cubicTo(x,y-(y-b)*.7f,a,y-(y-b)*.55f,a,b);c.drawPath(q,p);p.setStyle(Paint.Style.FILL);
    }
    @Override protected void onDraw(Canvas c){
        float w=getWidth(),h=getHeight();if(w<=0||h<=0)return;
        int n=c.save();c.scale(w/1000f,h/500f);
        // Organic trunk and roots. The controls are native children placed on its branches.
        p.setColor(0xff304d38);c.drawOval(76,71,520,340,p);
        p.setColor(0xff426249);c.drawOval(102,88,498,315,p);
        p.setColor(0xff527b53);c.drawOval(146,92,458,284,p);
        p.setColor(0xff6a9364);c.drawOval(210,81,393,239,p);
        p.setColor(0xff766044);
        q.rewind();q.moveTo(251,424);q.cubicTo(289,377,266,244,286,155);q.lineTo(316,155);
        q.cubicTo(322,258,307,374,349,424);q.close();c.drawPath(q,p);
        for(int i=0;i<NODES.length;i++){
            float x=NODES[i][0]*1000,y=NODES[i][1]*500;
            branch(c,300,386,x,y,17,0xff6d573e);
            branch(c,300,386,x,y,5,0xffa28454);
            p.setColor(i==selected?0xffb8d993:0xff8ca772);c.drawCircle(x,y,28,p);
        }
        for(int i=0;i<5;i++){
            float x=132+i*84;
            branch(c,300,416,x,462,12,0xff6b543c);
            branch(c,300,416,x,462,3,0xff8d9f63);
        }
        c.restoreToCount(n);
    }
}
