package org.telegram.messenger;

import android.content.res.Resources;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;
import java.io.InputStream;

/**
 * Intercept only mapped drawable IDs. Delegate the actual loads to the framework's
 * original Resources instance, including theme and density, without recursive remapping.
 */
@SuppressWarnings("deprecation")
public final class OriGramIconResources extends Resources {
    private final Resources base;

    private OriGramIconResources(Resources base) {
        super(base.getAssets(), base.getDisplayMetrics(), base.getConfiguration());
        this.base = base;
    }

    static Resources unwrap(Resources resources) {
        return resources instanceof OriGramIconResources ? ((OriGramIconResources) resources).base : resources;
    }

    public static OriGramIconResources wrap(Resources base, OriGramIconResources previous) {
        if (base instanceof OriGramIconResources) {
            return (OriGramIconResources) base;
        }
        if (previous != null && previous.base == base
                && previous.getConfiguration().equals(base.getConfiguration())
                && previous.getDisplayMetrics().densityDpi == base.getDisplayMetrics().densityDpi
                && previous.getDisplayMetrics().widthPixels == base.getDisplayMetrics().widthPixels
                && previous.getDisplayMetrics().heightPixels == base.getDisplayMetrics().heightPixels) {
            return previous;
        }
        return new OriGramIconResources(base);
    }

    @Override
    public Drawable getDrawable(int id) throws NotFoundException {
        return getDrawableForDensity(id, 0, null);
    }

    @Override
    public Drawable getDrawable(int id, Theme theme) throws NotFoundException {
        return getDrawableForDensity(id, 0, theme);
    }

    @Override
    public Drawable getDrawableForDensity(int id, int density) throws NotFoundException {
        return getDrawableForDensity(id, density, null);
    }

    @Override
    public Drawable getDrawableForDensity(int id, int density, Theme theme) throws NotFoundException {
        OriGramIconPacks.Selection selection = OriGramIconPacks.active();
        Drawable fallback = base.getDrawableForDensity(OriGramIconPacks.resolve(base, id, selection), density, theme);
        return OriGramCustomIconPack.overlay(base, id, fallback, selection.custom);
    }

    @Override
    public InputStream openRawResource(int id) throws NotFoundException {
        return openRawResource(id, new TypedValue());
    }

    @Override
    public InputStream openRawResource(int id, TypedValue value) throws NotFoundException {
        return base.openRawResource(OriGramIconPacks.resolve(base, id), value);
    }
}
