package org.telegram.ui.minigames;

import android.graphics.Canvas;

/** Boundary to the future color PvS-Space player. All time and gameplay state
 * are owned by the battle. A renderer may decline any model it cannot render.
 * No global backend, hidden clock or simulation mutation. */
interface FvsCharacterBackend {
    boolean draw(Canvas canvas,FvsUnit unit,FvsUnit.Role role,float groundX,float groundY,
            float scale,float simulationTime,FvsMotion.Clip clip,float normalizedProgress,
            float gaitWeight,float gaitPhase,int lostParts,float detach0,float detach1,boolean previewEffects);
}
