package org.telegram.ui.minigames;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Game-styled modal, preserving normal Android focus, back and accessibility. */
final class CvsGameDialog {
    private CvsGameDialog(){}
    private static int dp(Activity a,float n){return CvsGameUi.dp(a,n);}
    private static TextView label(Activity a,String value,int size,int tint){
        TextView v=new TextView(a);v.setText(value);v.setTextSize(size);v.setTextColor(tint);
        v.setGravity(Gravity.CENTER);return v;
    }
    static void show(Activity a,String title,String message,int page,int total,int accent,boolean cancelable,
                     String primary,Runnable onPrimary,String secondary,Runnable onSecondary,
                     String tertiary,Runnable onTertiary){
        if(a.isFinishing()||a.isDestroyed())return;
        Dialog d=new Dialog(a);d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        d.setCancelable(cancelable);d.setCanceledOnTouchOutside(cancelable);
        Window w=d.getWindow();
        if(w==null)return;
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        if((a.getWindow().getAttributes().flags&WindowManager.LayoutParams.FLAG_SECURE)!=0)
            w.addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        w.setDimAmount(.65f);
        LinearLayout shell=new LinearLayout(a);shell.setOrientation(LinearLayout.VERTICAL);
        shell.setPadding(dp(a,16),dp(a,18),dp(a,16),dp(a,14));
        shell.setBackground(CvsGameUi.shape(a,0xff192328,0xff3c5156,20));
        TextView heading=label(a,title,20,accent);
        heading.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        shell.addView(heading,new LinearLayout.LayoutParams(-1,-2));
        if(total>1){
            LinearLayout dots=new LinearLayout(a);dots.setGravity(Gravity.CENTER);
            for(int i=1;i<=total;i++){
                android.view.View dot=new android.view.View(a);
                dot.setBackground(CvsGameUi.shape(a,i==page?accent:0xff3a4b50,i==page?accent:0xff3a4b50,3));
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(a,i==page?16:6),dp(a,6));
                lp.setMargins(dp(a,3),0,dp(a,3),0);dots.addView(dot,lp);
            }
            dots.setContentDescription(page+" / "+total);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(a,22));shell.addView(dots,lp);
        }
        if(message!=null&&!message.isEmpty()){
            ScrollView scroll=new ScrollView(a);scroll.setFillViewport(false);
            TextView body=label(a,message,16,0xffdce9e9);
            body.setLineSpacing(dp(a,3),1f);body.setPadding(dp(a,4),dp(a,10),dp(a,4),dp(a,14));
            scroll.addView(body,new ScrollView.LayoutParams(-1,-2));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2,1);
            shell.addView(scroll,lp);
        }
        action(a,d,shell,primary,onPrimary,true);
        action(a,d,shell,secondary,onSecondary,false);
        action(a,d,shell,tertiary,onTertiary,false);
        d.setContentView(shell);d.show();
        int width=Math.min(dp(a,440),Math.max(dp(a,220),a.getResources().getDisplayMetrics().widthPixels-dp(a,32)));
        w.setLayout(width,WindowManager.LayoutParams.WRAP_CONTENT);
        w.setGravity(Gravity.CENTER);
    }
    private static void action(Activity a,Dialog d,LinearLayout shell,String title,Runnable run,boolean primary){
        if(title==null||title.isEmpty())return;
        Button b=new Button(a);CvsHudButton.styleText(b);b.setText(title);b.setTextSize(15);
        b.setMinHeight(dp(a,48));b.setMinimumHeight(dp(a,48));
        if(primary)b.setBackground(CvsGameUi.surface(a,0xff2e4943,0xff527b6b,12,true));
        b.setOnClickListener(v->{if(!d.isShowing())return;d.dismiss();if(run!=null&&!a.isFinishing()&&!a.isDestroyed())run.run();});
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(a,6);shell.addView(b,lp);
    }
}
