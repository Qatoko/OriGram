package org.telegram.messenger;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.util.SparseIntArray;

/** Resolve stable drawable IDs for the pack active in this process. */
public final class OriGramIconPacks {
    public static final int NATIVE = 0;
    public static final int TABLER = 1;
    // ID 2 is reserved for a retired pack.
    public static final int SOLAR = 3;
    private static final String PREFS = "origram_icon_packs";
    private static final String KEY = "selected_pack";
    private static volatile Selection active = new Selection(NATIVE, OriGramCustomIconPack.Prepared.empty());
    public static final class Selection {
        final int pack;
        final OriGramCustomIconPack.Prepared custom;
        Selection(int pack, OriGramCustomIconPack.Prepared custom) {
            this.pack = pack;
            this.custom = custom;
        }
    }

    static Selection active() { return active; }

    /** Worker thread: prepare both parts of the mapping before publishing either. */
    public static Selection prepare(Context context) {
        int pack = requestedPack;
        Resources resources = OriGramIconResources.unwrap(context.getResources());
        mapsFor(resources, pack);
        return new Selection(pack, OriGramCustomIconPack.prepare(context));
    }

    public static boolean matches(Selection selection) {
        return selection != null && selection.pack == requestedPack
                && selection.custom.generations.equals(OriGramCustomIconPack.requestedGenerations());
    }

    /** UI thread: every subsequent resource lookup observes the same combined generation. */
    public static Selection publish(Selection selection) {
        Selection previous = active;
        active = selection;
        return previous;
    }

    public static boolean pending() {
        return !matches(active);
    }
    private static volatile int requestedPack = NATIVE;
    // IDs are stable for the process. Cache the three maps independently, including previews.
    private static final java.util.concurrent.atomic.AtomicReferenceArray<Maps> maps =
            new java.util.concurrent.atomic.AtomicReferenceArray<>(SOLAR + 1);

    private OriGramIconPacks() {}

    public static void initialize(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        int value = prefs.getInt(KEY, NATIVE);
        if (!validPack(value)) {
            value = NATIVE;
            prefs.edit().putInt(KEY, value).apply();
        }
        requestedPack = value;
        active = new Selection(value, OriGramCustomIconPack.initialize(context));
    }

    private static boolean validPack(int pack) {
        return pack == NATIVE || pack == TABLER || pack == SOLAR;
    }

    public static int getSelectedPack() {
        return active.pack;
    }

    public static int getRequestedPack() {
        return requestedPack;
    }

    /** Persist the requested choice. Apply explicitly from the preview editor. */
    public static void setSelectedPack(Context context, int pack) {
        if (!validPack(pack)) {
            throw new IllegalArgumentException("Unknown icon pack: " + pack);
        }
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        prefs.edit().putInt(KEY, pack).apply();
        requestedPack = pack;
    }

    static int resolve(Resources base, int id) {
        return resolve(base, id, active);
    }

    static int resolve(Resources base, int id, Selection selection) {
        if (id == 0) return 0;
        return mapsFor(base, selection.pack).replacements.get(id, id);
    }

    private static Maps mapsFor(Resources base, int pack) {
        Maps current = maps.get(pack);
        if (current != null) return current;
        synchronized (maps) {
            current = maps.get(pack);
            if (current == null) {
                current = new Maps(base, pack);
                maps.set(pack, current);
            }
            return current;
        }
    }

    static int nativePreviewId(Resources base, int id) {
        return mapsFor(base, NATIVE).replacements.get(id, id);
    }

    static int[] previewIds(Resources base, int[] ids) {
        Maps preview = mapsFor(base, requestedPack);
        int[] result = new int[ids.length];
        for (int i = 0; i < ids.length; i++) result[i] = preview.replacements.get(ids[i], ids[i]);
        return result;
    }

    private static final class Maps {
        final SparseIntArray replacements = new SparseIntArray();

        Maps(Resources res, int pack) {
            String packageName = res.getResourcePackageName(R.array.origram_icon_pack_native_map);
            if (pack != TABLER) {
                read(res, packageName, R.array.origram_icon_pack_native_map, replacements);
            }
            switch (pack) {
                case TABLER:
                    read(res, packageName, R.array.origram_icon_pack_builtin_tabler_map, replacements);
                    readExtended(res, packageName, "tabler", replacements);
                    break;
                case SOLAR:
                    read(res, packageName, R.array.origram_icon_pack_builtin_solar_map, replacements);
                    readExtended(res, packageName, "solar", replacements);
                    break;
            }
        }
    }

    private static void readExtended(Resources res, String packageName, String pack, SparseIntArray result) {
        int id = res.getIdentifier("origram_icon_pack_extended_" + pack + "_map", "array", packageName);
        read(res, packageName, id, result);
    }

    private static void read(Resources res, String packageName, int arrayId, SparseIntArray result) {
        if (arrayId == 0) return;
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
    }
}
