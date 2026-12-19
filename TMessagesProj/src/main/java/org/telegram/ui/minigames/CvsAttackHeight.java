package org.telegram.ui.minigames;

/** Height and armor direction are independent: a high straight shot isn't a lob. */
final class CvsAttackHeight {
    static final int ANY=0,FRONT=1,TOP=2,REAR=3;
    private CvsAttackHeight(){}
    static boolean high(CvsBattleModel.Kind kind){return kind==CvsBattleModel.Kind.SILENT||kind==CvsBattleModel.Kind.PIERCER;}
    static boolean canHit(CvsBattleModel.Kind kind,boolean crawling,boolean airborne){
        if(kind==null)return true;
        if(kind==CvsBattleModel.Kind.STICKER)return true;
        if(airborne)return high(kind);
        return !crawling||!high(kind);
    }
    static boolean protectedFrom(CvsBattleModel.EnemyKind kind,int approach){
        if(approach==ANY)return true;
        if(kind==CvsBattleModel.EnemyKind.AD)return approach==FRONT;
        if(kind==CvsBattleModel.EnemyKind.PREMIUM)return approach==TOP;
        return true;
    }
}
