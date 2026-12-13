package org.telegram.messenger;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.util.SparseIntArray;

/** Built-in packs only. Stable source IDs are resolved once; absent mappings are identity. */
public final class OriGramIconPacks {
    public static final int NATIVE = 0;
    public static final int TABLER = 1;
    private static final String PREFS = "origram_icon_packs";
    private static final String KEY = "selected_pack";
    private static volatile int selectedPack = TABLER;
    private static volatile int requestedPack = TABLER;
    private static volatile Maps maps;

    private OriGramIconPacks() {}

    public static void initialize(Context context) {
        int value = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY, TABLER);
        selectedPack = requestedPack = value == NATIVE ? NATIVE : TABLER;
    }

    public static int getSelectedPack() {
        return selectedPack;
    }

    public static int getRequestedPack() {
        return requestedPack;
    }

    /** Apply on next process launch, not to an already populated Drawable cache. */
    public static void setSelectedPack(Context context, int pack) {
        if (pack != NATIVE && pack != TABLER) {
            throw new IllegalArgumentException("Unknown icon pack: " + pack);
        }
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        prefs.edit().putInt(KEY, pack).apply();
        requestedPack = pack;
    }

    static int resolve(Resources base, int id) {
        if (id == 0) return 0;
        Maps current = maps;
        if (current == null) {
            synchronized (OriGramIconPacks.class) {
                current = maps;
                if (current == null) {
                    current = new Maps(base);
                    maps = current;
                }
            }
        }
        return (selectedPack == NATIVE ? current.nativeMap : current.tablerMap).get(id, id);
    }

    private static final class Maps {
        final SparseIntArray nativeMap;
        final SparseIntArray tablerMap;

        Maps(Resources res) {
            String packageName = res.getResourcePackageName(R.array.origram_icon_pack_native_map);
            nativeMap = read(res, packageName, R.array.origram_icon_pack_native_map);
            int generated = res.getIdentifier("origram_icon_pack_tabler_map", "array", packageName);
            tablerMap = read(res, packageName, generated);
        }
    }

    private static SparseIntArray read(Resources res, String packageName, int arrayId) {
        SparseIntArray result = new SparseIntArray();
        if (arrayId == 0) return result;
        TypedArray array = res.obtainTypedArray(arrayId);
        try {
            for (int i = 0; i + 1 < array.length(); i += 2) {
                String name = array.getString(i);
                if (name == null) continue;
                int source = res.getIdentifier(name, "drawable", packageName);
                int target = array.getResourceId(i + 1, 0);
                if (source != 0 && target != 0 && source != target) {
                    result.put(source, target);
                }
            }
        } finally {
            array.recycle();
        }
        return result;
    }
}
