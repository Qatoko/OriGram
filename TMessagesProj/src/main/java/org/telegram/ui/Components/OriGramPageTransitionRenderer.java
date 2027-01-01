package org.telegram.ui.Components;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.view.View;
import androidx.core.graphics.ColorUtils;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.Theme;
import static org.telegram.messenger.AndroidUtilities.dp;

/** Shared live-page drawing for stack and main-tab transitions. */
public final class OriGramPageTransitionRenderer {
    public interface Drawer {
        boolean draw(Canvas canvas, View child, long drawingTime);
    }

    private final Path liquidRevealPath = new Path();
    private final Path bookFront = new Path(), bookFold = new Path(), bookShadow = new Path();
    private final Paint bookPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix bookGeometry = new Matrix(), bookShaderMatrix = new Matrix();
    private final LinearGradient bookShadowShader = new LinearGradient(0f, 0f, 1f, 0f,
            new int[]{0x00000000, 0x16000000, 0x55000000}, new float[]{0f, .55f, 1f}, Shader.TileMode.CLAMP);
    private LinearGradient bookFoldShader;
    private int bookPaperColor;
    private boolean drawBookBackChild(Canvas canvas, View child, long drawingTime, int width, View front, float progress, boolean predictiveBackLeft,
                                     float touch, float height, float left, Drawer drawer) {
        if (child != front) {
            // The destination is already in its final position underneath the paper.
            canvas.translate(-child.getTranslationX(), 0f);
            return drawer.draw(canvas, child, drawingTime);
        }
        if (progress <= .0001f) {
            canvas.translate(-child.getTranslationX(),0f);
            return drawer.draw(canvas, child, drawingTime);
        }
        if (progress >= .9999f || height <= 0f) return false;

        // Work in edge-relative coordinates; mirror geometry, never the text.
        float fold = width * progress;
        float room = Math.min(fold, width - fold);
        float tilt = Math.min(dp(42), room * .24f) * (1f - 2f * touch);
        float bow = Math.min(dp(28), room * .22f);
        float top = fold + tilt, bottom = fold - tilt, control = fold - bow;
        float band = Math.min(dp(110), Math.min(fold * .82f, (width - Math.max(top, bottom)) * .90f));
        float shadow = Math.min(dp(42), room * .6f);
        bookFront.rewind();
        bookFront.moveTo(top, 0);
        bookFront.quadTo(control, height * .5f, bottom, height);
        bookFront.lineTo(width, height);
        bookFront.lineTo(width, 0);
        bookFront.close();

        bookShadow.rewind();
        bookShadow.moveTo(top, 0);
        bookShadow.quadTo(control, height * .5f, bottom, height);
        bookShadow.lineTo(bottom - shadow, height);
        bookShadow.quadTo(control - shadow, height * .5f, top - shadow, 0);
        bookShadow.close();

        bookFold.rewind();
        bookFold.moveTo(top, 0);
        bookFold.quadTo(control, height * .5f, bottom, height);
        bookFold.lineTo(bottom + band, height);
        bookFold.quadTo(control + band + bow * .45f, height * .5f, top + band, 0);
        bookFold.close();

        // Shadow falls onto the newly revealed page, behind the turned leaf.
        int save = canvas.save();
        canvas.translate(predictiveBackLeft ? left : left + width, 0);
        if (!predictiveBackLeft) canvas.scale(-1f, 1f);
        bookShaderMatrix.setScale(Math.max(1f, Math.abs(tilt) * 2f + bow + shadow), 1f);
        bookShaderMatrix.postTranslate(fold - Math.abs(tilt) - bow - shadow, 0f);
        bookShadowShader.setLocalMatrix(bookShaderMatrix);
        bookPaint.setShader(bookShadowShader);
        canvas.drawPath(bookShadow, bookPaint);
        canvas.restoreToCount(save);

        // Only the still-front-facing part of the current live screen is drawn.
        bookGeometry.setScale(predictiveBackLeft ? 1f : -1f, 1f);
        bookGeometry.postTranslate(predictiveBackLeft ? left : left + width, 0f);
        bookFront.transform(bookGeometry);
        save = canvas.save();
        canvas.clipPath(bookFront);
        canvas.translate(-child.getTranslationX(), 0f);
        boolean drawn = drawer.draw(canvas, child, drawingTime);
        canvas.restoreToCount(save);

        // The reverse of the curling leaf is a theme-colored surface.
        // A shaded ridge and soft curved boundary communicate its bending.
        if (band > .5f) {
            int paper = Theme.getColor(Theme.key_windowBackgroundWhite);
            if (bookFoldShader == null || bookPaperColor != paper) {
                bookPaperColor = paper;
                bookFoldShader = new LinearGradient(0f, 0f, 1f, 0f,
                        new int[]{ColorUtils.blendARGB(paper, Color.BLACK, .23f),
                                ColorUtils.blendARGB(paper, Color.WHITE, .16f),
                                ColorUtils.blendARGB(paper, Color.WHITE, .035f),
                                ColorUtils.blendARGB(paper, Color.BLACK, .20f)},
                        new float[]{0f, .24f, .70f, 1f}, Shader.TileMode.CLAMP);
            }
            save = canvas.save();
            canvas.translate(predictiveBackLeft ? left : left + width, 0);
            if (!predictiveBackLeft) canvas.scale(-1f, 1f);
            bookShaderMatrix.setScale(Math.max(1f, band + Math.abs(tilt) * 2f + bow), 1f);
            bookShaderMatrix.postTranslate(fold - Math.abs(tilt) - bow, 0f);
            bookFoldShader.setLocalMatrix(bookShaderMatrix);
            bookPaint.setShader(bookFoldShader);
            canvas.drawPath(bookFold, bookPaint);
            canvas.restoreToCount(save);
        }
        bookPaint.setShader(null);
        return drawn;
    }

