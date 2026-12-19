package org.telegram.ui.minigames;

/** Stable independent campaign IDs; never persist enum ordinals. */
enum CvsCampaign {
    CHATS("chats","cvs_campaign_chats","cvs_campaign_chats_desc","cvs_guide_pasha",0xff80cbb2),
    BOTS("bots","cvs_campaign_bots","cvs_campaign_bots_desc","cvs_guide_rkz",0xffd4b28b);

    enum Resource { STARS, WIFI }
    Resource resource(){return this==CHATS?Resource.STARS:Resource.WIFI;}
    String wallet(){return this==CHATS?"batteries":"eyes";}
    String walletTitle(){return this==CHATS?"pvs_batteries":"pvs_eyes";}
    final String id,title,description,guide;
    final int accent;
    CvsCampaign(String id,String title,String description,String guide,int accent) {
        this.id=id;this.title=title;this.description=description;this.guide=guide;this.accent=accent;
    }
    static CvsCampaign fromId(String id) {
        for(CvsCampaign c:values())if(c.id.equals(id))return c;
        return null;
    }
}
