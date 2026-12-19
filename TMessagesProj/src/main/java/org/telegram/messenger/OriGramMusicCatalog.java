package org.telegram.messenger;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Immutable allowlist for the original OGG previews. No media or external links are fetched at startup. */
public final class OriGramMusicCatalog {
    private OriGramMusicCatalog() {}
    public static final String SOURCE="https://ondrosik.itch.io/instrumental-music";
    public static final String LICENSE="CC0 1.0";
    public static final List<String> LISTS=Collections.unmodifiableList(Arrays.asList(
            "menu","battle","night","fog","water","boss","finale","shop","minigame"));
    public static final class Song {
        public final String id,title,sha256,family,credit,license,source;
        public final int version,bytes,energy;
        private final String lists;
        private final int[] cuts;
        private Song(String id,int version,String title,int bytes,String sha256,String lists,String family,int energy,int... cuts){
            this(id,version,title,bytes,sha256,lists,family,energy,"Ondrosik — "+title,LICENSE,SOURCE,cuts);
        }
        private Song(String id,int version,String title,int bytes,String sha256,String lists,String family,int energy,
                     String credit,String license,String source,int... cuts){
            this.id=id;this.version=version;this.title=title;this.bytes=bytes;this.sha256=sha256;
            this.lists=" "+lists+" ";this.family=family;this.energy=energy;this.cuts=cuts;
            this.credit=credit;this.license=license;this.source=source;
        }
        String packPath(){
            return id.startsWith("classical_")?"music/classical/"+id.substring("classical_".length())+".ogg"
                    :"music/ondrosik/"+id+".ogg";
        }
        public boolean in(String list){return list==null||lists.contains(" "+list+" ");}
        public String caption(){
            return "OriGramResourceV2 pvs.music."+id+" "+version+"\nsha256: "+sha256+
                    "\ncredit: Ondrosik — "+title+"\nlicense: "+LICENSE+"\nsource: "+SOURCE;
        }
        public int boundary(long from){
            for(int cut:cuts)if(cut>=from)return cut;
            return -1;
        }
    }
    public static Song find(String id){
        for(Song s:ALL)if(s.id.equals(id))return s;
        return null;
    }
    public static Song match(String caption,long bytes){
        if(caption==null||caption.length()>600)return null;
        String normalized=caption.trim().replace("\r\n","\n");
        for(Song s:ALL)if(!s.id.startsWith("classical_")&&bytes==s.bytes&&s.caption().equals(normalized))return s;
        return null;
    }
    public static final List<Song> ALL=Collections.unmodifiableList(Arrays.asList(
        new Song("ondrosik_a_bedtime_confession",1,"A Bedtime Confession",4428183,"930db5c20efb300f4d8ae5780a6603727bfc511d81038d767474142e88304853","menu","",0,
                7090,12960,18500,25050,32830,39960,45970,53650,60770,67650,74500,81980,88080,94610,101440,107500,112180,119390,124670,132080,138270,143530,150940,156930,162230,168700,173960,180240,186470,192220,198580,204270,208950,216070,222320,229070,234770,241900,247940,254570,261570,268120,274440),
        new Song("ondrosik_antonin_dvorak_slavonic_dances_no_7_skocna",1,"Antonin-Dvorak-Slavonic-dances-No.-7-Skocna",4842731,"29212b979b4dffefba734b81a19a292c9c0cfae68efbe8628f3a4e50932b7827","battle","",2,
                15560,31850,47850,63850,79230,95540,112550,128560,144560,157220,173160,188890,205230,221190,236230,251190,265230,282560),
        new Song("ondrosik_at_the_last_minute",1,"At the last minute",5031228,"4fe2b98c4fc97a8f21f0d099e8c960a9180fd734db7a14acbde623bd07ff810b","battle","",1,
                16370,33600,49620,65610,81580,96100,111610,124490,140430,157600,173590,189610,205620,221580,237610,253620,273320),
        new Song("ondrosik_beethoven_symphony_no_9_ode_to_joy",1,"Beethoven-Symphony-No.-9-Ode-To-Joy",4106474,"25d9893f788bd25fe43b5fe6d00c0ebfd5acb838ec577122cc91dc50f9b88701","finale","",2,
                14060,29690,42210,54590,66130,79270,92530,105750,119190,132440,146300,160520,170500,184370,199230,211840,224560),
        new Song("ondrosik_calm_before_the_storm",1,"Calm Before the Storm",2135568,"0d5a7e8b736e85facb221e778b8e6144a917701cd8d466f04cdf853672ae16a6","boss finale","",0,
                4710,9520,14800,19650,25560,29920,34740,40270,45080,49780,54200,59020,63890,68630,73440,78170,82160,86450,91250,96560,101590,106180,110620,115410,120220,125570,130370,135620,140440),
        new Song("ondrosik_chopin_waltz_no_10_b_minor_op_69_no_2",1,"Chopin-Waltz-No.-10-B-minor-Op.-69-No.-2",4173976,"7464d823a07f7b0f05a6a9d0baa7cb38c70bcbbca0faf5d8bef7db5d543dcc9f","menu","",1,
                11210,22360,32910,42120,50780,62070,74030,85330,95400,106680,118190,131210,143560,155900,165660,177250,188600,199900,210960,224390),
        new Song("ondrosik_crazy",1,"Crazy",5125934,"9730b21a0779d4c42302884c24f5b660bf0ef72e5b0923809e6039aa7b5e0c9b","battle boss","",2,
                16350,33600,48620,64850,79600,96620,113480,128590,144600,159860,175840,192840,210670,227290,242020,256830,271650),
        new Song("ondrosik_crystal_snowflakes",1,"Cristal snowflakes",2173904,"5847f68f0e26b6e45258de4ccb68d98a43058d4f02840afeb918d19e8f26fc17","water","",0,
                12090,28100,45010,60000,76090,92090,109010,124010),
        new Song("ondrosik_dotted_stories",1,"Dotted Stories",3060485,"dc4cc5f46a2f26c4b779987b8320e5937c95e375bb9eef0b14ee42cf12aab7ec","battle","",0,
                16740,35760,51760,70750,86760,101770,115770,129780,145780,157780,174750,190730,210720),
        new Song("ondrosik_etude",1,"Etude",1723167,"664e20c2b8d0b6d58dbf44262007a21714d7a7069a93d3f292abb00402e79396","night","",0,
                13910,24230,38560,53570,67290,77610,88510,104100),
        new Song("ondrosik_face_in_the_grass",1,"Face in the Grass",2670653,"aeff2c1b542ec3ffaeaaf2939252f5054f90085560cc7d02849171edcc2324e5","battle","",1,
                12570,25270,35850,46440,59150,69740,81040,93030,104620,115590,126890,138440,150130,160700),
        new Song("ondrosik_fairitale",1,"Fairitale",1176105,"024414c4785e043986e6ea4d5b5e91ec895a21b66dd3d8b2cb52ddf943cfab4e","shop fog","fairitale",2,
                7740,16460,25430,33920,42650,51950,62070),
        new Song("ondrosik_for_ivanka_1",1,"For Ivanka 1",4775568,"089a83b9ca163828999cd60909d7bb0166d1ba6cb593454a05b06da01051767d","menu night","ivanka",2,
                17680,35180,53030,67210,85870,101360,119950,136690,155290,172050,187370,205030,222490,242170,260700),
        new Song("ondrosik_for_ivanka_2",1,"For ivanka 2",3373684,"e7e77d1d9ed0ad7ad4e2ad9746f8e3ede69c821ca3e8799587b02f4ba32fa2d9","menu night","ivanka",0,
                9790,18420,26280,34250,40650,49300,57160,66430,74090,83550,92630,98680,106170,114460,121140,129590,136250,144000,151860,161120,167610,176220,184730,193090,201680),
        new Song("ondrosik_good_night_my_dear_slovak_folk_song_dance_version",1,"Good Night, My Dear (slovak folk song dance version)",5798282,"3572b0d960e39f09f5cd56e1b64e1785cf19153a90a95635ce8bb98f3ced0aed","battle","",2,
                14430,28210,42800,56650,69080,83100,96650,112580,126690,140970,155310,169550,182860,196850,211030,226450,239720,253910,268210,282410,296650,312800,327430),
        new Song("ondrosik_here_comes_the_little_train",1,"Here Comes the Little Train",3101673,"821bb5854d9aa7796ee6e732ce690960702141b8d85b932281ccec103e8c54b5","battle","",0,
                11830,24600,36510,46130,57380,72060,87320,101400,114160,129240,141370,154190,167640,180090,191110),
        new Song("ondrosik_interlude",1,"Interlude",1509575,"71c6a8f7d666a20a0a25f9e6e3b4ee68dac328e1a37dc5213ef4d0c6851acb7f","water","",0,
                11810,23410,33830,44670,57990,69270,80320),
        new Song("ondrosik_intro_in_90s_style",1,"Intro in 90s style",710483,"ed815f7351ba96b64b1ba90d56edd28feba83bdfef115c428c2fda6601a70ab3","minigame","",2,
                17220,38820),
        new Song("ondrosik_labirint_version_2025",1,"Labirint (version 2025)",1943400,"3e24d577999ce361d0959fd3916f18b240ab5a2980c5a92e1bab0bdaa36c0f3d","fog","labirint",0,
                4990,9070,15120,20320,24510,30110,35340,40140,45100,49470,55470,60080,64390,69320,73180,79060,85090,89430,94330,100430,104150,109910,115910),
        new Song("ondrosik_march",1,"March",3060474,"ffcfd23e9f066cd87f9db38662aa2a756cb8105d757bbb82788c664a406f229b","battle","",1,
                10400,19860,28850,38650,48250,57650,67260,75860,83110,92710,102650,112900,122100,132240,141820,152060,160870,170060),
        new Song("ondrosik_midwinter_dreams",1,"Midwinter Dreams",2300511,"8dab4d73caaf6f469e679fb1c5d4504804d07e190ece5d33b88a12130429fc71","night","",1,
                16140,31340,48110,64250,80270,96150,115930),
        new Song("ondrosik_no_words",1,"No-words",3717993,"5c4dad6cf3592d2222b3849db5c5fbfdf1e2e892058ea699b64648fe2ccb7446","boss finale","",2,
                6650,13490,19270,26110,31870,36460,42960,49080,54760,59390,65130,70790,76590,81150,87120,92770,98880,103970,109880,117470,123580,129300,135050,139640,145640,151720,157800,163880,169460,175190,180920,188510,194590,200390,206500),
        new Song("ondrosik_ondrosik_falling_stars",1,"Falling stars",3655541,"91cda280d728cb33fc3742793dbf3be00a071a0dc673c4d8bd72dcdab73de6b7","water","",1,
                15450,31220,43070,60730,78370,96040,107940,123700,140340,156660,172850,190550,208260,222030),
        new Song("ondrosik_pilgrimage",1,"Pilgrimage",1272142,"bd710773d5d9e01164a7f049407ef3eb9766b6a3c19e9a5a39401fa3bfec05a5","shop","",0,
                13200,26110,37540,50030,62750,75900),
        new Song("ondrosik_quick_spark",1,"Quick Spark",678392,"6d686c4bed7707750cecf57bf18b4897e1f71f24518b34f13b388be9bc0d143e","minigame","",2,
                9690,18870,27880,39870),
        new Song("ondrosik_santa_u2019s_little_march",1,"Santa’s Little March",2202112,"6de05f00874d8df47adc98d5dc6949a8e96bb5b18fe4d236976a9b485532df2f","minigame","",1,
                12480,21290,31730,42160,54210,63060,73470,83880,95680,108580),
        new Song("ondrosik_seen_from_the_unseen",1,"Seen from the Unseen",1233353,"1899973b1d4754c0ecc5c798f178ceffa2c470040f0f8ef07cd3a7c09fb986ce","fog","",1,
                5540,11870,17780,24260,31330,38480,44480,51700,58520,64810,70880,76650,82650,88610,94650,101360,107790,114350,120370),
        new Song("ondrosik_snow_globe",1,"Snow Globe",2022209,"0fd3847c8194c8f590fde589fdacee69e6256b9213297787828039c34bfcaf87","water","",2,
                5750,12510,19250,23760,30120,36910,43620,50760,57520,63500,68980,74960,80770,86750,92770,99870,107260),
        new Song("ondrosik_tribute_to_louis_braille",1,"Tribute-to-Louis-Braille",2856374,"daf8980646f8ebe1f112793744bd18b8984031b3a4333154d3330ccb76f9a8ad","water","",0,
                5790,11070,16920,23890,31720,39850,45920,54710,61300,66580,74730,82140,87780,94420,100820,106840,112310,120130,128150,134720,140000,145890,151170,156990,163670,171330,177580,184940),
        new Song("ondrosik_tropical_welcome_intro",1,"Tropical Welcome intro",1964650,"cc7a1cae60b4442fa4b437697eab0259c41ca1832cb7aca418062c14f82273c8","minigame","",2,
                15770,35160,51180,67520,83520),
        new Song("ondrosik_violet_music",1,"Violet music",3236977,"a8d4e761874b840aa4b7cc4d2deb587147fd6fbddd99720f5cc7fb7217287c63","water battle","violet",2,
                4650,9450,14210,20200,25000,29800,34600,39390,44460,49260,54060,58890,62770,67560,72360,77160,82430,87020,91830,96630,100520,105320,110150,114250,117890,122240,127520,132280,137090,142280,146440,151430,156130,160850,166080,171410,176740,182060,187840,193390),
        new Song("ondrosik_violet_music_2025",1,"Violet-Music-2025",3389544,"f317cd1df65b0f4465354ec70f3fe5e4e4de5dd2d5da4b022e4d5b34df260c1f","water battle","violet",0,
                3960,8740,13540,18590,22300,27800,32870,37670,43100,48250,53600,58410,63950,69630,74440,79240,84690,89230,93820,98600,103470,107720,112610,117340,122130,126930,131730,136530,141290,146120,150040,155530,160670,166660,172290,177450,182600,187210,192270,196560),
        new Song("ondrosik_whispered",1,"Whispered",2380055,"c9daf7ec85d69015ef77835fad8f62b15c568de0d5206417ed891a566bc1c4da","night","",0,
                6030,12160,17360,23560,27890,35080,39910,45670,50580,56220,61330,66600,72430,77640,81960,88160,92810,99570,105200,109720,116470,122830,128610,135220,140690,146180),
        new Song("ondrosik_adhd",1,"adhd",374344,"9ac6589a71d07ffc225af19c9a9af98ec02fce59fdf723fe7de1edae6e9c926c","minigame","",1,
                9460,20850),
        new Song("ondrosik_be_careful",1,"be-careful",5018235,"384582512182ae6793cdfd77bc088de9376b78343a0533fe5fd0c4815b6c87f2","battle finale boss","",2,
                8190,17480,27090,35170,43270,51270,59270,67270,75270,83270,91320,99320,107240,115240,122980,130980,138990,146980,154990,163190,170490,178500,186460,194440,202480,211310,218490,226490,234010,242010,249900,257250),
        new Song("ondrosik_bogeymen",1,"bogeymen",3299971,"f2bf4771691e47911b36d453e87c387d3a37cde51de0d43333524c28415cb896","fog","",2,
                10030,20690,33360,43360,54030,64690,77360,87370,98030,108650,120000,130650,142030,152360,163010,173700,185340,196690),
        new Song("ondrosik_bounce_bounce",1,"bounce bounce",2098509,"19c0e9144b0075b3abc6d322b6f804ecfde051b74c69ebd4f0d844dc3d962ef6","battle","",1,
                17110,33110,48780,64770,78450,94440,111080),
        new Song("ondrosik_breakthrough_2025",1,"breakthrough-2025",2928795,"d403906d7a06c464b6e47c2eb760d38ad667d24b0bdafd98f7571a092880cfe1","boss battle finale","breakthrough",0,
                6240,11100,17420,23400,28550,33980,38180,43380,48900,55130,61320,67880,73310,78900,83530,89190,95290,101190,106610,111230,117690,123010,128430,133510,139110,145340,151120,156730,162150,168300,173800,178070,183970,189220,195160),
        new Song("ondrosik_breakthrough",1,"breakthrough",4931475,"db27be61d7deaa37aaa775bdd44298d5f292b55901a1593924d9b346b8abb9e4","boss battle finale","breakthrough",2,
                15910,29570,45130,60680,74210,89860,105450,122660,138490,153730,169330,185130,200750,216140,231620,247190,266250),
        new Song("ondrosik_fairitale2",1,"fairitale2",3578359,"48a3ddd63e846e93f0bed283865be5de2ba9a29340e49d49f33899ea47e961ed","fog shop","fairitale",0,
                10760,24600,37640,51010,61610,73890,89340,100380,115170,128510,142230,152930,167900,180220,192770,204040),
        new Song("ondrosik_labirint",1,"labirint",1793639,"7a4c775010cb315a0ad9e260703a7ce10699b867fd45f3e1dd06452b0dbfe733","fog","labirint",2,
                5070,9520,14430,19430,24230,29060,33490,37940,42820,47700,53690,58480,63150,68080,72880,78240,83120,88590,93260,98050,102520,107320),
        new Song("ondrosik_love_is_over",1,"love-is-over",4005866,"25a19f402d7a94ae68446084155f49076cd03a0b1a83b0eac12640b0478e0190","night","",1,
                5330,9290,14570,18690,23700,29020,34330,39650,44980,50300,55650,60960,66370,71700,76990,83520,88690,94250,99360,104580,109960,115590,120700,127190,132580,137360,143240,147930,152710,158520,163370,169190,174040,179590,184690,190330,195700,201910,207390,213960,218710,224240,229320,235260),
        new Song("ondrosik_nostalgic_version_2025",1,"nostalgic (version 2025)",2296556,"037eb24987ee06383923a99d84d753d0bfd9d795ddc98f790d38e60d317ebb8a","night","nostalgic",0,
                8170,16480,22100,29110,36090,41610,49610,56540,63940,69550,76690,85870,92830,99870,107690,115300,122380,130550),
        new Song("ondrosik_nostalgic",1,"nostalgic",2381999,"34f1ab9bd9288bbf6990e6b70b6ec45739c9ebf6fa557b248b00048841b0bea7","night","nostalgic",2,
                11610,22840,33070,41370,52070,63380,73100,84140,95150,105080,115760,127220,137850),
        new Song("ondrosik_ondrik_a_ivanka",1,"ondrik-a-ivanka",3588982,"26c92b6f434052151e3511f4ca02190cc87a8de1721bb3069d1df415678d3164","shop","",1,
                7160,13840,19760,25610,31550,37730,43760,49800,56280,61290,67250,73010,78590,84600,90450,96170,102380,108460,114080,119930,125450,131320,137170,143360,147810,153910,159930,166340,172850,178740,185720,191430,198820,204820,211500),
        new Song("ondrosik_one_two_three",1,"one two three",1736192,"aeb4dea8b3cbc139872f74107becbff4311133aa7c53273930cfc5acf717ef0c","shop","",2,
                6250,11580,18020,23670,30820,38260,45880,51900,58280,65590,72120,79450,85400,91770,98610,105470,113500),
        new Song("ondrosik_peaceful",1,"peaceful",3936254,"d06777cf19c18b29031ef3060d7238ad3369f8ec13e629315669062d3c7cc53b","menu","",1,
                9710,19620,28580,38800,48690,57970,67860,78050,87980,98030,107460,118580,127500,138070,148280,158170,167450,177650,187240,197460,207030),
        new Song("ondrosik_procrastination",1,"procrastination",2102853,"9b8b4076ffb0528b9805f67fa219461227d734d0dd640989e1eca3a017b75acc","shop","",1,
                11710,21570,34000,44950,58310,69600,80930,90470,102120,114420),
        new Song("ondrosik_regret",1,"regret",4648218,"cc52297cbb642dcbc4ddffadc747cf8f8765fa65e5f6f35b012fa6aec14c12ea","night","",2,
                10100,22090,32790,43460,54120,64090,74430,86090,96760,107460,118130,128790,139460,149410,159790,170400,181090,192810,203680,214160,225090,234760,245750,256450,267130,279690),
        new Song("ondrosik_sunday_evening",1,"sunday evening",1047054,"cb2d6e14c9418f6a8f0a387a49a02db3d9f6ea4898ea346eddacad871c39cca1","menu","",0,
                4050,8820,14150,19220,24170,29480,34300,39270,44540,49500,54590,59510,65700),
        new Song("ondrosik_sweet_home_version_2025",1,"sweet home (version 2025)",3472614,"dbb215a9ed492268d8bb6fc0f7b01b144d58151a57efc19d8e754b4b3dd03d81","menu battle water","sweet",2,
                11200,24700,38610,53150,67440,80540,94620,109880,125490,139600,154170,168810,185090,202960),
        new Song("ondrosik_sweet_home",1,"sweet-home",4890537,"b871a998b9d80b60027733a0e6a92e909cacab977cd4569b4cbdacf382297829","menu battle water","sweet",0,
                14450,28670,42050,56220,70630,84710,98940,112270,126230,140480,154720,168900,182410,196600,210830,225160,239340,253590,267720,281950,295830)
        ,new Song("classical_menu",1,"Dance of the Sugar Plum Fairy",1276221,"28a17f55f0c7178811647cce2d3c929a9f92f2c75b9b3bc03e9e10b59956c326","menu","",0,
                "Tchaikovsky — Kevin MacLeod","CC BY 4.0","https://incompetech.com/music/royalty-free/index.html?isrc=USUAN1100625"),
        new Song("classical_battle",1,"Habanera",2476809,"63152fed3d19e891b6e30343256ee2f0b58d52b97926a9ff10f539942bd5af60","battle","",1,
                "Bizet — Kevin MacLeod","CC BY 3.0","https://commons.wikimedia.org/wiki/File:Kevin_MacLeod_-_Georges_Bizet_Habanera.ogg"),
        new Song("classical_finale",1,"Hall of the Mountain King",1740076,"22099903adc97f335b4fbf4f85fd673889d6ec7b40a51f691dcccab722d4c24c","boss finale","",2,
                "Grieg — Kevin MacLeod","CC BY 3.0","https://commons.wikimedia.org/wiki/File:Hall_of_the_Mountain_King_(ISRC_USUAN1200072).mp3")
    ));
}
