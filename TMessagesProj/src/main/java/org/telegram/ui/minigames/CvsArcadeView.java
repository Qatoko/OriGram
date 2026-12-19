package org.telegram.ui.minigames;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import org.telegram.messenger.OriGramSettingsStrings;

/** Puzzle boards. No timers, frame callbacks, peer identities or external I/O. */
final class CvsArcadeView extends LinearLayout {
    interface Result {void finish(boolean won);}
    private static String text(String key){return OriGramSettingsStrings.ogText(key);}
    private int dp(int n){return CvsGameUi.dp(getContext(),n);}
    private final LinearLayout body;
    private final TextView status;
    private final Button[] cells=new Button[25];
    private final Result result;
    private final CvsPackets puzzle;
    private final Runnable click;
    CvsArcadeView(Context c,String title,CvsPackets puzzle,Runnable back,Runnable click,Result result){
        super(c);this.puzzle=puzzle;this.result=result;this.click=click;
        setOrientation(VERTICAL);setPadding(dp(12),dp(6),dp(12),dp(6));
        LinearLayout header=row(this);
        CvsHudButton exit=new CvsHudButton(c,CvsHudButton.Icon.BACK);
        exit.setContentDescription(text("cvs_menu_back"));exit.setOnClickListener(v->back.run());
        header.addView(exit,new LayoutParams(dp(46),dp(48)));
        header.addView(label(title,18),new LayoutParams(0,-2,1));
        header.addView(new View(c),new LayoutParams(dp(46),1));
        status=label("",15);addView(status,new LayoutParams(-1,-2));
        ScrollView scroll=new ScrollView(c);
        addView(scroll,new LayoutParams(-1,0,1));
        body=new LinearLayout(c);body.setOrientation(VERTICAL);
        scroll.addView(body,new ScrollView.LayoutParams(-1,-2));
        buildPuzzle();
    }
    private LinearLayout row(LinearLayout parent){
        LinearLayout line=new LinearLayout(getContext());line.setGravity(Gravity.CENTER);
        line.setLayoutDirection(LAYOUT_DIRECTION_LTR);parent.addView(line,new LayoutParams(-1,-2));
        return line;
    }
    private TextView label(String value,int sp){
        TextView v=new TextView(getContext());v.setGravity(Gravity.CENTER);
        v.setTextColor(0xffc7dad9);v.setTextSize(sp);v.setText(value);
        v.setPadding(0,dp(6),0,dp(6));return v;
    }
    private Button key(LinearLayout row,String value,Runnable run){
        Button b=new Button(getContext());CvsHudButton.styleText(b);
        b.setMinWidth(0);b.setMinimumWidth(0);b.setPadding(dp(2),dp(4),dp(2),dp(4));
        b.setText(value);b.setTextSize(14);
        if(run!=null)b.setOnClickListener(v->{if(isEnabled()){click.run();run.run();}});else b.setClickable(false);
        LayoutParams lp=new LayoutParams(0,-2,1);lp.setMargins(dp(2),dp(2),dp(2),dp(2));row.addView(b,lp);
        return b;
    }
    private void buildPuzzle(){
        for(int r=0;r<5;r++){
            LinearLayout line=row(body);
            for(int j=0;j<5;j++){
                int k=r*5+j;
                cells[k]=key(line,"",()->{
                    if(puzzle.ended())return;
                    puzzle.tap(k);refreshPuzzle();
                    if(puzzle.ended())result.finish(puzzle.remaining==0);
                });
            }
        }
        body.addView(label(text(puzzle.switches?"pvs_switch_hint":"pvs_packets_hint"),15));
        refreshPuzzle();
    }
    private void refreshPuzzle(){
        status.setText(text(puzzle.switches?"pvs_moves":"pvs_lives")+" "+(puzzle.switches?puzzle.moves:puzzle.lives)
                +"    "+text("pvs_remaining")+" "+puzzle.remaining);
        for(int i=0;i<25;i++){
            Button b=cells[i];boolean on=puzzle.cells[i];
            b.setText(puzzle.switches?(on?"●":"○"):!puzzle.open[i]?"?":on?"×":Integer.toString(puzzle.nearby(i)));
            b.setTextColor(puzzle.switches?(on?0xffffcf76:0xff8a9b9d):!puzzle.open[i]?0xffd7edef:on?0xffff9588:0xff80cbb2);
            b.setAlpha(puzzle.switches||!puzzle.open[i]||on?1:.72f);
        }
    }
}
