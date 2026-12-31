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
    private static final boolean[] custom=new boolean[KEYS.length];
    private static boolean loaded;
    private OriGramDecorColors(){}
    private static SharedPreferences prefs(){return ApplicationLoader.applicationContext.getSharedPreferences("origram_decor_colors",Context.MODE_PRIVATE);}
    private static int index(String key){for(int i=0;i<KEYS.length;i++)if(KEYS[i].equals(key))return i;throw new IllegalArgumentException(key);}
    private static void load(){if(loaded)return;SharedPreferences p=prefs();for(int i=0;i<KEYS.length;i++){custom[i]=p.getBoolean(KEYS[i]+"_custom",false);colors[i]=p.getInt(KEYS[i]+"_color",0);}for(int i=0;i<SLOT_COUNT;i++)slots[i]=p.getInt("slot_"+i,0);loaded=true;}
    public static int accent(){return Theme.getColor(Theme.key_featuredStickers_addButton)|0xff000000;}
    public static boolean isCustom(String key){load();return custom[index(key)];}
    public static int lastColor(String key){load();int c=colors[index(key)];return c==0?accent():c|0xff000000;}
    public static int color(String key){return isCustom(key)?lastColor(key):accent();}
    public static void apply(String key,int color){load();int i=index(key);colors[i]=color|0xff000000;custom[i]=true;prefs().edit().putInt(key+"_color",colors[i]).putBoolean(key+"_custom",true).apply();OriGramSnowEngine.invalidateWeatherHosts();}
    public static void usePreset(String key){load();int i=index(key);custom[i]=false;prefs().edit().putBoolean(key+"_custom",false).apply();OriGramSnowEngine.invalidateWeatherHosts();}
    public static int slot(int i){load();return slots[i];}
    public static void saveSlot(int i,int color){load();int c=color|0xff000000;for(int n=0;n<SLOT_COUNT;n++)if(slots[n]==c)return;slots[i]=c;prefs().edit().putInt("slot_"+i,c).apply();}
    public static void deleteSlot(int i){load();slots[i]=0;prefs().edit().remove("slot_"+i).apply();}
}
