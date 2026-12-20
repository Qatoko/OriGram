package org.telegram.ui.minigames;

/** Screen space for offense: position zero is at the right launch edge. */
final class CvsRaidGeometry {
    static float band(int height){return Math.max(0,height*.19f);}
    static float bottomBand(int height){return Math.max(0,height*.085f);}
    static float field(int height){return Math.max(0,height-band(height)-bottomBand(height));}
    static float laneHeight(int height){return field(height)/CvsRaid.LANES;}
    static float x(float position,int width){return width-width/11f*(.5f+position);}
    static float y(float lane,int height){return band(height)+laneHeight(height)*lane;}
    static int laneAt(float x,float y,int width,int height){
        if(width<=0||height<=0||!Float.isFinite(x)||!Float.isFinite(y)||x<0||x>=width||y<band(height)||y>=height-bottomBand(height))return -1;
        return Math.min(CvsRaid.LANES-1,(int)((y-band(height))/laneHeight(height)));
    }
    static float botY(int index,CvsRaid.Bot b,int height){return y(b.lane+.5f+(b.unit==CvsRaid.Unit.FARM?0:(index%3-1)*.14f),height);}
    static float botSize(CvsRaid.Bot b,float pos,int width,int height){
        return Math.min(laneHeight(height)*.40f,width/11f*.43f)*(.93f+.10f*b.lane/4f)*b.unit.model().scale;
    }
    static int botAt(CvsRaid raid,float x,float y,int width,int height,float alpha){
        if(laneAt(x,y,width,height)<0)return -1;
        float best=1;int index=-1;
        for(int i=0;i<raid.bots.length;i++){
            CvsRaid.Bot b=raid.bots[i];if(b.hp<=0)continue;
            float pos=CvsSkeleton.lerp(b.previous,b.x,alpha),size=botSize(b,pos,width,height);
            float dx=(x-x(pos,width))/Math.max(laneHeight(height)*.20f,size);
            float dy=(y-botY(i,b,height))/Math.max(laneHeight(height)*.20f,size*1.12f);
            float distance=dx*dx+dy*dy;
            if(distance<=best){best=distance;index=i;}
        }
        return index;
    }
}
