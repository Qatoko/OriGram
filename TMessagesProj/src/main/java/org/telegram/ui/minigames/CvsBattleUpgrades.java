package org.telegram.ui.minigames;

/** Immutable modifiers captured at story battle entry. */
final class CvsBattleUpgrades {
    static final CvsBattleUpgrades NONE=new CvsBattleUpgrades(0,1f,null);
    final int startStars;
    final float cooldownFactor;
    final int armor;
    final CvsCampaignProgress progress;
    private CvsBattleUpgrades(int stars,float factor,CvsCampaignProgress snapshot){
        startStars=stars;cooldownFactor=factor;progress=snapshot;
        armor=rank(CvsUpgrade.ARMOR);
    }
    int rank(CvsUpgrade upgrade){
        return progress==null?0:progress.rank(upgrade);
    }
    static CvsBattleUpgrades from(CvsCampaignProgress progress){
        if(progress==null||progress.campaign!=CvsCampaign.CHATS)return NONE;
        return new CvsBattleUpgrades(25*progress.rank(CvsUpgrade.RESERVE),
                1f-.05f*progress.rank(CvsUpgrade.RELOAD),progress);
    }
}
