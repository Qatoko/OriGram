package org.telegram.ui.minigames;
import org.junit.Test;
import static org.junit.Assert.*;
public class FvsRoomPassageTest {
    @Test public void visibleJoinTracksWorldAndDisappearsAtAnchors(){
        assertEquals(.5f,FvsRoomPassage.seam(-.5f),.001f);
        assertEquals(.5f,FvsRoomPassage.seam(.5f),.001f);
        assertEquals(.2f,FvsRoomPassage.seam(-.2f),.001f);
        assertEquals(.8f,FvsRoomPassage.seam(.2f),.001f);
        for(float x:new float[]{-1,0,1})assertEquals(0,FvsRoomPassage.visibility(FvsRoomPassage.seam(x)),0);
        assertEquals(1,FvsRoomPassage.visibility(.5f),0);
    }
    @Test public void reverseFlingUsesActualCameraPosition(){
        FvsWorldCamera c=new FvsWorldCamera(FvsWorldCamera.Zone.FREEDOM);
        c.begin(-1,0);c.drag(-1.8f,0);
        assertEquals(FvsWorldCamera.Zone.SAFETY,c.release(-1,0));
        c.set(FvsWorldCamera.Zone.CENTER);c.begin(-1,0);c.drag(-.1f,0);
        assertEquals(FvsWorldCamera.Zone.SAFETY,c.release(-1,0));
        c.set(FvsWorldCamera.Zone.CENTER);c.begin(-1,0);c.drag(-.6f,0);
        assertEquals(FvsWorldCamera.Zone.CENTER,c.release(1.5f,0));
    }
}
