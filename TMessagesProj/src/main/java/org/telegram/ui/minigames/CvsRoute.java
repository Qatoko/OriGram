package org.telegram.ui.minigames;

/** Mentor and battle role are orthogonal. Legacy saves keep their original keys. */
enum CvsRoute {
    FREEDOM_DEFENSE(CvsCampaign.CHATS, CvsCampaign.CHATS, true),
    FREEDOM_ATTACK(CvsCampaign.BOTS, CvsCampaign.CHATS, false),
    SAFETY_DEFENSE(CvsCampaign.CHATS, CvsCampaign.BOTS, false),
    SAFETY_ATTACK(CvsCampaign.BOTS, CvsCampaign.BOTS, true);

    final CvsCampaign mode, mentor;
    final boolean legacy;
    CvsRoute(CvsCampaign mode, CvsCampaign mentor, boolean legacy) {
        this.mode=mode; this.mentor=mentor; this.legacy=legacy;
    }
    String keySuffix(CvsCampaign campaign) {
        return legacy ? campaign.id : campaign.id+"_"+(mentor==CvsCampaign.CHATS?"freedom":"safety");
    }
    String ideology() { return mentor==CvsCampaign.CHATS?"fvs_freedom":"fvs_safety"; }
    String role() { return mode==CvsCampaign.CHATS?"fvs_defense":"fvs_attack"; }
    String guide() { return mentor.guide; }
    String dialogueName() { return mentor==CvsCampaign.BOTS?"fvs_rokza":guide(); }
}
