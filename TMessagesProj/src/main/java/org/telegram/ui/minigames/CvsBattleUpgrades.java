package org.telegram.ui.minigames;

/** Immutable modifiers captured at story battle entry. */
final class CvsBattleUpgrades {
    static final CvsBattleUpgrades NONE=new CvsBattleUpgrades(0,1f,0);
    final int startStars;
    final float cooldownFactor;
    final int throttleRank;
    private CvsBattleUpgrades(int stars,float factor,int throttleRank){
        startStars=stars;cooldownFactor=factor;this.throttleRank=throttleRank;
    }
    static CvsBattleUpgrades from(CvsCampaignProgress progress){
        if(progress==null||progress.campaign!=CvsCampaign.CHATS)return NONE;
        return new CvsBattleUpgrades(25*progress.rank(CvsUpgrade.RESERVE),
                1f-.05f*progress.rank(CvsUpgrade.RELOAD),progress.rank(CvsUpgrade.THROTTLE));
    }
}
