package org.telegram.ui.minigames;

/** Appendable catalog, separate from the old stress-test level.
 * Row masks use the five stable logical rows, far to near. */
enum CvsStoryLevel {
    DAY_1(1,0b00100,150,25,"BLOGGER",true),
    DAY_2(2,0b01110,200,40,"ADMIN",true),
    DAY_3(3,0b11111,250,60,"FLOODER",true),
    DAY_4(4,0b11111,300,80,"STICKER",true),
    DAY_5(5,0b11111,300,100,"MODERATOR",true),
    DAY_6(6,0b11111,350,125,"VOICE",true),
    NIGHT_1(7,425,75,"SILENT","20134","001",4.6f),
    NIGHT_2(8,475,78,"MINE","24013","102",4.4f),
    NIGHT_3(9,525,81,"EDITOR","21304","013",4.2f),
    NIGHT_4(10,500,84,"PIERCER","04213","241",4f),
    NIGHT_5(11,550,87,"","13042","3042",4.1f),
    NIGHT_6(12,500,90,"REPOSTER","42130","2145",3.8f),
    NIGHT_7(13,575,93,"","03142","1253",3.6f),
    NIGHT_8(14,550,96,"MEDIC","23401","4514",3.5f),
    NIGHT_9(15,575,99,"","14032","5152",3.4f),
    NIGHT_10(16,600,102,"","20413","2436",3.3f),
    FOG_1(17,450,105,"REACTOR","21304","012",4.2f),
    FOG_2(18,475,108,"ROUTER","04132","251",4f),
    FOG_3(19,500,111,"","31240","405",3.9f),
    FOG_4(20,500,114,"","13024","1204",3.8f),
    FOG_5(21,525,117,"ARGUMENT","24013","4325",3.7f),
    FOG_6(22,525,120,"","40213","5224",3.6f),
    FOG_7(23,550,123,"","02143","1435",3.5f),
    FOG_8(24,575,126,"","31402","2536",3.4f),
    FOG_9(25,575,129,"","10423","5463",3.3f),
    FOG_10(26,600,132,"","42031","31564",3.2f),
    WATER_1(27,475,135,"","20134","021",4.2f),
    WATER_2(28,525,138,"","23104","112",4f),
    WATER_3(29,550,141,"","13204","152",3.9f),
    WATER_4(30,550,144,"","31240","2415",3.8f),
    WATER_5(31,575,147,"","21403","3251",3.7f),
    WATER_6(32,575,150,"","04312","5254",3.6f),
    WATER_7(33,600,153,"","32104","4236",3.5f),
    WATER_8(34,625,156,"","24130","6612",3.4f),
    WATER_9(35,625,159,"","14023","45236",3.3f),
    WATER_10(36,650,162,"","31420","53656",3.2f),
    FINAL_1(37,600,165,"","20143","3124",3.6f),
    FINAL_2(38,625,168,"","13240","1526",3.6f),
    FINAL_3(39,625,171,"","40123","4513",3.5f),
    FINAL_4(40,650,174,"","31042","2546",3.5f),
    FINAL_5(41,650,177,"","24103","6153",3.4f),
    FINAL_6(42,825,180,"","13042","0146",4.1f),
    FINAL_7(43,675,183,"","20431","14365",3.3f),
    FINAL_8(44,700,186,"","42103","54626",3.2f),
    FINAL_9(45,700,189,"","03124","24653",3.1f),
    FINAL_10(46,725,192,"","21304","2456",3.4f);

    final String lanes,plan;
    final float spacing;
    CvsStoryLevel(int number,int stars,int batteries,String reward,String lanes,String plan,float spacing){
        this.number=number;mask=31;initialStars=stars;this.batteries=batteries;rewardClass=reward;
        playable=true;this.lanes=lanes;this.plan=plan;this.spacing=spacing;
    }
    boolean night(){return number>=7&&number<=16||number>=37&&number!=38&&number!=40;}
    boolean fog(){return number>=17&&number<=26||number==38||number>=40;}
    int waterMask(){
        if(number==27)return 4;
        if(number>=28&&number<=36||number==38||number>=40)return number%3==0?14:10;
        return 0;
    }
    String chapter(){return name().substring(0,name().indexOf('_'));}
    final int number,mask,initialStars,batteries;
    final String rewardClass;
    final boolean playable;
    CvsStoryLevel(int number,int mask,int initialStars,int batteries,String rewardClass,boolean playable) {
        lanes=plan=null;spacing=0;this.number=number;this.mask=mask;this.initialStars=initialStars;this.batteries=batteries;
        this.rewardClass=rewardClass;this.playable=playable;
    }
    boolean available(CvsCampaignProgress progress) {
        return playable && progress!=null && progress.campaign==CvsCampaign.CHATS
                && number<=progress.completed+1;
    }
    boolean includesClass(String role) {
        if("WRITER".equals(role))return true;
        for(CvsStoryLevel level:values())if(level.number<number && level.rewardClass.equals(role))return true;
        return false;
    }
}
