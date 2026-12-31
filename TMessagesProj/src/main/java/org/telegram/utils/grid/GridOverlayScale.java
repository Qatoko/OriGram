package org.telegram.utils.grid;

/** Shared, density-independent sizing for media grid overlays. */
public final class GridOverlayScale {
    private GridOverlayScale() {}

    /** Preserve native size at the reference width, with bounded growth and shrinkage. */
    public static float forCell(float cellWidth, float referenceWidth) {
        if (cellWidth <= 0f || referenceWidth <= 0f) return 1f;
        return Math.max(.60f, Math.min(1.45f, cellWidth / referenceWidth));
    }

    /** A complete overlay, including its edge margins, must fit in the displayed cell. */
    public static float fit(float desired, float cellWidth, float naturalWidth) {
        if (cellWidth <= 0f || naturalWidth <= 0f) return desired;
        return Math.min(desired, cellWidth / naturalWidth);
    }
}
