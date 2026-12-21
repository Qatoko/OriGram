package org.telegram.ui.minigames;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import org.telegram.messenger.OriGramPvSPacks;
import org.telegram.messenger.OriGramPvSPacks.Pack;
import org.telegram.messenger.OriGramResourceManager;
import org.telegram.messenger.OriGramSettingsStrings;

/** The Fun card owns the foreground resource install, before the game Activity exists.
 * Committed packages are shared across accounts; an individual transfer uses the selected account.
 * Callbacks are scoped to this attached card and the current operation generation. */
public final class FvsResourceCard implements View.OnAttachStateChangeListener {
    private final LinearLayout card;
    private final java.util.function.Supplier<Activity> host;
    private final int account;
    private final ProgressBar progress;
    private final TextView status;
    private final Handler main=new Handler(Looper.getMainLooper());
    private OriGramResourceManager manager;
    private int generation;
    private boolean running,clearing;
    private long total,complete;
    private String failure;
    private static String text(String key,Object...args){return OriGramSettingsStrings.ogText(key,args);}
    private static double mib(long n){return n/1048576d;}
    public static void bind(LinearLayout card,java.util.function.Supplier<Activity> host,int account,int muted,int accent){
        new FvsResourceCard(card,host,account,muted,accent);
    }
    private FvsResourceCard(LinearLayout card,java.util.function.Supplier<Activity> host,int account,int muted,int accent){
        this.card=card;this.host=host;this.account=account;
        float density=card.getResources().getDisplayMetrics().density;
        progress=new ProgressBar(card.getContext(),null,android.R.attr.progressBarStyleHorizontal);
        progress.setMax(1000);progress.setProgressTintList(ColorStateList.valueOf(accent));
        LinearLayout.LayoutParams bar=new LinearLayout.LayoutParams(-1,Math.max(1,Math.round(6*density)));
        bar.topMargin=Math.round(9*density);card.addView(progress,bar);
        status=new TextView(card.getContext());status.setTextColor(muted);status.setTextSize(13);
        status.setGravity(Gravity.CENTER);status.setPadding(0,Math.round(6*density),0,0);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        card.addView(status,new LinearLayout.LayoutParams(-1,-2));
        card.setContentDescription(text("fvs_title"));
        card.setOnClickListener(v->click());
        card.setOnLongClickListener(v->{confirmClear();return true;});
        card.addOnAttachStateChangeListener(this);refresh();
    }
    private Pack[] required(){return Pack.values();} // Register future verified data packs here via the catalogue.
    private long missing(){
        long bytes=0;
        for(Pack pack:required())if(!OriGramPvSPacks.installed(card.getContext(),pack))bytes+=pack.bytes;
        return bytes;
    }
    private boolean valid(){Activity a=host.get();return card.isAttachedToWindow()&&a!=null&&!a.isFinishing()&&FvsAccount.valid(account);}
    private void refresh(){
        progress.setVisibility(running?View.VISIBLE:View.GONE);
        if(clearing){status.setText(text("fvs_card_clearing"));return;}
        if(running)return;
        long bytes=missing();
        if(failure!=null)status.setText(failure);
        else if(bytes==0)status.setText(text("fvs_card_play"));
        else status.setText(text("fvs_card_download",mib(bytes)));
    }
    private void click(){
        if(clearing||!valid())return;
        if(running){cancel();return;}
        failure=null;total=missing();complete=0;
        if(total==0){OriGramGameActivity.open(host.get(),account);return;}
        generation++;running=true;progress.setProgress(0);progress.setVisibility(View.VISIBLE);
        manager=new OriGramResourceManager(card.getContext(),account);
        next(generation);
    }
    private void next(int ticket){
        if(!running||ticket!=generation)return;
        if(!valid()){cancel();return;}
        Pack next=null;
        for(Pack p:required())if(!OriGramPvSPacks.installed(card.getContext(),p)){next=p;break;}
        if(next==null){running=false;manager=null;failure=null;refresh();return;}
        final Pack pack=next;
        final OriGramResourceManager installer=manager;
        update(0,text("fvs_card_connecting"));
        installer.startPack(pack,(detail,working)->{
            if(!running||ticket!=generation||installer!=manager)return;
            if(!valid()){cancel();return;}
            if(working){
                String phase=text(detail.startsWith("VERIFY")?"fvs_card_verifying":detail.startsWith("DOWNLOAD")?"fvs_card_transferring":"fvs_card_connecting");
                update(installer.downloadedBytes(),phase);
            }else if(OriGramPvSPacks.installed(card.getContext(),pack)){
                complete=Math.min(total,complete+pack.bytes);update(0,text("fvs_card_verifying"));
                // ResourceManager clears its current listener after reporting completion.
                // Start the next pack on the next main-loop turn, never reentrantly.
                main.post(()->next(ticket));
            }else{
                running=false;manager=null;failure=text("fvs_card_failed",detail);refresh();
            }
        });
    }
    private void update(long current,String phase){
        long done=Math.max(0,Math.min(total,complete+current));
        progress.setProgress(total==0?0:(int)(1000d*done/total));
        status.setText(text("fvs_card_progress",phase,mib(done),mib(total)));
    }
    private void cancel(){
        generation++;running=false;
        OriGramResourceManager old=manager;manager=null;
        if(old!=null)old.cancel();
        failure=null;refresh();
    }
    private void confirmClear(){
        if(clearing||!valid()||running)return;
        Activity a=host.get();if(a==null)return;
        new AlertDialog.Builder(a).setTitle(text("fvs_card_clear"))
                .setMessage(text("fvs_card_clear_confirm"))
                .setNegativeButton(android.R.string.cancel,null)
                .setPositiveButton(text("fvs_card_clear"),(d,w)->{
                    if(clearing||running||!valid())return;
                    clearing=true;failure=null;refresh();
                    android.content.Context app=card.getContext().getApplicationContext();
                    org.telegram.messenger.Utilities.globalQueue.postRunnable(()->{
                        boolean ok=false;
                        try{ok=OriGramResourceManager.clearLocalGameResources(app);}
                        catch(RuntimeException e){org.telegram.messenger.FileLog.e(e);}
                        final boolean result=ok;
                        main.post(()->{clearing=false;failure=result?null:text("fvs_card_clear_failed");refresh();});
                    });
                }).show();
    }
    @Override public void onViewAttachedToWindow(View v){failure=null;refresh();}
    @Override public void onViewDetachedFromWindow(View v){if(running)cancel();}
}
