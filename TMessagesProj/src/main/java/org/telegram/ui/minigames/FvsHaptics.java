package org.telegram.ui.minigames;

import android.os.Build;
import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.View;

/** Player actions only. The platform controls availability and the user's haptic preference. */
final class FvsHaptics {
    enum Kind { SELECT, ACCEPT, REJECT, COLLECT }
    private long last=-1000;
    void play(View view,Kind kind){
        if(!view.isShown()||!view.hasWindowFocus()||!view.isHapticFeedbackEnabled())return;
        long now=SystemClock.uptimeMillis();
        if(now-last<(kind==Kind.COLLECT?100:45))return;
        int feedback;
        switch(kind){
            case ACCEPT:feedback=Build.VERSION.SDK_INT>=30?HapticFeedbackConstants.CONFIRM:HapticFeedbackConstants.VIRTUAL_KEY;break;
            case REJECT:feedback=Build.VERSION.SDK_INT>=30?HapticFeedbackConstants.REJECT:HapticFeedbackConstants.VIRTUAL_KEY;break;
            case COLLECT:case SELECT:default:feedback=Build.VERSION.SDK_INT>=21?HapticFeedbackConstants.CLOCK_TICK:HapticFeedbackConstants.VIRTUAL_KEY;break;
        }
        if(view.performHapticFeedback(feedback))last=now;
    }
}
