package org.telegram.ui.minigames;

import org.junit.Test;
import static org.junit.Assert.*;

public class CvsStarMotionTest {
    @Test public void skyStarTurnsOnceAndLandsUpright() {
        CvsBattleModel.Star s=new CvsBattleModel.Star();
        s.sky=true;s.row=2;
        float duration=CvsStarMotion.duration(s.row);
        s.age=0;assertEquals(0f,CvsStarMotion.rotation(s),0f);
        s.age=duration*.5f;assertEquals(270f,CvsStarMotion.rotation(s),.001f);
        s.age=duration-.001f;assertTrue(CvsStarMotion.rotation(s)>359f);
        s.age=duration;assertEquals(0f,CvsStarMotion.rotation(s),0f);
        s.sky=false;s.age=.1f;assertEquals(0f,CvsStarMotion.rotation(s),0f);
    }
    @Test public void fallingStarHitboxFollowsDrawing() {
        CvsBoardGeometry g=new CvsBoardGeometry();g.resize(408,907);
        CvsBattleModel.Star s=new CvsBattleModel.Star();
        s.active=true;s.sky=true;s.x=4;s.row=3;
        assertEquals(g.skyY(),CvsStarMotion.y(g,s),.001f);
        s.age=.8f;
        float x=CvsStarMotion.x(g,s),y=CvsStarMotion.y(g,s);
        assertTrue(CvsStarMotion.contains(g,s,x,y));
        assertFalse(CvsStarMotion.contains(g,s,x,g.y(s.x,s.row)-10*g.starScale()));
        s.age=CvsStarMotion.duration(s.row);
        assertTrue(CvsStarMotion.landed(s));
        assertEquals(g.y(s.x,s.row)-10*g.starScale(),CvsStarMotion.y(g,s),.001f);
        s.sky=false;s.age=0;
        assertTrue(CvsStarMotion.landed(s));
    }
    @Test public void fastSwipeCrossesStarEvenWithBothEndpointsOutside() {
        CvsBoardGeometry g=new CvsBoardGeometry();g.resize(408,907);
        CvsBattleModel.Star s=new CvsBattleModel.Star();
        s.active=true;s.x=4;s.row=2;
        float x=CvsStarMotion.x(g,s),y=CvsStarMotion.y(g,s);
        assertFalse(CvsStarMotion.contains(g,s,x-80,y));
        assertFalse(CvsStarMotion.contains(g,s,x+80,y));
        assertTrue(CvsStarMotion.intersects(g,s,x-80,y,x+80,y));
        assertTrue(CvsStarMotion.intersects(g,s,x,y,x,y));
        assertFalse(CvsStarMotion.intersects(g,s,x-80,y+40,x+80,y+40));
        s.active=false;
        assertFalse(CvsStarMotion.intersects(g,s,x-80,y,x+80,y));
    }
    @Test public void skyStarsCanBeCollectedInFlight() {
        CvsBattleModel b=new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.WRITER});
        for(int i=0;i<130;i++) b.step(1f/60);
        assertTrue(b.stars[0].active);
        assertTrue(b.stars[0].sky);
        assertFalse(CvsStarMotion.landed(b.stars[0]));
        assertTrue(b.collect(0));
        assertFalse(b.collect(0));
        assertEquals(200,b.balance);
    }
}
