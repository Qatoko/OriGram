package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import org.telegram.messenger.OriGramSettingsStrings;

/** Screen-space tabs, deliberately independent of the scenery and camera. */
final class FvsWorldChrome extends ViewGroup {
    private final TextView settings,library,wallet;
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
        wallet=tab("",0xff665747,12);
        wallet.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        addView(settings);addView(library);addView(wallet);
    }
    private TextView tab(String title,int color,int sp){
        TextView v=new TextView(getContext());
        v.setText(title);v.setTextColor(0xfff0e5cd);v.setTextSize(sp);
        v.setGravity(Gravity.CENTER);v.setIncludeFontPadding(false);
        v.setSingleLine(true);v.setPadding(dp(6),0,dp(6),0);
        v.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        GradientDrawable bg=new GradientDrawable();bg.setColor(color);
        float r=dp(9);bg.setCornerRadii(new float[]{0,0,0,0,r,r,r,r});
        v.setBackground(bg);return v;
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
        wallet.setText(value);wallet.setContentDescription(value);requestLayout();
    }
    @Override protected void onMeasure(int ws,int hs){
        int w=MeasureSpec.getSize(ws),h=MeasureSpec.getSize(hs);
        setMeasuredDimension(w,h);
        int safe=Math.max(1,w-left-right);
        int height=dp(34),edge=dp(5);
        int sw=Math.min(dp(46),safe/5),bw=Math.min(dp(148),safe/3);
        int cw=Math.min(dp(188),Math.max(1,(safe-bw)/2-edge*2));
        float base=android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP,12,getResources().getDisplayMetrics());
        float needed=wallet.getPaint().measureText(wallet.getText().toString())*base/Math.max(1,wallet.getTextSize());
        float available=Math.max(1,cw-wallet.getPaddingLeft()-wallet.getPaddingRight());
        float size=needed>available?Math.max(8,12*available/needed):12;
        float px=android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP,size,getResources().getDisplayMetrics());
        if(Math.abs(wallet.getTextSize()-px)>.1f)wallet.setTextSize(size);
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
}
