package org.telegram.ui.minigames;

/** The faction and tactical role are independent choices. No legacy save or raid IDs. */
enum CvsRoute {
    FREEDOM_DEFENSE(CvsCampaign.CHATS,CvsCampaign.CHATS),
    FREEDOM_ATTACK(CvsCampaign.BOTS,CvsCampaign.CHATS),
    SAFETY_DEFENSE(CvsCampaign.CHATS,CvsCampaign.BOTS),
    SAFETY_ATTACK(CvsCampaign.BOTS,CvsCampaign.BOTS);

    final CvsCampaign mode,mentor;
    CvsRoute(CvsCampaign mode,CvsCampaign mentor){this.mode=mode;this.mentor=mentor;}
    String ideology(){return mentor==CvsCampaign.CHATS?"fvs_freedom":"fvs_safety";}
    String role(){return mode==CvsCampaign.CHATS?"fvs_defense":"fvs_attack";}
    String guide(){return mentor.guide;}
}