    private final Matrix pagePerspectiveMatrix = new Matrix();
    private final Path pageRoundedPath = new Path();
    private final float[] pageSourceCorners = new float[8], pageTargetCorners = new float[8];

    /** Project two neighboring cube faces, or independent floating screens, without snapshots. */
    private boolean drawSpatialPageChild(Canvas canvas, View child, long drawingTime, int width,
                                         boolean top, float p, float direction, boolean cube, Drawer drawer) {
        final float left = child.getLeft(), right = child.getRight();
        final float upper = child.getTop(), lower = child.getBottom();
        final float cx = (left + right) * .5f, cy = (upper + lower) * .5f;
        final float halfWidth = (right - left) * .5f, halfHeight = (lower - upper) * .5f;
        if (halfWidth <= 0f || halfHeight <= 0f) return false;
        if (!top) canvas.drawColor(Theme.getColor(Theme.key_windowBackgroundGray));
        final float movement = top ? p : 1f - p;
        if (movement >= .9999f) return false;
        if (movement <= .0001f) {
            canvas.translate(-child.getTranslationX(), 0f);
            return drawer.draw(canvas, child, drawingTime);
        }

        final float angle = cube ? (float) (Math.PI * .5 * p)
                : (float) Math.toRadians(18f * Math.min(1f, 2f * movement) * (top ? 1f : -1f));
        final float cos = (float) Math.cos(angle), sin = (float) Math.sin(angle);
        final float distance = width * 2.4f;
        final float scale = cube ? 1f : 1f - .20f * Math.min(1f, movement * 2f);
        final float shift = cube ? 0f : direction * width * (top ? p : -(1f - p));
        // A face facing away from the camera must not paint over its neighbor.
        if (cube && (top ? cos : sin) * (distance + halfWidth) <= halfWidth) return false;
        for (int i = 0; i < 4; i++) {
            final float x = i == 0 || i == 3 ? -halfWidth : halfWidth;
            final float y = i < 2 ? -halfHeight : halfHeight;
            pageSourceCorners[2 * i] = cx + x;
            pageSourceCorners[2 * i + 1] = cy + y;
            final float u = x * direction;
            final float px, z;
            if (cube) {
                px = top ? u * cos + halfWidth * sin : -halfWidth * cos + u * sin;
                z = top ? -u * sin + halfWidth * cos : halfWidth * sin + u * cos;
            } else {
                px = u * scale * cos;
                z = -u * scale * sin;
            }
            final float perspective = distance / (distance + (cube ? halfWidth : 0f) - z);
            pageTargetCorners[2 * i] = cx + shift + direction * px * perspective;
            pageTargetCorners[2 * i + 1] = cy + y * scale * perspective;
        }
        pagePerspectiveMatrix.reset();
        if (!pagePerspectiveMatrix.setPolyToPoly(pageSourceCorners, 0, pageTargetCorners, 0, 4)) return false;
        canvas.concat(pagePerspectiveMatrix);
        if (!cube) {
            final float radius = Math.min(dp(28) * Math.min(1f, movement * 4f), Math.min(halfWidth, halfHeight));
            pageRoundedPath.rewind();
            pageRoundedPath.addRoundRect(left, upper, right, lower, radius, radius, Path.Direction.CW);
            canvas.clipPath(pageRoundedPath);
        }
        canvas.translate(-child.getTranslationX(), 0f);
        return drawer.draw(canvas, child, drawingTime);
    }

