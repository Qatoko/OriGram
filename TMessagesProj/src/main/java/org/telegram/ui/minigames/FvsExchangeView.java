package org.telegram.ui.minigames;

import android.content.Context;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import org.telegram.messenger.OriGramSettingsStrings;

/** In-room exchange; no separate window, keyboard or real-money transaction. */
final class FvsExchangeView extends LinearLayout {
    private final FvsWalletStore wallet;
    private final Runnable changed;
    private final TextView balance,quote,status;
    private final Button swap,confirm,minus,plus,max;
    private final SeekBar slider;
    private FvsCurrency from=FvsCurrency.KEYS;
    private int amount,limit;
    private boolean syncing;
    private static String text(String key){return OriGramSettingsStrings.ogText(key);}
    private int dp(float v){return CvsGameUi.dp(getContext(),v);}
    FvsExchangeView(Context c,FvsWalletStore wallet,Runnable changed,Runnable close){
        super(c);this.wallet=wallet;this.changed=changed;setOrientation(VERTICAL);
        setGravity(Gravity.CENTER_HORIZONTAL);setPadding(dp(2),dp(2),dp(2),dp(5));
        addView(label(text("fvs_librarian"),16),new LayoutParams(-1,-2));
        addView(label(text("fvs_exchange_line"),11),new LayoutParams(-1,-2));
        balance=label("",11);addView(balance,new LayoutParams(-1,-2));
        swap=button("");addView(swap,new LayoutParams(-1,dp(32)));
        swap.setOnClickListener(v->{from=other();reload(true);});
        quote=label("",15);addView(quote,new LayoutParams(-1,-2));
        slider=new SeekBar(c);slider.setContentDescription(text("fvs_exchange_amount"));
        addView(slider,new LayoutParams(-1,dp(32)));
        LinearLayout row=new LinearLayout(c);addView(row,new LayoutParams(-1,dp(32)));
        minus=button("−");plus=button("+");max=button(text("fvs_exchange_max"));
        row.addView(minus,new LayoutParams(0,-1,1));row.addView(max,new LayoutParams(0,-1,1.5f));row.addView(plus,new LayoutParams(0,-1,1));
        minus.setOnClickListener(v->setAmount(amount-1));plus.setOnClickListener(v->setAmount(amount+1));max.setOnClickListener(v->setAmount(limit));
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            @Override public void onStartTrackingTouch(SeekBar s){}
            @Override public void onStopTrackingTouch(SeekBar s){}
            @Override public void onProgressChanged(SeekBar s,int progress,boolean user){if(user&&!syncing)setAmount(progress);}
        });
        status=label("",11);addView(status,new LayoutParams(-1,-2));
        confirm=button(text("fvs_exchange_confirm"));addView(confirm,new LayoutParams(-1,dp(36)));
        confirm.setOnClickListener(v->{
            int a=amount;
            if(wallet.exchange(from,a)){
                reload(false);status.setText(text("fvs_exchange_done"));changed.run();
            }else{reload(false);status.setText(text("fvs_exchange_failed"));}
        });
        Button leave=button(text("cvs_menu_back"));leave.setOnClickListener(v->close.run());
        addView(leave,new LayoutParams(-1,dp(32)));
        reload(true);
    }
    private FvsCurrency other(){return from==FvsCurrency.KEYS?FvsCurrency.EYES:FvsCurrency.KEYS;}
    private String name(FvsCurrency c){return text(c.title);}
    private TextView label(String value,int sp){
        TextView t=new TextView(getContext());t.setText(value);t.setTextColor(FvsAlmanacArt.INK);
        t.setGravity(Gravity.CENTER);t.setTextSize(sp);t.setIncludeFontPadding(false);t.setPadding(0,dp(3),0,dp(3));return t;
    }
    private Button button(String value){
        Button b=new Button(getContext());b.setText(value);b.setTextSize(12);FvsAlmanacArt.plaque(b,0xffa58d64);return b;
    }
    void reload(boolean reset){
        limit=FvsExchange.maximum(wallet.balance(from),wallet.balance(other()));
        balance.setText(name(FvsCurrency.KEYS)+": "+wallet.balance(FvsCurrency.KEYS)+" · "+name(FvsCurrency.EYES)+": "+wallet.balance(FvsCurrency.EYES));
        swap.setText(name(from)+" → "+name(other())+"  ↔");
        syncing=true;slider.setMax(limit);syncing=false;
        setAmount(reset?Math.min(100,limit):Math.min(amount,limit));
    }
    private void setAmount(int value){
        amount=Math.max(0,Math.min(limit,value));
        syncing=true;slider.setProgress(amount);syncing=false;
        int result=FvsExchange.receive(amount);
        quote.setText(amount+" → "+result);
        status.setText(text("fvs_exchange_fee")+" "+FvsExchange.FEE+"% · "+(amount-result));
        slider.setEnabled(limit>0);minus.setEnabled(amount>0);plus.setEnabled(amount<limit);max.setEnabled(amount<limit);
        confirm.setEnabled(FvsExchange.valid(wallet.balance(from),wallet.balance(other()),amount));
        confirm.setAlpha(confirm.isEnabled()?1f:.5f);
    }
}
