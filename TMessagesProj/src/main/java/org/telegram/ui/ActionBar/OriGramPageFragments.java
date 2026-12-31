package org.telegram.ui.ActionBar;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RenderNode;
import android.os.Build;
import android.view.View;

import androidx.annotation.RequiresApi;

import java.util.ArrayList;

/**
 * Two reversible page effects, driven only by the navigation progress.
 * Geometry is created once per page; no physics simulation or per-frame snapshots.
 */
final class OriGramPageFragments {
    private static final int COLS = 4, ROWS = 6, SPOKES = 16;
    private final Paint imagePaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint facetPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix transform = new Matrix();
    private final Path target = new Path();
    private final float[] destination = new float[6];
    private final ArrayList<Facet> facets = new ArrayList<>();
    private PageImage image;
    private View owner;
    private int width, height;
    private boolean glass, left, captureFailed;
    private float impactX, impactY;
    private float[] vertices, moved;

    private interface PageImage {
        void draw(Canvas canvas);
    }

    @RequiresApi(29)
    private static final class HardwareImage implements PageImage {
        private final RenderNode node;

        HardwareImage(View page, int width, int height) {
            node = new RenderNode("OriGram transition page");
            node.setPosition(0, 0, width, height);
            node.setUseCompositingLayer(true, null);
            Canvas canvas = node.beginRecording();
            try {
                page.draw(canvas);
            } finally {
                node.endRecording();
            }
        }

        @Override public void draw(Canvas canvas) {
            canvas.drawRenderNode(node);
        }
    }

    private PageImage capture(View page, Canvas canvas) {
        if (Build.VERSION.SDK_INT >= 29 && canvas.isHardwareAccelerated()) {
            return new HardwareImage(page, width, height);
        }
        // Bound memory use for software rendering and older devices.
        float scale = Math.min(1f, 960f / Math.max(width, height));
        Bitmap bitmap = Bitmap.createBitmap(Math.max(1, Math.round(width * scale)),
                Math.max(1, Math.round(height * scale)), Bitmap.Config.ARGB_8888);
        Canvas recording = new Canvas(bitmap);
        recording.scale((float) bitmap.getWidth() / width, (float) bitmap.getHeight() / height);
        page.draw(recording);
        return output -> {
            int save = output.save();
            output.scale((float) width / bitmap.getWidth(), (float) height / bitmap.getHeight());
            output.drawBitmap(bitmap, 0, 0, imagePaint);
            output.restoreToCount(save);
        };
    }

    void clear() {
        owner = null;
        image = null;
        captureFailed = false;
        facets.clear();
        vertices = moved = null;
    }

    boolean draw(Canvas canvas, View page, float progress, boolean glass, boolean left, float touchY) {
        int w = page.getWidth(), h = page.getHeight();
        if (w <= 0 || h <= 0) return false;
        if (owner != page || width != w || height != h || this.glass != glass || this.left != left) {
            clear();
            owner = page;
            width = w;
            height = h;
            this.glass = glass;
            this.left = left;
            impactX = width * (left ? .32f : .68f);
            impactY = height * Math.max(.22f, Math.min(.78f, touchY));
            try {
                if (glass) makeGlass(); else makePaper();
                image = capture(page, canvas);
            } catch (RuntimeException | OutOfMemoryError error) {
                captureFailed = true;
                image = null;
            }
        }
        if (captureFailed || image == null) return false;
        int save = canvas.save();
        canvas.translate(page.getLeft(), page.getTop() + page.getTranslationY());
        if (glass) drawGlass(canvas, progress); else drawPaper(canvas, progress);
        canvas.restoreToCount(save);
        return true;
    }

    private static float noise(int n) {
        n = (n ^ (n >>> 16)) * 0x45d9f3b;
        n = (n ^ (n >>> 16)) * 0x45d9f3b;
        return ((n ^ (n >>> 16)) & 0x7fffffff) / 2147483647f;
    }

    private static float unit(float value) {
        return Math.max(0f, Math.min(1f, value));
    }

    private static float smooth(float value) {
        float t = unit(value);
        return t * t * (3f - 2f * t);
    }

    private void point(int index, float x, float y) {
        vertices[index * 2] = x;
        vertices[index * 2 + 1] = y;
    }

    private void triangle(int a, int b, int c) {
        facets.add(new Facet(a, b, c, vertices, facets.size()));
    }

    private void makePaper() {
        vertices = new float[(COLS + 1) * (ROWS + 1) * 2];
        moved = new float[vertices.length];
        for (int y = 0; y <= ROWS; y++) {
            for (int x = 0; x <= COLS; x++) {
                int i = y * (COLS + 1) + x;
                float px = x + (x == 0 || x == COLS ? 0f : (noise(i * 2 + 5) - .5f) * .52f);
                float py = y + (y == 0 || y == ROWS ? 0f : (noise(i * 2 + 6) - .5f) * .52f);
                point(i, width * px / COLS, height * py / ROWS);
            }
        }
        for (int y = 0; y < ROWS; y++) {
            for (int x = 0; x < COLS; x++) {
                int a = y * (COLS + 1) + x, b = a + 1, c = a + COLS + 1, d = c + 1;
                if ((x + y) % 2 == 0) {
                    triangle(a, b, d); triangle(a, d, c);
                } else {
                    triangle(a, b, c); triangle(b, d, c);
                }
            }
        }
    }

