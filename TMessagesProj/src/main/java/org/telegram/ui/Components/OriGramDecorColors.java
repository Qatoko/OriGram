package org.telegram.ui.Components;

import android.content.Context;
import android.content.SharedPreferences;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.ui.ActionBar.Theme;

/** Per-effect custom colors and one explicitly saved, shared swatch collection. */
public final class OriGramDecorColors {
    public static final String SNOW="snow", GARLAND="garland", PINE="pine", LEAVES="leaves", FOG="fog", FIREWORKS="fireworks";
    private static final String[] KEYS={SNOW,GARLAND,PINE,LEAVES,FOG,FIREWORKS};
    public static final int SLOT_COUNT=8;
    private static final int[] colors=new int[KEYS.length], slots=new int[SLOT_COUNT];
    public static final int DEFAULT=0, ACCENT=1, CUSTOM=2;
    private static final int[] modes=new int[KEYS.length];
    private static final boolean[] allSaved=new boolean[KEYS.length];
    private static final int[] EMPTY=new int[0];
    private static int[] savedPalette=EMPTY;
    private static boolean loaded;
    public static final int APPLY_ALL_SAVED=0; // Opaque custom colors never equal zero.
    private OriGramDecorColors(){}
    private static SharedPreferences prefs(){return ApplicationLoader.applicationContext.getSharedPreferences("origram_decor_colors",Context.MODE_PRIVATE);}
    private static int index(String key){for(int i=0;i<KEYS.length;i++)if(KEYS[i].equals(key))return i;throw new IllegalArgumentException(key);}
    private static void load(){if(loaded)return;SharedPreferences p=prefs();for(int i=0;i<KEYS.length;i++){String key=KEYS[i]; int legacy=p.getBoolean(key+"_custom",false)?CUSTOM:p.contains(key+"_custom")?ACCENT:DEFAULT; modes[i]=Math.max(DEFAULT,Math.min(CUSTOM,p.getInt(key+"_mode",legacy)));colors[i]=p.getInt(KEYS[i]+"_color",0);allSaved[i]=p.getBoolean(key+"_all_saved",false);}for(int i=0;i<SLOT_COUNT;i++)slots[i]=p.getInt("slot_"+i,0);rebuildPalette();loaded=true;}
    public static int accent(){return Theme.getColor(Theme.key_featuredStickers_addButton)|0xff000000;}
    public static int mode(String key){load();return modes[index(key)];}
    public static boolean isDefault(String key){return mode(key)==DEFAULT;}
    public static boolean isCustom(String key){return mode(key)==CUSTOM;}
    public static int lastColor(String key){load();int c=colors[index(key)];return c==0?accent():c|0xff000000;}
    public static int color(String key){return isCustom(key)?lastColor(key):accent();}
    private static void rebuildPalette(){
        int count=0;for(int c:slots)if(c!=0)count++;
        int[] next=new int[count];int i=0;for(int c:slots)if(c!=0)next[i++]=c;
        savedPalette=next;
    }
    public static int savedCount(){load();return savedPalette.length;}
    public static boolean usesSaved(String key){load();int i=index(key);return modes[i]==CUSTOM&&allSaved[i]&&savedPalette.length>0;}
    // Immutable snapshot: safe to hold in a cached avatar job or a frame.
    static int[] palette(String key){return usesSaved(key)?savedPalette:EMPTY;}
    static int pick(int[] palette,int seed,int fallback){
        if(palette.length==0)return fallback;
        int n=seed*0x45d9f3b;n=(n^(n>>>16))*0x45d9f3b;n^=n>>>16;
        return palette[(n&0x7fffffff)%palette.length];
    }
    public static int color(String key,int seed){return pick(palette(key),seed,color(key));}
    public static void applyAllSaved(String key){
        load();if(savedPalette.length==0)return;
        int i=index(key);modes[i]=CUSTOM;allSaved[i]=true;
        prefs().edit().putInt(key+"_mode",CUSTOM).putBoolean(key+"_custom",true).putBoolean(key+"_all_saved",true).apply();
        OriGramSnowEngine.invalidateDecorPalette();
    }
    public static void apply(String key,int color){load();int i=index(key);colors[i]=color|0xff000000;modes[i]=CUSTOM;allSaved[i]=false;prefs().edit().putInt(key+"_color",colors[i]).putInt(key+"_mode",CUSTOM).putBoolean(key+"_custom",true).putBoolean(key+"_all_saved",false).apply();OriGramSnowEngine.invalidateDecorPalette();}
    private static void setMode(String key,int mode){load();int i=index(key);modes[i]=mode;allSaved[i]=false;prefs().edit().putInt(key+"_mode",mode).putBoolean(key+"_custom",false).putBoolean(key+"_all_saved",false).apply();OriGramSnowEngine.invalidateDecorPalette();}
    public static void useDefault(String key){setMode(key,DEFAULT);}
    public static void useAccent(String key){setMode(key,ACCENT);}
    public static void usePreset(String key){useAccent(key);}
    public static int slot(int i){load();return slots[i];}
    public static void saveSlot(int i,int color){load();int c=color|0xff000000;for(int n=0;n<SLOT_COUNT;n++)if(slots[n]==c)return;slots[i]=c;prefs().edit().putInt("slot_"+i,c).apply();rebuildPalette();OriGramSnowEngine.invalidateDecorPalette();}
    public static void deleteSlot(int i){load();slots[i]=0;prefs().edit().remove("slot_"+i).apply();rebuildPalette();OriGramSnowEngine.invalidateDecorPalette();}
}
