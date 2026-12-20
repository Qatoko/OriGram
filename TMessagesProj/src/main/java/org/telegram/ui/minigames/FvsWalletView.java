package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.telegram.messenger.OriGramSettingsStrings;

/** One readable balance or earned-reward label, with a faction-specific vector icon. */
final class FvsWalletView extends LinearLayout {
    FvsWalletView(Context c,FvsCurrency currency,String value){
        super(c);setGravity(Gravity.CENTER);setOrientation(HORIZONTAL);
        String title=OriGramSettingsStrings.ogText(currency.title);
        View icon=new View(c){
            private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Path q=new Path();
            @Override protected void onDraw(Canvas canvas){FvsCurrencyArt.draw(canvas,p,q,currency,getWidth()*.5f,getHeight()*.5f,Math.min(getWidth(),getHeight())*.40f,1);}
        };
        icon.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(icon,new LayoutParams(CvsGameUi.dp(c,21),CvsGameUi.dp(c,21)));
        TextView label=new TextView(c);label.setText(value);label.setTextColor(currency.tint);
        label.setGravity(Gravity.CENTER_VERTICAL);label.setIncludeFontPadding(false);label.setTextSize(13);FvsUi.fit(label,9,13,1);
        label.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(label,new LayoutParams(-2,-1));
        setContentDescription(title+" · "+value);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }
}