    private void makeGlass() {
        // A center and an irregular inner ring, plus the full rectangular perimeter.
        // Corners are explicit vertices so that no part of the page is lost at rest.
        vertices = new float[(1 + SPOKES * 2) * 2];
        point(0, impactX, impactY);
        int perSide = SPOKES / 4;
        for (int i = 0; i < SPOKES; i++) {
            int side = i / perSide, step = i % perSide;
            float t = (step + (step == 0 ? 0f : (noise(i + 81) - .5f) * .56f)) / perSide;
            float x, y;
            switch (side) {
                case 0: x = t * width; y = 0; break;
                case 1: x = width; y = t * height; break;
                case 2: x = (1f - t) * width; y = height; break;
                default: x = 0; y = (1f - t) * height; break;
            }
            float radius = .31f + noise(i + 271) * .36f;
            point(1 + i, impactX + (x - impactX) * radius, impactY + (y - impactY) * radius);
            point(1 + SPOKES + i, x, y);
        }
        for (int i = 0; i < SPOKES; i++) {
            int a = 1 + i, b = 1 + (i + 1) % SPOKES;
            int c = a + SPOKES, d = b + SPOKES;
            triangle(0, a, b);
            triangle(a, c, d);
            triangle(a, d, b);
        }
    }

    private void drawPaper(Canvas canvas, float p) {
        float fold = smooth(p);
        float disappear = 1f - smooth((p - .80f) / .20f);
        float radius = (1f - .87f * fold) * disappear;
        float centerX = width * (.5f + (left ? .08f : -.08f) * fold);
        float centerY = height * (.5f + .12f * fold);
        for (int i = 0; i < vertices.length; i += 2) {
            int vertex = i / 2;
            float x = vertices[i] - width * .5f, y = vertices[i + 1] - height * .5f;
            float wiggleX = (noise(vertex * 2 + 301) - .5f) * width * .43f * fold;
            float wiggleY = (noise(vertex * 2 + 302) - .5f) * height * .32f * fold;
            moved[i] = centerX + (x + wiggleX) * radius;
            moved[i + 1] = centerY + (y + wiggleY) * radius;
        }
        facetPaint.setStyle(Paint.Style.FILL);
        for (Facet facet : facets) {
            for (int i = 0; i < 3; i++) {
                destination[2 * i] = moved[2 * facet.indices[i]];
                destination[2 * i + 1] = moved[2 * facet.indices[i] + 1];
            }
            if (!transform.setPolyToPoly(facet.source, 0, destination, 0, 3)) continue;
            target.rewind();
            target.moveTo(destination[0], destination[1]);
            target.lineTo(destination[2], destination[3]);
            target.lineTo(destination[4], destination[5]);
            target.close();
            int save = canvas.save();
            canvas.clipPath(target);
            canvas.concat(transform);
            image.draw(canvas);
            canvas.restoreToCount(save);
            // Alternating highlights and shadows suggest creases in the same paper.
            int alpha = Math.round(fold * (22f + 92f * Math.abs(facet.shade)));
            facetPaint.setColor((alpha << 24) | (facet.shade > 0 ? 0xffffff : 0));
            canvas.drawPath(target, facetPaint);
        }
    }

    private void drawGlass(Canvas canvas, float p) {
        float crack = smooth(p / .16f);
        float travel = smooth((p - .09f) / .91f);
        float shrink = 1f - smooth((p - .72f) / .28f);
        facetPaint.setStyle(Paint.Style.STROKE);
        facetPaint.setStrokeWidth(Math.max(1f, width / 650f));
        for (Facet facet : facets) {
            float dx = facet.cx - impactX, dy = facet.cy - impactY;
            float length = Math.max(.01f, (float) Math.hypot(dx / width, dy / height));
            float drift = .30f + facet.speed * .84f;
            float moveX = dx / length * drift * travel;
            float moveY = dy / length * drift * travel + height * .38f * travel * travel;
            float scale = (1f - .25f * travel) * shrink;
            if (scale <= .001f) continue;
            int save = canvas.save();
            canvas.translate(moveX, moveY);
            canvas.rotate(facet.shade * 64f * travel, facet.cx, facet.cy);
            canvas.scale(scale, scale, facet.cx, facet.cy);
            int clipped = canvas.save();
            canvas.clipPath(facet.path);
            image.draw(canvas);
            canvas.restoreToCount(clipped);
            facetPaint.setColor((Math.round(115f * crack * (1f - .6f * travel)) << 24) | 0xffffff);
            canvas.drawPath(facet.path, facetPaint);
            canvas.restoreToCount(save);
        }
        facetPaint.setStyle(Paint.Style.FILL);
    }

    private static final class Facet {
        final int[] indices;
        final float[] source = new float[6];
        final Path path = new Path();
        final float cx, cy, shade, speed;

        Facet(int a, int b, int c, float[] points, int index) {
            indices = new int[] {a, b, c};
            for (int i = 0; i < 3; i++) {
                source[i * 2] = points[indices[i] * 2];
                source[i * 2 + 1] = points[indices[i] * 2 + 1];
            }
            path.moveTo(source[0], source[1]);
            path.lineTo(source[2], source[3]);
            path.lineTo(source[4], source[5]);
            path.close();
            cx = (source[0] + source[2] + source[4]) / 3f;
            cy = (source[1] + source[3] + source[5]) / 3f;
            shade = noise(index + 551) * 2f - 1f;
            speed = noise(index + 919);
        }
    }
}
