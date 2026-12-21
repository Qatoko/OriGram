package org.telegram.ui.minigames;

/** Normalized portal geometry; screen size is applied only by the Activity. */
final class FvsPortalGeometry {
    static float routeX(CvsRoute route){return route.mode==CvsCampaign.CHATS?.383f:.617f;}
    // Center of the doorway, not the roof sign or the bottom shadow.
    static float routeY(){return .577f;}
    static FvsWorldCamera.Zone routeZone(CvsRoute route){
        return route.mentor==CvsCampaign.CHATS?FvsWorldCamera.Zone.FREEDOM:FvsWorldCamera.Zone.SAFETY;
    }
    static float clamp(float x){return Math.max(0,Math.min(1,x));}
    static float scale(float zoom,float progress){return 1+(zoom-1)*clamp(progress);}
    static float translation(float extent,float anchor,float progress){
        return extent*(.5f-clamp(anchor))*clamp(progress);
    }
    static float cover(float progress){
        float t=clamp((progress-.28f)/.72f);
        return t*t*(3-2*t);
    }
}
