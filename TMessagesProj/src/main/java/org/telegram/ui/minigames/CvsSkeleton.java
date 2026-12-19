package org.telegram.ui.minigames;

/** Small reusable, allocation-free 2D rig. A parent always precedes its children. */
final class CvsSkeleton {
    static final class Pose {
        final float[] x, y, angle;
        Pose(int count) {
            x = new float[count];
            y = new float[count];
            angle = new float[count];
        }
        void set(int i, float tx, float ty, float degrees) {
            x[i] = tx;
            y[i] = ty;
            angle[i] = degrees;
        }
    }

    private final int[] parent;
    private final float[] cos, sin;
    final float[] worldX, worldY, worldAngle;

    CvsSkeleton(int... parents) {
        parent = parents.clone();
        int n = parents.length;
        cos = new float[n];
        sin = new float[n];
        worldX = new float[n];
        worldY = new float[n];
        worldAngle = new float[n];
        for (int i = 0; i < n; i++) {
            if (parent[i] < -1 || parent[i] >= i) throw new IllegalArgumentException("Invalid bone parent");
        }
    }

    void resolve(Pose pose) {
        for (int i = 0; i < parent.length; i++) {
            int p = parent[i];
            if (p < 0) {
                worldX[i] = pose.x[i];
                worldY[i] = pose.y[i];
                worldAngle[i] = pose.angle[i];
            } else {
                worldX[i] = worldX[p] + cos[p] * pose.x[i] - sin[p] * pose.y[i];
                worldY[i] = worldY[p] + sin[p] * pose.x[i] + cos[p] * pose.y[i];
                worldAngle[i] = worldAngle[p] + pose.angle[i];
            }
            double radians = Math.toRadians(worldAngle[i]);
            cos[i] = (float) Math.cos(radians);
            sin[i] = (float) Math.sin(radians);
        }
    }

    static float clamp01(float t) { return Math.max(0f, Math.min(1f, t)); }

    static float ease(float t) {
        t = clamp01(t);
        return t * t * (3f - 2f * t);
    }

    static float lerp(float a, float b, float t) { return a + (b - a) * t; }

    static float angleLerp(float a, float b, float t) {
        float delta = ((b - a + 180f) % 360f + 360f) % 360f - 180f;
        return a + delta * t;
    }

    static void blend(Pose a, Pose b, float t, Pose out) {
        t = clamp01(t);
        for (int i = 0; i < out.x.length; i++) {
            out.set(i, lerp(a.x[i], b.x[i], t), lerp(a.y[i], b.y[i], t),
                    angleLerp(a.angle[i], b.angle[i], t));
        }
    }
}
