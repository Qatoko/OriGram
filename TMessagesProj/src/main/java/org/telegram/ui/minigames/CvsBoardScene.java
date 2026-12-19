package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Perspective renderer for the local sandbox simulation. */
final class CvsBoardScene implements OriGramGameView.Scene {
    private final CvsBoardGeometry board = new CvsBoardGeometry();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final CvsSpammerRenderer spammer = new CvsSpammerRenderer();
    private final CvsEffectRenderer effects = new CvsEffectRenderer();
    final CvsBattleModel battle;
    private boolean removing;
    private final Path starPath = new Path();
    private Runnable onChanged;
    private final CvsRoster.Fighter[] team;
    private final CvsFighterAvatar avatar = new CvsFighterAvatar();
    private int activeFighter;
    private float previousTime;
    private float time;
    private int selected = -1;

    CvsBoardScene(CvsRoster.Fighter[] team) {
        this.team = team.clone();
        CvsBattleModel.Kind[] kinds = new CvsBattleModel.Kind[team.length];
        for (int i = 0; i < team.length; i++) kinds[i] = CvsBattleModel.Kind.valueOf(team[i].role.name());
        battle = new CvsBattleModel(kinds);
    }

    void setActiveFighter(int index) {
        if (index >= 0 && index < team.length) { activeFighter = index; removing = false; }
    }

    void setRemoving(boolean value) { removing = value; }
    boolean isRemoving() { return removing; }
    void setOnChanged(Runnable listener) { onChanged = listener; }
    private void changed() { if (onChanged != null) onChanged.run(); }

    @Override public void step(float seconds) {
        previousTime = time;
        time += seconds;
        // Only breathing time wraps; battle state uses fixed-step timers.
        if (time >= 120f) { time -= 120f; previousTime -= 120f; }
        battle.step(seconds);
        changed();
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
        float a = CvsSkeleton.clamp01(interpolation);
        float renderTime = previousTime + (time - previousTime) * a;
        for (int row = 0; row < CvsBoardGeometry.ROWS; row++) {
            float depth = row + .72f;
            CvsBattleModel.Enemy enemy = battle.enemies[row];
            float enemyX = CvsSkeleton.lerp(enemy.previousX, enemy.x, a);
            boolean enemyDrawn = !enemy.active;
            for (int col = 0; col < CvsBoardGeometry.COLS; col++) {
                if (!enemyDrawn && enemyX < col + .5f) {
                    drawEnemy(canvas, enemy, enemyX, depth, renderTime, a);
                    enemyDrawn = true;
                }
                CvsBattleModel.Defender d = battle.defenders[row][col];
                if (d.slot >= 0) drawDefender(canvas, col + .5f, depth, renderTime, d);
            }
            if (!enemyDrawn) drawEnemy(canvas, enemy, enemyX, depth, renderTime, a);
            for (CvsBattleModel.Shot shot : battle.shots) if (shot.active && shot.lane == row) {
                float x = board.x(CvsSkeleton.lerp(shot.previousX, shot.x, a), depth);
                float y = board.y(depth) - 48 * board.actorScale(depth);
                color(team[shot.slot].role.color);
                canvas.drawRoundRect(x - 9, y - 5, x + 9, y + 5, 3, 3, paint);
                color(0xff22302f);
                canvas.drawRect(x - 5, y - 1, x + 5, y + 1, paint);
            }
        }
        for (CvsBattleModel.Star star : battle.stars) if (star.active) drawStar(canvas, star);
        canvas.restoreToCount(save);
    }

    private void drawStar(Canvas canvas, CvsBattleModel.Star star) {
        float x = board.x(star.x, star.row), y = board.y(star.row) - 10;
        starPath.rewind();
        for (int i = 0; i < 10; i++) {
            double angle = -Math.PI / 2 + i * Math.PI / 5;
            float radius = i % 2 == 0 ? 17 : 8;
            float px = x + radius * (float) Math.cos(angle), py = y + radius * (float) Math.sin(angle);
            if (i == 0) starPath.moveTo(px, py); else starPath.lineTo(px, py);
        }
        starPath.close();
        color(0xaa20292c);
        canvas.drawCircle(x, y, 22, paint);
        color(0xffffd477);
        canvas.drawPath(starPath, paint);
    }

