package org.telegram.utils.grid;

/**
 * A grid cell a zoom draws scaled (see GridZoomController): its picture follows the scale, its marks (a check box, a
 * label) follow the cell's overlay sizing policy and stay anchored to its edges.
 */
public interface GridZoomCell {

    /**
     * The scale the cell is drawn at (1 for none) and an optional legacy mark scale (1 for its own).
     */
    void setZoomScale(float scale, float markScale);
}
