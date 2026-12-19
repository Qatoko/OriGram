package org.telegram.ui.minigames;
import org.junit.Test;
import static org.junit.Assert.*;
public class CvsPortraitGeometryTest {
    @Test public void portraitCellsAndInsetsRoundTrip(){
        CvsBoardGeometry g=new CvsBoardGeometry();g.setPortrait(true);
        for(int[] size:new int[][]{{408,907},{1224,2720},{720,1280},{768,1024}}){
            g.setHudHeight(size[0]/10);g.setBottomHudHeight(size[0]/4);
            g.resize(size[0],size[1]);
            for(int lane=0;lane<CvsBoardGeometry.ROWS;lane++)for(int col=0;col<CvsBoardGeometry.COLS;col++){
                float x=g.offsetX()+g.scale()*g.x(col+.5f,lane+.5f);
                float y=g.offsetY()+g.scale()*g.y(col+.5f,lane+.5f);
                assertEquals(lane*CvsBoardGeometry.COLS+col,g.hit(x,y));
            }
            assertTrue(g.y(0,2.5f)>g.y(CvsBoardGeometry.COLS,2.5f));
            assertTrue(g.depthScale(0,2.5f)>g.depthScale(CvsBoardGeometry.COLS,2.5f));
            assertEquals(-1,g.hit(size[0]*.5f,size[1]-1));
            assertEquals(-1,g.hit(size[0]*.5f,1));
        }
    }
    @Test public void nearTilesAreTallerButAllCentersRemainSelectable(){
        CvsBoardGeometry g=new CvsBoardGeometry();g.setPortrait(true);
        g.resize(408,907);
        assertTrue(g.y(0,2)-g.y(1,2)>g.y(10,2)-g.y(11,2));
        for(int col=0;col<CvsBoardGeometry.COLS;col++)for(float u:new float[]{.05f,.5f,.95f}){
            float p=col+u;
            assertEquals(2*CvsBoardGeometry.COLS+col,g.hit(g.offsetX()+g.scale()*g.x(p,2.5f),
                    g.offsetY()+g.scale()*g.y(p,2.5f)));
        }
    }
    @Test public void portraitTestUsesNormalWavesWithoutBoss(){
        CvsBattleModel b=new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.WRITER});
        b.enableLevel(false);assertFalse(b.level.requiresBoss);
        assertEquals(4,b.level.waveCount());assertEquals(31,b.activeMask());
    }
}
