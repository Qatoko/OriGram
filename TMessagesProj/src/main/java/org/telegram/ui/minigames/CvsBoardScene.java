package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Perspective and depth prototype. No combat or chat data yet. */
final class CvsBoardScene implements OriGramGameView.Scene {
    private final CvsBoardGeometry board = new CvsBoardGeometry();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final CvsSpammerRenderer spammer = new CvsSpammerRenderer();
    private final CvsEffectRenderer effects = new CvsEffectRenderer();
    private final int[][] placed = new int[CvsBoardGeometry.ROWS][CvsBoardGeometry.COLS];
    private final CvsRoster.Fighter[] team;
    private final CvsFighterAvatar avatar = new CvsFighterAvatar();
    private int activeFighter;
    private float previousTime;
    private float time;
    private int selected = -1;

    CvsBoardScene(CvsRoster.Fighter[] team) {
        this.team = team.clone();
        for (int[] row : placed) java.util.Arrays.fill(row, -1);
    }

    void setActiveFighter(int index) {
        if (index >= 0 && index < team.length) activeFighter = index;
    }

    @Override public void step(float seconds) {
        previousTime = time;
        time += seconds;
        // Keep floats bounded. All demo movement cycles are 10 seconds.
        if (time >= 10f) {
            time -= 10f;
            previousTime -= 10f;
        }
    }

    private void color(int value) {
        paint.setColor(value);
        paint.setStyle(Paint.Style.FILL);
    }

    private void tile(Canvas canvas, float left, float top, float right, float bottom, int fill) {
        path.rewind();
        path.moveTo(board.x(left, top), board.y(top));
        path.lineTo(board.x(right, top), board.y(top));
        path.lineTo(board.x(right, bottom), board.y(bottom));
        path.lineTo(board.x(left, bottom), board.y(bottom));
        path.close();
        color(fill);
        canvas.drawPath(path, paint);
    }

    @Override public void draw(Canvas canvas, int width, int height, float interpolation) {
        canvas.drawColor(0xff14191e);
        if (width <= 0 || height <= 0) return;
        board.resize(width, height);
        int save = canvas.save();
        canvas.translate(board.offsetX(), board.offsetY());
        canvas.scale(board.scale(), board.scale());
        canvas.clipRect(0, 0, CvsBoardGeometry.DESIGN_WIDTH, CvsBoardGeometry.DESIGN_HEIGHT);

        color(0xff1a2529);
        canvas.drawRect(0, 0, 1000, 420, paint);
        color(0xff202f35);
        canvas.drawRoundRect(45, 37, 955, 89, 15, 15, paint);
        // Flat, slightly raised chat-lane platform rather than a top-down grid.
        tile(canvas, -.10f, -.06f, 9.10f, 5.12f, 0xff101c20);
        for (int row = 0; row < CvsBoardGeometry.ROWS; row++) {
            for (int col = 0; col < CvsBoardGeometry.COLS; col++) {
                int fill = ((row + col) & 1) == 0 ? 0xff2b4543 : 0xff263c3c;
                if (selected == row * CvsBoardGeometry.COLS + col) fill = 0xff456b5c;
                tile(canvas, col + .018f, row + .027f, col + .982f, row + .973f, fill);
            }
            // Reserved position for the future one-use anti-spam device.
            float y = board.y(row + .70f);
            float x = board.x(-.55f, row + .70f);
            color(0xff39494d);
            canvas.drawRoundRect(x - 21, y - 28, x + 21, y + 5, 7, 7, paint);
            color(0xff90a4ae);
            canvas.drawRect(x - 9, y - 18, x + 9, y - 13, paint);
        }
        float renderTime = previousTime + (time - previousTime) * Math.max(0, Math.min(1, interpolation));
        // Painter order: far lanes first. Same-depth actors are ordered by X.
        for (int row = 0; row < CvsBoardGeometry.ROWS; row++) {
            float depth = row + .72f;
            float phase = CvsWalkTrack.phase(renderTime + row * 1.7f);
            float travel = CvsWalkTrack.distance(phase);
            float enemyX = 9.7f - travel;
            boolean enemyDrawn = false;
            for (int col = 0; col < CvsBoardGeometry.COLS; col++) {
                if (!enemyDrawn && enemyX < col + .5f) {
                    drawEnemy(canvas, enemyX, depth, phase, travel);
                    enemyDrawn = true;
                }
                if (placed[row][col] >= 0) drawDefender(canvas, col + .5f, depth, renderTime, team[placed[row][col]]);
            }
            if (!enemyDrawn) drawEnemy(canvas, enemyX, depth, phase, travel);
        }
        canvas.restoreToCount(save);
    }

    private void drawEnemy(Canvas canvas, float column, float row, float time, float travel) {
        int save = canvas.save();
        canvas.translate(board.x(column, row), board.y(row));
        float scale = board.actorScale(row);
        canvas.scale(scale, scale);
        // Stride tracks actual projected distance, including the lane scale.
        float pixels = travel * (board.x(1, row) - board.x(0, row)) / scale;
        spammer.draw(canvas, pixels, CvsWalkTrack.speed(time), time, CvsWalkTrack.opacity(time));
        effects.draw(canvas, time);
        canvas.restoreToCount(save);
    }

    private void drawDefender(Canvas canvas, float column, float row, float time, CvsRoster.Fighter fighter) {
        int save = canvas.save();
        canvas.translate(board.x(column, row), board.y(row));
        float s = board.actorScale(row);
        canvas.scale(s, s);
        color(0x66000000);
        canvas.drawOval(-27, -6, 27, 8, paint);
        float breathe = (float) Math.sin(time * Math.PI * .8 + column * .8 + row);
        canvas.translate(0, breathe * 1.2f);
        color(0xff476e64);
        canvas.drawRoundRect(-19, -36, 19, 0, 8, 8, paint);
        color(fighter.role.color);
        canvas.drawCircle(0, -49, 27, paint);
        avatar.draw(canvas, fighter, 0, -49, 24);
        canvas.restoreToCount(save);
    }

    @Override public void tap(float x, float y, int width, int height) {
        board.resize(width, height);
        int hit = board.hit(x, y);
        if (hit < 0) {
            selected = -1;
            return;
        }
        selected = hit;
        int row = hit / CvsBoardGeometry.COLS;
        int col = hit % CvsBoardGeometry.COLS;
        placed[row][col] = placed[row][col] < 0 ? activeFighter : -1;
    }
}
