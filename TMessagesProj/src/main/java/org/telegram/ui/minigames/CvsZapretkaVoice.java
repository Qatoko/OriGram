package org.telegram.ui.minigames;

/** Concatenative voice bank derived from the approved original rks_speech.mp3.
 * Six short 144-ms speech grains, 12 kHz IMA-ADPCM. These are not whole phrases.
 * The text-driven planner chooses their order, pauses and playback pitch.
 * Source segments (seconds): .10, 2.18, 1.76, 2.60, 3.74, 3.10.
 * Edge fades and gain normalization preserve the source articulation. */
final class CvsZapretkaVoice {
    private static final String[] GRAINS={
        "gAiAgIABORzjmCtxBqknKK/KlQsMgxYaIYK4mjGPkAYZG8IQkAgEPAapnqCDjxkjhAg546gsqZFAE4MJEeAbkAhpAbEIANrNEFKhGAAwd5fKGQGZ6yiCGAghVhG4kYus8Ys5I4Q6J6GrmYSMigUAK5OpWaQCaqSxHYywCSsRFwgjkZy6lgkZghIJgQCJGLRMgqGNnbWaSyKFiCQIj5qkCiqElCqBqplXET2Ts58MwqlKIYUZMpCqq4QLOYOkOri6O3eCa4HSmx7BmDkwhRgyiKq7lQlMgJIYiJCIIpA8oba5H8iRIDmkGHfyqlOYqlOYuDEQ60ASulGwpatqyYgQIBIpI6KtOLWbQ7kaQ79IExyTERvg6TmqqDJiiCISuZo4+wAQCQGIMMArJ9pIAswQAbsKJqlBowkRq+gbE5o9tjkhjSQSoFMrn/mBDRACkiAAGJrbiYMJikWUiUoQkpGnIRwu27QZGhEAIziSkckbkY8AAgOCcLJIqUrroF3cpSkKABCSUYgCmBCAGwgRAhgjl13Yoyofi/CSPBuAAQNogAMYgBi4hEs6qAeSTbGzjCye+JErGhgSImCDg4JYC6CBaZmTAyI/8ZM9DbnzAC4akIIiOpQSKRiJ8wJMGpCmAlywAiwOyPMQHQiQgiE6lBE4GrGygiwqqISVe8ACKw+q8xgfCJCCIRmWEAAIkICgEE0JkrdhmrOBHyz6kywZiIISOZUgEBqgiInQIQp40AUasaINOt+1GBkZgRJJoiIZGtCRPLqnEGAcpBAJwKiiD/IIgCgAg3igEpgAC7iROgk5p3iQkiiOCfFJDgCIARCAIyuSoJEcC9iTAHMblwAIwJmBn/QAgBgAEUmxEogqmrChICww8hQaoQAOKvyUKwiQgzAJhSkImcGRKiugkxVKsJERjKipkJoJORGHc4iTgjwd+ZMrGQiRFjmhEICMrLnImDkoRKYmOqHTCE2etCkZCYIEWaGIMZrcCAi5gjlzgAUomLQKGa/1AAgYAIJYoIIJC8vROQ2iElNdoQIYuKj1a7mCgBAokVKZk6mIDaqgGBBwo1QJgYGLOv0CH4CQAiAZhBqJqsiaC4uVAydbkwIY2IjSP7gBCBAQgUCporCKDKmRASBCgiM5kJEbGp6zGAgIiIAI",
        "gAiImJkAAeATfimBEQdxKorilIAKDLOyL5+x4BAZIW0qw5SSQEwasaUBK6CSPZvCuokqj7FRiZSCFDmRM3yJkqKCWh2Q2NORPIyg04EYkZUwWwiiphEYORzzpEkLkLijqrg4HwmBAlkYI1yAlAI5GAFcLBvx4iALmqgQG6mngxAwUDgJpwMoXDoripDxwQCbwLCRmClcWRiTMzCgFgmRKNQQTaDhpEkOqICZiClBGCOEBQkZiMAAiEwMlpMoehrL4KGIPDoTpIUQiRs6iLaEWw2gkzA5g/KrCpn4gGEgCJGyyAlYE1Ga6JgoGBEVoK8JIeG4STAhKaGwngoWFAicqQGBaCGlvopyAbqbMjKQAKHwGjgFAamLigQrFyT7jRgWibsoIgKJggqdGEMysMyZSrJxQ7PvCWCBuZoyIZAQmLkLInOBsbuwcYolUcivgESIygkiMJkRC7kZA0YZ4YqoMgo3M/ydEBaYqxkTIgqSirtAAAYouauoFUwjFvuMKAeYmxgCExqhmJtACIc4qpyoJD0FBduNEAeIqxgSEhqhmKpIgIUoqKq4Qy0HIsyOABaJqxgDIgqiiapZkIZJqJm5UQoXMeqdgCYJq4kTIoiCirsYljEqotqoWpA0UNDMCHKAuYkhMIARqbkKBViIhLrJOYJxEdPcCWGBuJowEQIYoLmaEkMhkKy5ESlxEvCcCRSYuhkDIxkEGKggEScouqqhhysVFN6MGIaYqygCBBiSgJkxMQQg6ZiYhGshleyLOYeonCgRgyiBiIlBOJYhuouZhnsSldwMOIWZnRACgiiAiApQGJMRuIuaFU4ShOyMKIWYnRgCAiiRgIpRGZUwqZmqFTwGIt2cAAaJuxiDIxgCCYtAlAQ4oaq5eIkGMOq8iDSpzIkSMSAjGooQBzIphLqrSaJUSPDaiUCg2JkgEAMiAQkAMxUyAJmZCLAhs/Dvi6vKwJgJEFNSIgITMUERA5MgLA+IwdHJnpu6uJsJCDdTMjASBDIhMQGIsNEJmb3Pr8m4qAmLKWIkMgX1eQALBImCmIGBiqm63KmpmTv/MpEoEEMhOREUAzkK4zOvlxK7rOqrzaApEiZQAwiIGDARqYSqm7hGIYjcuvsLmwARYhIygICICAAAmJCaGokSmJibiogA",
        "gICAASDBJo8BD/AI2BIYAYd6CTib1wKZhUqQgXqMKL6nGYA6gIFiLJGgtZEgC2AcgQiI8gDwMA0ACYEBGMQxmSALKbAw5yIKoZIfGA/yAJABEJBCHIGIopCiCDI/sSAa+JDzSQ4AiIESCpYYGAkJKA6k0hQbgYgtKq/GAIAYGIF6iICSGYixWRksxRCAqIDRX6mBkQA4sXEKGLEBKrkT0HCZEwrZo/FpDRiIkTHAMxwAmbVJioGwFhyCGgqI+oMPAAihQ5oVCgCZ8yAcAJgGG6YAKxnOlhoYCZEziwUKEIzjEAoAiAUalAgrGv6EGxiIokOKBAqAivM5DAGoFwqVGBsI+xIPgJGSUZkiChnZpCqZEbBUmhUruJLwe5qBkQFJsjCwgalYjpIICDHiYYmhAAoP4wAYCKEzmjDAGZigCBGKYYA4pyiLkfhqm4GSOAmmKAmJgLExuRcaMYoSC+qA6wCqAC0KgvgWHCAYkTOpByoICdEQjIiawh3CmBk5n5YYECiRFRoECRAq+IEZi6qnHZCoCyCfthAROYEHGQIJgCrogSqoCrUb8pAbCp+nGBAYgCQKBAmBLPGCCiCLhC7BoIgar4UbIICTNYkTiBir1TmKAKgGjJQaDbDwERwIAgFgkCGIgJmkHKIQHEPbE6r5GKsvsJIxIYEnKhigoRCLiBLLcbBqmaiss9wxHYAik0ECCEnBC6U5DQXJNIyAiMg/wIiSARoHKyE72AOpSdCTOUAfowgJsfEiDymYskK5haEgK6mzsHCpA7d6kKEAAA/0AIAYGYJbkAiimBiomIYJcKmGGJoB+FiNgZABSKgjmSDAiICqWBAdB2uIoQkov7cZGAmBE0yigRCLoICKkqd6oQMZqqn3e5qBgBgQkVEKkqEom5IpfPITGqEBDhn6EQ+BiBEokAUqkYiBihCKecAiiaGBnSn6IA8AiBEogBMrApqkCUuoAIVLozgt6KjDP+gBCBgAgmiJo4EpipAISuiWOYmAkAkM9DgegAgAgRCieYmigSq4o3gcopESLsCibKu3OAqAEIgRoIQ4PbACKsinWYoAmAAa+aVciqIQGZASCHqZtCELoiFPqJOQkSvQGTuvpygasiIaAJCjOCzRAhkYwQIrmZjROA2yISyAkRCIAAgI",
        "gIAIiJCZupuqAVs2MRcSA3E5AwoHUIGVEQDY2OvLup0PqIJQICOCI1oBOKgoLrUhG+oBeISGio7pkRuYIDUipAuMiBQAkA6BMRL5qY4jc4G5iQ+yGgsxRwC4m4kiEyroGKByAqn7DRJUkbiaLdGQGlAVGNmIGBCQGAiRgDpBsfqPEWOCyZkswYgbUhUAy5AgGKiSOJQZqiKHDfwgQQS4iw7DiQpSFAC6iBgIiIMQOwmGihnY8x4RNoisyQMMmzEnALgYGpigFCjoEVmgqIFL3RFjA9mKLNGgGWMBkQugAYk5o4QNgSKamsIQvwRGgLvYMJy4IScQuBkJkKgzSsEJkzSOCaDiO0IXqYscwZgYcgGQCogACBqCEQgpuqCzYL8CdILJuFrKoChVAKAKiJCxMDgRsiG9CaWA/xFUgrvZSKu5IFcAsAkIkKAwEKIAW6jAk1u+EmSD2ZlLyLgYdAGQC4iRiUkBgiuglwlLi/MrUhagjZqkigxRFACrkRiKiQYgmoFImbizQL8SdAHKqEqqwChkgaCJCJCoQCCiG4AlnAmg0w8SRpi6yRKMmjE3ALkIGaioJDHIiBASqwqg8x4SJ5icqYOMG1EFgKkAiIgIIxCgGgiAgCiZAalC7InLy6sIdACIsUOJqFEmAcEICQCIAZAYsFK8rfHZDQhCkpuwYwyoMTcQqBkakKBCCIqQQar5uIzPgFEByaBomaAhRQGhK4mRiFCIsUoZtagcnforQAXAChy0iBtzBACaoRAKKZSCjJIxDLvxoJ+BUoHKsVALuCI3ELAqiaGQURnROYgEnArL+BwQNZmLuYcKmVIUAbmBKYkJBRi5GCnDvKqvyRswF4AaCpcIGUEDgZmBKYiBkyn5gZF438kZGKKCDAgyJCCpKGkXIgiQMTGB0Qi//IoZkai8qyByI4EJAHMyggAQIRKp348XANuoSCCyq40RgiCZkkqIEyqYMycIqgFUExGtGADZqrypj7iaCQQYAAQweCMlijEnEdCKGESB+o8IiICKIJBJBRFKkZINAdoJEg6BFRkxFeFauPoouZlDiCJCkiko+YAZuQEYqiWIKjeIkXjL6xKcCSMoGHOAqBELqZASmgyDBKx4FKoTSK7YEgwJAhIKEgCZmBGaAACIkAGICICA",
        "gICAiJCpiQBSIZAAEpYoNArxepU0RZL8q9uqIGIjQaGBCQrYWpCjHAOzcICljxConZqHChozFRqCAMsZAwCBebHYn4kAECA3A8vJIJ24M0WIkDiYwIAovOo4GKGhRQwCVgLbyDmbuEBGALAMmZGIQCCFGLkAwQifE3OBubhZq8kIJQCgOYiEgBg7ByC6ibCj7xJkkcq5GIyIMScBqAgIgJAYGoRTCKj6mo+IMSGI0BIMiVMSsAgYIBkQo/GvqAiLAANgCIAgNQChOpkUAwUasP+5mpsYBEMzFZCKibISOkYihJu53a2qmyhCQyMziIIKklKiRBGS+ZC/zKCLmp8nkoCBMBQgUIKzP9SYuSr4yAoRIDoDFBCTN4gjXomblQGdsB2IG7KhhzhAPQCiBqjzOBAbiqj4CAgagAAiOoR4k6K1SBCNgSyRjdiBqRhBiqV5gIKAghGZECnyiQ3RK+AoCpMYkxU5I0uRxZI5PA+QwNEACpoxlTA4EZszMvQLiTEsd5LKnMiJQUMACIi4KjEE7AAqsHMWsOuIjIA0AwmYGKwyIrEOsBgLd4GanMCJMTWQiIrBKEIw+BirsXkWkMoJrABDFYqoKKkyMRCdoo6oZBGJ3KELIESjiZsiLYIBklvxigs3gpqPwAgwUqCoCQIRiIkCM/iPKRWRuS27oVM0mukQEoGqCjQz+41qEqDIOp6RMwSKrBIjobsKNSL8qFAhqOgADIgUA4qdEiKguyo3IN2gYBGZ2AAMCDOEmo0SIpi7ACUhv6hhApjogQwIM5SZDgETmaoYJhDNqFISmekADBgylYqLIYMAuhIgBM+ocRGJyQCMADKFirkxkSKKIRunnqlyA5j5AIsAMhWLuBiRMYEQjLOtmXEVsLkqnYAzJaiZiwgmQLCZypm4cwayqSvZkEFRkamYKQNAsoy6gCJwgsGKDMKKWlODyphJEYjyCQwAJJOZDQGBmYwZFRK8qHMRmbmxjygysxAshaGLz4g0M72ociSarJKIixiEiSkXCAjSjDAEsLtxAgrLkjCKUpLQHBAEuosRA3PLqDaCmrvCDChhopAcJYGMrKMrGoEHMDEI3LA5mRGEQcpwAcGpLLDAKCEUEBG6qg4BEYKJmBCBEJioKJuckVQIiKCACRgACAiA",
        "gAiAAIghiSATDwAHnKD4rR3LmAAzGEcBTYrCKgRoESUQUxmQi/CdmKkIMaAgSc/pswo7IqAne6mSkBBIAgRiCBGggavI6oqKmoI0KhD2kDysoogzH8UQiCmQE1EAhAIpGpDAiAvfsLFaOICXSKrQoowp+CIegaACERg1OqOjgQ2IuDnYwIibkHswqoeIuRifGJ2XGQAICCEYhyEAGZCbCJiEo6IPnYmKJbkHGqob24DKBxoSCYgggRcyIgmYnZmiBCOJja2qyQSYIBuejPOQAEgIIQC4oZZBQzGBsNoqgCciEZ/JsKhAuREfmbqXCSpLwSMQgIqESEIkkYCrG5gXA1mPoKmAMPE5HYrIhwkZCbFAEKKwQhwCM4aqkUybUwMqj7LZQBjjS4mp8iQbG5i1KRECi2qZszIjDZmIqQYjHqiSvGGBoi+Y4LJxiaChAx2BIrgqoJUpQAnAqZJSaAyzALx5gjiPpLAYbqChgDCbk0GgmZBhCoGCoZ0YIBHABhvLOQYZ+QSJHAqXgBtJoIEog7obaZKRIgjsKxiXgXiZuAk0ivNQiarBJQuagIcZiCKZjIgGGCmQwIsQAjB7stiZcJgBW6LYmHmYoIhSCZE4kMqYcRiRgZmskEFpAJaaDBikKCkHuRwttIgMQJMBCpS4i1sDBIiZqpkYYAQErZqAhSsDN6meuAYKqxEHEJgBiaqaFUGAqLioGmkXEbyqoUINFHKQy6hgirkIVBChKZioykAxApmpipoBZQHBuys71jAxB7mMC5eJi0gEEYoBCauMBEMImJqpCwF3ALCcGknBQEAFuo0apYmMQAMSmpMInYsDVAiQmomKkWMEAJ+JgAIcFUO4rqhRi7kIJhGiOJi4vChBFBi4qrscI3SEka6ZABMsBTS5r7gVirooJiCgIQnaqhFSAYCYqwgIEAGCrIkYwjmhV5uLi4cJDDATEouTma6JFUGImamwiHgGgqyakIUsIkWonrgUC7sgJxGwIIq52jJRAZmZmZkQRhDoqRlKwDJRhdqKOsSYC1EDAguSkJ0bBDQJmaq5GyF3AdiaCEnAMmGT+go6wrALcQKCCpKgqh0CJQiomZkKAFSDoa8KAIM8BCWqn6ATCqsgJiigAYipmhExgQipqZkYAjKhwJoYAAAI"
    };
    private static final String ALPHABET="ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";
    private static final int[] STEP={
        7,8,9,10,11,12,13,14,16,17,19,21,23,25,28,31,34,37,41,45,50,55,60,66,73,80,88,97,107,118,130,
        143,157,173,190,209,230,253,279,307,337,371,408,449,494,544,598,658,724,796,876,963,1060,1166,
        1282,1411,1552,1707,1878,2066,2272,2499,2749,3024,3327,3660,4026,4428,4871,5358,5894,6484,
        7132,7845,8630,9493,10442,11487,12635,13899,15289,16818,18500,20350,22385,24623,27086,29794,32767
    };
    private static final int[] INDEX={-1,-1,-1,-1,2,4,6,8};
    private CvsZapretkaVoice(){}
    static short[] syllable(int variant,int length){
        String data=GRAINS[Math.floorMod(variant,GRAINS.length)];
        short[] original=new short[1728];
        int acc=0,bits=0,pos=0,pred=0,index=25;
        for(int i=0;i<data.length();i++){
            int digit=ALPHABET.indexOf(data.charAt(i));
            acc=(acc<<6)|digit;bits+=6;
            if(bits<8)continue;
            bits-=8;int value=(acc>>>bits)&255;
            for(int shift=0;shift<8;shift+=4){
                int code=(value>>>shift)&15,step=STEP[index],delta=step>>3;
                if((code&4)!=0)delta+=step;
                if((code&2)!=0)delta+=step>>1;
                if((code&1)!=0)delta+=step>>2;
                pred=Math.max(-32768,Math.min(32767,pred+((code&8)==0?delta:-delta)));
                index=Math.max(0,Math.min(88,index+INDEX[code&7]));
                original[pos++]=(short)pred;
            }
        }
        short[] pcm=new short[length];
        for(int i=0;i<length;i++){
            double x=i*(original.length-1.0)/(length-1);
            int j=(int)x,k=Math.min(original.length-1,j+1);
            pcm[i]=(short)Math.round(original[j]+(original[k]-original[j])*(x-j));
        }
        pcm[0]=pcm[length-1]=0;
        return pcm;
    }
}
