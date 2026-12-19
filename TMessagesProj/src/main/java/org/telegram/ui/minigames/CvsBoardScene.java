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
    private final CvsBattleModel.Enemy[] renderEnemies = new CvsBattleModel.Enemy[CvsBattleModel.ENEMIES_PER_LANE];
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
        battle.enableLevel();
    }

    void setActiveFighter(int index) {
        if (index >= 0 && index < team.length) { activeFighter = index; removing = false; }
    }

    void setRemoving(boolean value) { removing = value; }
    boolean isRemoving() { return removing; }
    void setOnChanged(Runnable listener) { onChanged = listener; }
    private void changed() { if (onChanged != null) onChanged.run(); }

    @Override public void step(float seconds) {
        if (!battle.running()) return;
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
            if (!battle.sweeps[row].used) drawSweep(canvas, -.55f, row + .70f, false);
        }
        float a = CvsSkeleton.clamp01(interpolation);
        float renderTime = previousTime + (time - previousTime) * a;
        for (int row = 0; row < CvsBoardGeometry.ROWS; row++) {
            float depth = row + .72f;
            int count = 0;
            for (CvsBattleModel.Enemy enemy : battle.enemies[row]) if (enemy.active && enemy.kind != CvsBattleModel.EnemyKind.MAX) {
                int i = count++;
                float x = enemyX(enemy, a);
                while (i > 0 && (enemyX(renderEnemies[i - 1], a) > x
                        || (enemyX(renderEnemies[i - 1], a) == x
                        && renderEnemies[i - 1].visualSlot > enemy.visualSlot))) {
                    renderEnemies[i] = renderEnemies[i - 1]; i--;
                }
                renderEnemies[i] = enemy;
            }
            int next = 0;
            for (int col = 0; col < CvsBoardGeometry.COLS; col++) {
                while (next < count && enemyX(renderEnemies[next], a) < col + .5f) {
                    CvsBattleModel.Enemy e = renderEnemies[next++];
                    drawEnemy(canvas, e, enemyX(e, a), depth, renderTime, a);
                }
                CvsBattleModel.Defender d = battle.defenders[row][col];
                if (d.slot >= 0) drawDefender(canvas, col + .5f, depth, renderTime, d);
            }
            while (next < count) {
                CvsBattleModel.Enemy e = renderEnemies[next++];
                drawEnemy(canvas, e, enemyX(e, a), depth, renderTime, a);
            }
            for (CvsBattleModel.Shot shot : battle.shots)
                if (shot.active && shot.lane == row) drawShot(canvas, shot, depth, a);
            for (int col = 0; col < CvsBoardGeometry.COLS; col++) {
                CvsBattleModel.Defender d = battle.defenders[row][col];
                if (d.blastAge < .48f) drawBlast(canvas, col + .5f, depth, d.blastAge);
                if (d.slot >= 0 && battle.team[d.slot] == CvsBattleModel.Kind.VOICE && d.shotAge < .35f)
                    drawVoice(canvas, col + .5f, depth, d.shotAge);
            }
        }
        for (int r = 0; r < CvsBattleModel.ROWS; r++) {
            CvsBattleModel.Sweep sweep = battle.sweeps[r];
            if (sweep.active) drawSweep(canvas, CvsSkeleton.lerp(sweep.previousX, sweep.x, a), r + .70f, true);
        }
        drawBoss(canvas);
        for (CvsBattleModel.Star star : battle.stars) if (star.active) drawStar(canvas, star);
        canvas.restoreToCount(save);
    }

    private void drawSweep(Canvas canvas, float col, float row, boolean active) {
        float x = board.x(col, row), y = board.y(row);
        color(active ? 0x55e58d83 : 0x66000000);
        canvas.drawOval(x - 25, y - 4, x + 25, y + 7, paint);
        color(active ? 0xffd88f87 : 0xff516c69);
        canvas.drawRoundRect(x - 24, y - 32, x + 24, y + 3, 8, 8, paint);
        color(0xfff1e4dc);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(3);
        canvas.drawCircle(x, y - 15, 10, paint);
        canvas.drawLine(x - 7, y - 22, x + 7, y - 8, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawBoss(Canvas canvas) {
        CvsBossState b = battle.boss;
        if (!b.active && (!b.defeated || b.deathAge >= 1.6f)) return;
        if (b.warningLane >= 0) {
            color(0x55d88f87);
            tile(canvas, 0, b.warningLane, 9, b.warningLane + 1, 0x55d88f87);
            color(0xfff4bca7);
            paint.setTextSize(15);
            paint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("!", board.x(4.5f, b.warningLane + .45f),
                    board.y(b.warningLane + .45f), paint);
        }
        if (b.pulseAge < .55f && b.pulseLane >= 0) {
            float t = b.pulseAge / .55f;
            tile(canvas, 9 - 9 * t, b.pulseLane, Math.min(9, 10 - 9 * t),
                    b.pulseLane + 1, ((int) (130 * (1 - t)) << 24) | 0xaaa1df);
        }
        int save = canvas.save();
        float death = b.defeated ? CvsSkeleton.ease(b.deathAge / 1.6f) : 0;
        canvas.translate(930 + 100 * death, 237);
        canvas.scale(1 - .3f * death, 1 - .3f * death);
        color(0xff292a48);
        canvas.drawRoundRect(-49, -140, 49, 140, 26, 26, paint);
        color(b.hitAge < .12f ? 0xffe6dfff : 0xff7770be);
        canvas.drawRoundRect(-43, -133, 43, 133, 22, 22, paint);
        color(0xff282b48);
        canvas.drawRoundRect(-34, -104, 34, 96, 15, 15, paint);
        for (int i = 0; i < 5; i++) {
            float y = -102 + i * 49;
            color(0xffa69bdf);
            canvas.drawRoundRect(-45, y - 9, -23, y + 9, 5, 5, paint);
        }
        color(0xfff3efff);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(24);
        canvas.drawText(CvsBossState.DISPLAY_NAME, 0, 5, paint);
        color(0xffaca3dd);
        paint.setTextSize(14);
        canvas.drawText("III".substring(0, Math.max(1, b.phase)), 0, 29, paint);
        canvas.restoreToCount(save);
        if (b.active) {
            color(0xff252b35);
            canvas.drawRoundRect(310, 18, 690, 34, 8, 8, paint);
            color(0xffaa9cde);
            canvas.drawRoundRect(310, 18, 310 + 380 * b.hp / CvsBossState.MAX_HP, 34, 8, 8, paint);
            color(0xfff0edf8);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(12);
            canvas.drawText(CvsBossState.DISPLAY_NAME + "  " + (int) b.hp + " / " + CvsBossState.MAX_HP, 500, 30, paint);
        }
    }

    private static float enemyX(CvsBattleModel.Enemy e, float a) {
        return CvsSkeleton.lerp(e.previousX, e.x, a);
    }

    private void drawShot(Canvas canvas, CvsBattleModel.Shot shot, float depth, float a) {
        float x = board.x(CvsSkeleton.lerp(shot.previousX, shot.x, a), depth);
        float y = board.y(depth) - 48 * board.actorScale(depth);
        CvsBattleModel.Kind kind = battle.team[shot.slot];
        color(team[shot.slot].role.color);
        switch (kind) {
            case STICKER:
                float phase = CvsSkeleton.clamp01(shot.age / shot.duration);
                y -= 70 * 4 * phase * (1 - phase);
                int save = canvas.save();
                canvas.rotate(phase * 220, x, y);
                canvas.drawRoundRect(x - 13, y - 13, x + 13, y + 13, 5, 5, paint);
                color(0xff3d303c);
                canvas.drawCircle(x - 4, y - 3, 2, paint);
                canvas.drawCircle(x + 4, y - 3, 2, paint);
                canvas.drawRoundRect(x - 5, y + 3, x + 5, y + 5, 1, 1, paint);
                canvas.restoreToCount(save);
                break;
            case FLOODER:
                canvas.drawRoundRect(x - 12, y - 3, x + 7, y + 3, 2, 2, paint);
                break;
            case SILENT:
                canvas.drawCircle(x, y, 10, paint);
                color(0xffe6dfff);
                canvas.drawCircle(x - 2, y - 2, 4, paint);
                break;
            case MODERATOR:
                canvas.drawCircle(x, y, 8, paint);
                color(0xffe6faff);
                canvas.drawRect(x - 1, y - 5, x + 1, y + 5, paint);
                canvas.drawRect(x - 5, y - 1, x + 5, y + 1, paint);
                break;
            case REACTOR:
                path.rewind();
                path.moveTo(x, y + 8);
                path.cubicTo(x - 19, y - 3, x - 6, y - 15, x, y - 6);
                path.cubicTo(x + 6, y - 15, x + 19, y - 3, x, y + 8);
                path.close();
                canvas.drawPath(path, paint);
                break;
            case REPOSTER:
                path.rewind();
                path.moveTo(x + 13, y); path.lineTo(x + 1, y - 9);
                path.lineTo(x + 1, y - 4); path.lineTo(x - 11, y - 4);
                path.lineTo(x - 11, y + 4); path.lineTo(x + 1, y + 4);
                path.lineTo(x + 1, y + 9); path.close();
                canvas.drawPath(path, paint);
                break;
            default:
                canvas.drawRoundRect(x - 9, y - 5, x + 9, y + 5, 3, 3, paint);
                color(0xff22302f);
                canvas.drawRect(x - 5, y - 1, x + 5, y + 1, paint);
        }
    }

    private void drawVoice(Canvas canvas, float col, float depth, float age) {
        float t = age / .35f;
        float x = board.x(col + CvsBattleModel.VOICE_RANGE * t, depth);
        float y = board.y(depth) - 47 * board.actorScale(depth);
        color(0xffb6a5ea);
        paint.setAlpha((int) (200 * (1 - t)));
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(3);
        canvas.drawArc(x - 19, y - 23, x + 19, y + 23, -68, 136, false, paint);
        canvas.drawArc(x - 29, y - 31, x + 29, y + 31, -68, 136, false, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawBlast(Canvas canvas, float col, float depth, float age) {
        float t = age / .48f;
        float x = board.x(col, depth), y = board.y(depth);
        float radius = 15 + 150 * CvsSkeleton.ease(t);
        color(0xffe49c87);
        paint.setAlpha((int) (140 * (1 - t)));
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(5);
        canvas.drawOval(x - radius, y - radius * .44f, x + radius, y + radius * .44f, paint);
        paint.setStyle(Paint.Style.FILL);
        effects.sparks(canvas, t, x, y - 15, 14, 108, 0xffffb293);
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
        // Stable cosmetic offsets keep overlapping enemies readable. They do
        // not affect the lane, position, targeting, collision or attack reach.
        float offsetX = (e.visualSlot % 3 - 1) * 7f;
        float offsetY = (e.visualSlot / 3 - .5f) * 10f;
        canvas.translate(board.x(column, row) + offsetX, board.y(row) + offsetY);
        float scale = board.actorScale(row) * e.kind.scale;
        canvas.scale(scale, scale);
        float pixels = CvsSkeleton.lerp(e.previousDistance, e.distance, a)
                * (board.x(1, row) - board.x(0, row)) / scale;
        CvsEnemyMotion motion = CvsEnemyMotion.forKind(e.kind);
        float attack = motion.attack(e.attackAge, e.kind.interval);
        float hit = CvsActionTimeline.hit(CvsActionTimeline.HIT_START + e.hitAge);
        float flash = CvsActionTimeline.flash(CvsActionTimeline.HIT_START + e.hitAge);
        float deathTime = CvsActionTimeline.DEATH_START + Math.max(0, e.deathAge);
        float fall = e.deathAge < 0 ? 0 : CvsActionTimeline.fall(deathTime);
        float opacity = e.deathAge < 0 ? 1 : CvsActionTimeline.deathOpacity(deathTime);
        if (e.phased) opacity *= .35f;
        spammer.drawPose(canvas, pixels, CvsSkeleton.lerp(e.previousWalk, e.walk, a), time,
                opacity, attack, hit, fall, flash, e.kind, e.armor > 0, e.revealed);
        CvsEnemyAppearance art = CvsEnemyAppearance.forKind(e.kind);
        if (e.hitAge < .38f) effects.sparks(canvas, e.hitAge / .38f, -14, -70, 7, 36, art.accent);
        if (e.deathAge >= .7f && e.deathAge < 1.4f) {
            boolean ghost = e.kind == CvsBattleModel.EnemyKind.GHOST;
            effects.sparks(canvas, (e.deathAge - .7f) / .7f, ghost ? 0 : 44, ghost ? -55 : -13,
                    ghost ? 8 : e.kind == CvsBattleModel.EnemyKind.AD ? 16 : 12, ghost ? 42 : 72, art.light);
        }
        if (e.hp > 0 && e.attackAge >= CvsEnemyMotion.STRIKE && e.attackAge < CvsEnemyMotion.STRIKE + .28f) {
            float t = (e.attackAge - CvsEnemyMotion.STRIKE) / .28f;
            drawEnemyStrike(canvas, e.kind, art.accent, t);
        }
        if (e.hp > 0) {
            float healthY = e.kind == CvsBattleModel.EnemyKind.AD || e.kind == CvsBattleModel.EnemyKind.FLOOD
                    ? -134 : -124;
            drawHealth(canvas, e.hp / e.kind.hp, healthY);
            if (e.phased) {
                color(0xffa8b7c8);
                canvas.drawRoundRect(-23, healthY - 8, 23, healthY - 4, 2, 2, paint);
            }
            if (e.kind.armor > 0 && e.armor > 0) {
                color(0xffb9a7ee);
                canvas.drawRoundRect(-23, healthY - 8, -23 + 46 * e.armor / e.kind.armor, healthY - 4, 2, 2, paint);
            }
            if (e.armorBreakAge < .55f)
                effects.sparks(canvas, e.armorBreakAge / .55f, -3, -57, 9, 47, 0xffddd0ff);
            if (e.abilityAge < .48f)
                effects.sparks(canvas, e.abilityAge / .48f, 0, -42, 6, 40,
                        e.kind == CvsBattleModel.EnemyKind.THIEF ? 0xffffd477 : 0xffa8c8ed);
            if (e.slow > 0) {
                color(0xff91d8ef);
                canvas.drawRoundRect(-23, healthY + 9, -23 + 46 * Math.min(1, e.slow / 2.5f), healthY + 12, 1, 1, paint);
            }
        }
        canvas.restoreToCount(save);
    }

    private void drawEnemyStrike(Canvas canvas, CvsBattleModel.EnemyKind kind, int tone, float t) {
        float x = -30 - 22 * t;
        color(tone);
        paint.setAlpha((int) (200 * (1 - t)));
        switch (kind) {
            case CHANNEL:
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(3);
                canvas.drawArc(x - 15, -90, x + 15, -53, 105, 150, false, paint);
                canvas.drawArc(x - 23, -98, x + 23, -45, 105, 150, false, paint);
                paint.setStyle(Paint.Style.FILL);
                break;
            case FLOOD:
                for (int i = 0; i < 3; i++)
                    canvas.drawRoundRect(x - i * 9 - 7, -65 - i * 9, x - i * 9 + 7, -57 - i * 9, 3, 3, paint);
                break;
            case AD:
            case PREMIUM:
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(5);
                canvas.drawArc(-63, -49, -10, -5, 175, 95, false, paint);
                paint.setStyle(Paint.Style.FILL);
                break;
            case GHOST:
                canvas.drawOval(x - 10, -64, x + 10, -43, paint);
                break;
            default:
                canvas.drawRoundRect(x - 9, -64, x + 9, -52, 4, 4, paint);
                break;
        }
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
        if (battle.support((int) row, (int) column) > 1f) {
            color(0xff9bb8a4);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2);
            canvas.drawOval(-30, -9, 30, 11, paint);
            paint.setStyle(Paint.Style.FILL);
        }
        float breathe = (float) Math.sin(time * Math.PI * .8 + column * .8 + row);
        canvas.translate(d.shotAge < .16f ? 4 * (1 - d.shotAge / .16f) : 0, breathe * 1.2f);
        if (d.hitAge < .15f) canvas.translate(-4 * (1 - d.hitAge / .15f), 0);
        color(0xff476e64);
        canvas.drawRoundRect(-19, -36, 19, 0, 8, 8, paint);
        color(fighter.role.color);
        canvas.drawRoundRect(-13, -11, 13, -5, 3, 3, paint);
        avatar.draw(canvas, fighter, 0, -49, 26);
        drawHealth(canvas, d.hp / battle.team[d.slot].hp, -82);
        if (d.jam > 0) {
            color(0xffe6b278);
            canvas.drawRoundRect(-23, -74, -23 + 46 * Math.min(1, d.jam / 2f), -71, 1, 1, paint);
        }
        canvas.restoreToCount(save);
    }

    @Override public void tap(float x, float y, int width, int height) {
        if (!battle.running()) return;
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
