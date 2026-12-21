package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import org.telegram.messenger.OriGramSettingsStrings;

/** Screen-space tabs, deliberately independent of the scenery and camera. */
final class FvsWorldChrome extends ViewGroup {
    private final TextView settings,library;
    private final WalletTab wallet;
    private final FvsWalletStore store;
    private FvsWorldCamera.Zone zone;
    private int left,top,right;
    private int keys=-1,eyes=-1,seeds=-1;
    private static String text(String key){return OriGramSettingsStrings.ogText(key);}
    private int dp(float v){return CvsGameUi.dp(getContext(),v);}
    FvsWorldChrome(Context c,FvsWalletStore store,Runnable openSettings,Runnable openLibrary){
        super(c);this.store=store;setClipChildren(true);
        settings=tab("⚙",0xff665747,22);
        settings.setContentDescription(text("fvs_world_settings"));
        settings.setOnClickListener(v->openSettings.run());
        library=tab(text("fvs_world_almanac"),0xff506e6b,14);
        library.setOnClickListener(v->openLibrary.run());
        wallet=new WalletTab(c);wallet.setBackground(tabBackground(0xff665747));
        wallet.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        addView(settings);addView(library);addView(wallet);
    }
    private TextView tab(String title,int color,int sp){
        TextView v=new TextView(getContext());
        v.setText(title);v.setTextColor(0xfff0e5cd);v.setTextSize(sp);
        v.setGravity(Gravity.CENTER);v.setIncludeFontPadding(false);
        v.setSingleLine(true);v.setPadding(dp(6),0,dp(6),0);
        v.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        v.setBackground(tabBackground(color));return v;
    }
    private GradientDrawable tabBackground(int color){
        GradientDrawable bg=new GradientDrawable();bg.setColor(color);
        float r=dp(9);bg.setCornerRadii(new float[]{0,0,0,0,r,r,r,r});return bg;
    }
    void setInsets(int l,int t,int r){
        if(left==l&&top==t&&right==r)return;left=l;top=t;right=r;requestLayout();
    }
    int contentTop(){return top+dp(36);}
    void update(FvsWorldCamera.Zone current){
        int k=store.balance(FvsCurrency.KEYS),e=store.balance(FvsCurrency.EYES),s=store.earnedSeeds();
        if(zone==current&&k==keys&&e==eyes&&s==seeds)return;
        zone=current;keys=k;eyes=e;seeds=s;
        library.setVisibility(zone==FvsWorldCamera.Zone.ALMANAC||zone==FvsWorldCamera.Zone.ROOTS?INVISIBLE:VISIBLE);
        String value;
        switch(zone){
            case FREEDOM:value=text("pvs_keys")+" "+keys;break;
            case SAFETY:value=text("pvs_eyes")+" "+eyes;break;
            case ROOTS:value=text("fvs_growth_seeds")+" "+seeds;break;
            default:value=text("pvs_keys")+" "+keys+"  ·  "+text("pvs_eyes")+" "+eyes;break;
        }
        wallet.update(current,k,e,s);wallet.setContentDescription(value);requestLayout();
    }
    @Override protected void onMeasure(int ws,int hs){
        int w=MeasureSpec.getSize(ws),h=MeasureSpec.getSize(hs);
        setMeasuredDimension(w,h);
        int safe=Math.max(1,w-left-right);
        int height=dp(34),edge=dp(5);
        int sw=Math.min(dp(46),safe/5),bw=Math.min(dp(148),safe/3);
        int available=Math.max(1,(safe-bw)/2-edge*2);
        int cw=Math.min(available,wallet.preferredWidth());
        measure(settings,sw,height);measure(library,bw,height);measure(wallet,cw,height);
    }
    private void measure(View v,int w,int h){
        v.measure(MeasureSpec.makeMeasureSpec(Math.max(1,w),MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(h,MeasureSpec.EXACTLY));
    }
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
        int safe=getWidth()-left-right,edge=dp(5);
        place(settings,left+edge);place(library,left+(safe-library.getMeasuredWidth())/2);
        place(wallet,getWidth()-right-edge-wallet.getMeasuredWidth());
    }
    private void place(View v,int x){v.layout(x,top,x+v.getMeasuredWidth(),top+v.getMeasuredHeight());}

    /** Reuse exactly the loot symbols used in battle, not emoji or labels.
     * Text names stay in the accessibility description. */
    private final class WalletTab extends View {
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path q=new Path();
        private final String[] numbers={"0","0"};
        private final FvsCurrency[] currencies={FvsCurrency.KEYS,FvsCurrency.EYES};
        private int count=2;
        WalletTab(Context c){super(c);}
        void update(FvsWorldCamera.Zone current,int keys,int eyes,int seeds){
            count=current==FvsWorldCamera.Zone.CENTER||current==FvsWorldCamera.Zone.ALMANAC?2:1;
            currencies[0]=current==FvsWorldCamera.Zone.ROOTS?null:
                    current==FvsWorldCamera.Zone.SAFETY?FvsCurrency.EYES:FvsCurrency.KEYS;
            numbers[0]=Integer.toString(current==FvsWorldCamera.Zone.ROOTS?seeds:
                    current==FvsWorldCamera.Zone.SAFETY?eyes:keys);
            currencies[1]=FvsCurrency.EYES;numbers[1]=Integer.toString(eyes);
            invalidate();
        }
        private void textStyle(){
            p.setStyle(Paint.Style.FILL);p.setColor(0xfff0e5cd);
            p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextAlign(Paint.Align.LEFT);
            p.setTextSize(15);
        }
        private float itemWidth(int i){textStyle();return 24+p.measureText(numbers[i]);}
        private float logicalWidth(){
            float width=16;for(int i=0;i<count;i++)width+=itemWidth(i);
            return width+(count-1)*12;
        }
        int preferredWidth(){return Math.max(dp(48),dp(logicalWidth()));}
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);
            float width=logicalWidth();
            float scale=Math.min(getResources().getDisplayMetrics().density,Math.min(getWidth()/width,getHeight()/30f));
            if(scale<=0)return;
            int saved=c.save();
            c.translate((getWidth()-width*scale)*.5f,getHeight()*.5f);
            c.scale(scale,scale);
            float x=8;
            for(int i=0;i<count;i++){
                if(currencies[i]==null)FvsCurrencyArt.seed(c,p,q,x+9,0,10,1);
                else FvsCurrencyArt.draw(c,p,q,currencies[i],x+9,0,10,1);
                textStyle();
                float baseline=-(p.ascent()+p.descent())*.5f;
                c.drawText(numbers[i],x+24,baseline,p);
                x+=itemWidth(i);
                if(i+1<count){
                    p.setColor(0x55f0e5cd);p.setStrokeWidth(1);
                    c.drawLine(x+6,-7,x+6,7,p);x+=12;
                }
            }
            c.restoreToCount(saved);
        }
    }
}