    public boolean draw(Canvas canvas, View child, long drawingTime, int width, int layoutWidth, int height,
                        View front, int style, float progress, boolean predictiveBackLeft, float touch,
                        float liquidOriginX, float liquidOriginY, float left, Drawer drawer) {
        final float p = Utilities.clamp01(progress);
        if (style == SharedConfig.BACK_BOOK) {
            return drawBookBackChild(canvas, child, drawingTime, width, front, p, predictiveBackLeft, touch, height, left, drawer);
        }
        final boolean top = child == front;
        if (top && p >= .9999f) return false;
        final float direction = predictiveBackLeft ? 1f : -1f;
        final boolean depthFade = style == SharedConfig.BACK_DEPTH && top && p > .0001f;
        if (style == SharedConfig.BACK_CUBE || style == SharedConfig.BACK_SPACE) {
            return drawSpatialPageChild(canvas, child, drawingTime, width, top, p, direction, style == SharedConfig.BACK_CUBE, drawer);
        }
        if (style == SharedConfig.BACK_TELEGRAM) {
            canvas.translate(direction * width * (top ? p : -(1f - p)), 0f);
        } else if (style == SharedConfig.BACK_PARALLAX) {
            canvas.translate(direction * width * (top ? p : -.28f * (1f - p)), 0f);
        } else if (style == SharedConfig.BACK_VERTICAL) {
            canvas.translate(0f, top ? height * p : 0f);
        } else if (style == SharedConfig.BACK_DEPTH) {
            if (depthFade) {
                canvas.saveLayerAlpha(0, 0, layoutWidth, height, Math.round(255f * (1f - p)));
            }
            final float scale = top ? 1f + .10f * p : .90f + .10f * p;
            canvas.scale(scale, scale, child.getLeft() + child.getWidth() * .5f,
                    child.getTop() + child.getHeight() * .5f);
        } else if (style == SharedConfig.BACK_LIQUID && top && p > .0001f) {
            final float x = layoutWidth * liquidOriginX;
            final float y = height * liquidOriginY;
            final float radius = (float) Math.hypot(Math.max(x, layoutWidth - x),
                    Math.max(y, height - y)) * (1f - p);
            liquidRevealPath.rewind();
            liquidRevealPath.addCircle(x, y, radius, Path.Direction.CW);
            canvas.clipPath(liquidRevealPath);
        }
        // Cancel the physical swipe translation in child space, after scaling.
        canvas.translate(-child.getTranslationX(), 0f);
        final boolean drawn = drawer.draw(canvas, child, drawingTime);
        if (depthFade) canvas.restore();
        return drawn;
    }

}