    private void drawEnemy(Canvas canvas, CvsBattleModel.Enemy e, float column, float row,
                           float time, float a) {
        int save = canvas.save();
        canvas.translate(board.x(column, row), board.y(row));
        float scale = board.actorScale(row);
        canvas.scale(scale, scale);
        float pixels = CvsSkeleton.lerp(e.previousDistance, e.distance, a)
                * (board.x(1, row) - board.x(0, row)) / scale;
        float attack = e.attackAge < 0 ? 0 : CvsActionTimeline.attack(CvsActionTimeline.ATTACK_START + e.attackAge);
        float hit = CvsActionTimeline.hit(CvsActionTimeline.HIT_START + e.hitAge);
        float flash = CvsActionTimeline.flash(CvsActionTimeline.HIT_START + e.hitAge);
        float deathTime = CvsActionTimeline.DEATH_START + Math.max(0, e.deathAge);
        float fall = e.deathAge < 0 ? 0 : CvsActionTimeline.fall(deathTime);
        float opacity = e.deathAge < 0 ? 1 : CvsActionTimeline.deathOpacity(deathTime);
        spammer.drawPose(canvas, pixels, CvsSkeleton.lerp(e.previousWalk, e.walk, a), time,
                opacity, attack, hit, fall, flash);
        if (e.hitAge < .38f) effects.sparks(canvas, e.hitAge / .38f, -14, -70, 7, 36, 0xffffe0a1);
        if (e.deathAge >= .7f && e.deathAge < 1.4f)
            effects.sparks(canvas, (e.deathAge - .7f) / .7f, 44, -13, 12, 72, 0xffc48f8e);
        if (e.hp > 0) drawHealth(canvas, e.hp / CvsBattleModel.ENEMY_HP, -118);
        canvas.restoreToCount(save);
    }

    private void drawHealth(Canvas canvas, float fraction, float y) {
        color(0xff172125);
        canvas.drawRoundRect(-23, y, 23, y + 5, 2, 2, paint);
        if (fraction > 0) {
            color(fraction > .3f ? 0xff76c6a9 : 0xffe18579);
            canvas.drawRoundRect(-23, y, -23 + 46 * CvsSkeleton.clamp01(fraction), y + 5, 2, 2, paint);
        }
    }

    private void drawDefender(Canvas canvas, float column, float row, float time, CvsBattleModel.Defender d) {
        CvsRoster.Fighter fighter = team[d.slot];
        int save = canvas.save();
        canvas.translate(board.x(column, row), board.y(row));
        float s = board.actorScale(row);
        canvas.scale(s, s);
        color(0x66000000);
        canvas.drawOval(-27, -6, 27, 8, paint);
        float breathe = (float) Math.sin(time * Math.PI * .8 + column * .8 + row);
        canvas.translate(d.shotAge < .16f ? 4 * (1 - d.shotAge / .16f) : 0, breathe * 1.2f);
        if (d.hitAge < .15f) canvas.translate(-4 * (1 - d.hitAge / .15f), 0);
        color(0xff476e64);
        canvas.drawRoundRect(-19, -36, 19, 0, 8, 8, paint);
        color(fighter.role.color);
        canvas.drawRoundRect(-13, -11, 13, -5, 3, 3, paint);
        avatar.draw(canvas, fighter, 0, -49, 26);
        drawHealth(canvas, d.hp / battle.team[d.slot].hp, -82);
        canvas.restoreToCount(save);
    }

    @Override public void tap(float x, float y, int width, int height) {
        board.resize(width, height);
        float px = (x - board.offsetX()) / board.scale(), py = (y - board.offsetY()) / board.scale();
        for (int i = battle.stars.length - 1; i >= 0; i--) {
            CvsBattleModel.Star star = battle.stars[i];
            if (star.active && Math.hypot(px - board.x(star.x, star.row), py - (board.y(star.row) - 10)) <= 29) {
                battle.collect(i);
                changed();
                return;
            }
        }
        int hit = board.hit(x, y);
        if (hit < 0) {
            selected = -1;
            return;
        }
        selected = hit;
        int row = hit / CvsBoardGeometry.COLS;
        int col = hit % CvsBoardGeometry.COLS;
        if (removing) battle.remove(row, col);
        else battle.place(row, col, activeFighter);
        changed();
    }
}
