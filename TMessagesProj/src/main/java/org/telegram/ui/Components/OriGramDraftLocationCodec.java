package org.telegram.ui.Components;

import org.telegram.tgnet.SerializedData;
import java.util.Locale;

/** An explicitly chosen static map pin, not a GPS history or a live sharing session. */
final class OriGramDraftLocationCodec {
    static final int VERSION = 1;

    static final class Point {
        final double lat, lon;
        Point(double lat, double lon) {
            if (!valid(lat, lon)) throw new IllegalArgumentException("Invalid map point");
            this.lat = lat;
            this.lon = lon;
        }

        String label() {
            return String.format(Locale.US, "%.6f, %.6f", lat, lon);
        }
    }

    static boolean valid(double lat, double lon) {
        return !Double.isNaN(lat) && !Double.isInfinite(lat)
                && !Double.isNaN(lon) && !Double.isInfinite(lon)
                && lat >= -90 && lat <= 90 && lon >= -180 && lon <= 180;
    }

    static byte[] encode(Point point) {
        SerializedData out = new SerializedData();
        try {
            out.writeInt32(VERSION);
            out.writeDouble(point.lat);
            out.writeDouble(point.lon);
            return out.toByteArray();
        } finally { out.cleanup(); }
    }

    static Point decode(byte[] payload) {
        if (payload == null || payload.length != 20) throw new IllegalArgumentException("Invalid map draft");
        SerializedData in = new SerializedData(payload);
        try {
            if (in.readInt32(true) != VERSION) throw new IllegalArgumentException("Unknown map draft version");
            return new Point(in.readDouble(true), in.readDouble(true));
        } finally { in.cleanup(); }
    }

    private OriGramDraftLocationCodec() {}
}
