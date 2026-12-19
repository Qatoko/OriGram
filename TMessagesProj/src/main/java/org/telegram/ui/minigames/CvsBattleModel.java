package org.telegram.ui.minigames;

/** Local, deterministic, bounded sandbox simulation. No Android or Telegram dependencies. */
final class CvsBattleModel {
    static final int ROWS = CvsBoardGeometry.ROWS, COLS = CvsBoardGeometry.COLS;
    static final int START_STARS = 150, MAX_STARS = 9999, ENEMY_HP = 100;
    static final float DEATH_DURATION = 1.45f;
    enum Kind {
        WRITER(100, 100, 20, 1.25f, 4), BLOGGER(50, 80, 0, 7f, 4),
        FLOODER(125, 90, 8, .36f, 5), ADMIN(75, 360, 0, 1, 8),
        VOICE(175, 115, 36, 1.6f, 6), STICKER(150, 100, 32, 1.65f, 6),
        MODERATOR(125, 100, 12, 1.3f, 5), REPOSTER(200, 100, 16, 1.5f, 7),
        SILENT(150, 100, 60, 2.8f, 6), ARGUMENT(175, 85, 100, .75f, 10),
        EDITOR(100, 90, 0, 1, 5), REACTOR(125, 100, 24, 1.1f, 5);
        final int price, hp, damage;
        final float interval, cooldown;
        Kind(int price, int hp, int damage, float interval, float cooldown) {
            this.price = price; this.hp = hp; this.damage = damage;
            this.interval = interval; this.cooldown = cooldown;
        }
    }

    static final class Defender {
        int slot = -1;
        float hp, timer, shotAge = 99, hitAge = 99;
    }
    static final class Enemy {
        boolean active;
        float x, previousX, distance, previousDistance, hp, spawnIn, slow;
        float walk, previousWalk, attackAge = -1, hitAge = 99, deathAge = -1;
        int target = -1;
        boolean struck;
    }
    static final class Shot {
        boolean active;
        int lane, damage, slot;
        float x, previousX;
    }
    static final class Star {
        boolean active;
        float x, row, age;
    }
    final Defender[][] defenders = new Defender[ROWS][COLS];
    final Enemy[] enemies = new Enemy[ROWS];
    final Shot[] shots = new Shot[128];
    final Star[] stars = new Star[24];
    final Kind[] team;
    final float[] cooldowns;
    int balance = START_STARS, kills, breaches;
    private float skyTimer = 2f;
    private int skyIndex;

    CvsBattleModel(Kind[] team) {
        this.team = team.clone();
        cooldowns = new float[team.length];
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) defenders[r][c] = new Defender();
            enemies[r] = new Enemy();
            enemies[r].spawnIn = 8f + r * 2.4f;
        }
        for (int i = 0; i < shots.length; i++) shots[i] = new Shot();
        for (int i = 0; i < stars.length; i++) stars[i] = new Star();
    }

    boolean canPlace(int slot) {
        return slot >= 0 && slot < team.length && balance >= team[slot].price && cooldowns[slot] <= 0f;
    }

    boolean place(int row, int col, int slot) {
        if (row < 0 || row >= ROWS || col < 0 || col >= COLS || !canPlace(slot)) return false;
        Defender d = defenders[row][col];
        Enemy e = enemies[row];
        if (d.slot >= 0 || (e.active && e.hp > 0 && Math.abs(e.x - (col + .5f)) < .85f)) return false;
        Kind kind = team[slot];
        balance -= kind.price;
        cooldowns[slot] = kind.cooldown;
        d.slot = slot;
        d.hp = kind.hp;
        d.timer = kind == Kind.BLOGGER ? 3f : kind == Kind.ARGUMENT ? .75f : .45f;
        d.shotAge = d.hitAge = 99f;
        return true;
    }

    boolean remove(int row, int col) {
        if (row < 0 || row >= ROWS || col < 0 || col >= COLS || defenders[row][col].slot < 0) return false;
        defenders[row][col].slot = -1;
        return true; // No refund or cooldown reset.
    }

    boolean collect(int index) {
        if (index < 0 || index >= stars.length || !stars[index].active) return false;
        stars[index].active = false;
        balance = Math.min(MAX_STARS, balance + 25);
        return true;
    }

    private boolean spawnStar(float x, float row) {
        for (Star star : stars) {
            if (star.active && Math.abs(star.x - x) < .24f && Math.abs(star.row - row) < .24f) return false;
        }
        for (Star star : stars) if (!star.active) {
            star.active = true; star.x = x; star.row = row; star.age = 0; return true;
        }
        return false;
    }

    private boolean spawnShot(int lane, int slot, float x, int damage) {
        for (Shot shot : shots) if (!shot.active) {
            shot.active = true; shot.lane = lane; shot.slot = slot; shot.damage = damage;
            shot.x = shot.previousX = x;
            return true;
        }
        return false;
    }

    private void hurt(Enemy enemy, int damage, boolean slow) {
        if (!enemy.active || enemy.hp <= 0) return;
        enemy.hp = Math.max(0, enemy.hp - damage);
        enemy.hitAge = 0;
        if (slow) enemy.slow = 2.5f;
        if (enemy.hp == 0) {
            enemy.deathAge = 0;
            enemy.attackAge = -1;
            enemy.target = -1;
            kills++;
        }
    }

    private boolean ahead(int lane, float x) {
        Enemy e = enemies[lane];
        return e.active && e.hp > 0 && e.x >= x;
    }

    private float support(int r, int c) {
        for (int dr = -1; dr <= 1; dr++) for (int dc = -1; dc <= 1; dc++) {
            if (Math.abs(dr) + Math.abs(dc) != 1) continue;
            int y = r + dr, x = c + dc;
            if (y < 0 || y >= ROWS || x < 0 || x >= COLS) continue;
            int slot = defenders[y][x].slot;
            if (slot >= 0 && team[slot] == Kind.EDITOR) return 1.25f;
        }
        return 1f;
    }

    void step(float dt) {
        if (!(dt > 0) || dt > .1f) return;
        for (int i = 0; i < cooldowns.length; i++) cooldowns[i] = Math.max(0, cooldowns[i] - dt);
        for (Star star : stars) if (star.active) {
            star.age += dt;
            if (star.age >= 13f) star.active = false;
        }
        skyTimer -= dt;
        if (skyTimer <= 0) {
            int k = skyIndex++ % 15;
            spawnStar(1.0f + (k * 7 % 8), .24f + (k % ROWS));
            skyTimer += 5.5f;
        }
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                Defender d = defenders[r][c];
                if (d.slot < 0) continue;
                d.hitAge = Math.min(99, d.hitAge + dt);
                d.shotAge = Math.min(99, d.shotAge + dt);
                Kind k = team[d.slot];
                d.timer -= dt * support(r, c);
                if (d.timer > 0) continue;
                if (k == Kind.BLOGGER) {
                    if (spawnStar(c + .5f, r + .22f)) { d.timer = k.interval; d.shotAge = 0; }
                } else if (k == Kind.ARGUMENT) {
                    for (int y = Math.max(0, r - 1); y <= Math.min(ROWS - 1, r + 1); y++)
                        if (Math.abs(enemies[y].x - (c + .5f)) <= 1.8f) hurt(enemies[y], k.damage, false);
                    d.slot = -1;
                } else if (k.damage > 0) {
                    boolean fired = false;
                    if (k == Kind.REPOSTER) {
                        for (int y = Math.max(0, r - 1); y <= Math.min(ROWS - 1, r + 1); y++)
                            if (ahead(y, c + .5f)) fired |= spawnShot(y, d.slot, c + .72f, k.damage);
                    } else if (ahead(r, c + .5f)) {
                        if (k != Kind.VOICE || enemies[r].x - (c + .5f) <= 2.6f)
                            fired = spawnShot(r, d.slot, c + .72f, k.damage);
                    }
                    if (fired) { d.timer = k.interval; d.shotAge = 0; }
                }
            }
        }
        for (int r = 0; r < ROWS; r++) advanceEnemy(r, dt);
        for (Shot s : shots) if (s.active) {
            s.previousX = s.x;
            s.x += (team[s.slot] == Kind.STICKER ? 2.4f : 5.5f) * dt;
            Enemy e = enemies[s.lane];
            // Swept relative interval, so a fast shot cannot cross an enemy undetected.
            if (e.active && e.hp > 0 && s.previousX <= e.previousX + .28f && s.x >= e.x - .28f) {
                hurt(e, s.damage, team[s.slot] == Kind.MODERATOR);
                s.active = false;
            } else if (s.x > 10.4f) s.active = false;
        }
    }

    private void advanceEnemy(int row, float dt) {
        Enemy e = enemies[row];
        if (!e.active) {
            e.spawnIn -= dt;
            if (e.spawnIn <= 0) {
                e.active = true;
                e.x = e.previousX = 9.7f;
                e.distance = e.previousDistance = 0;
                e.hp = ENEMY_HP;
                e.walk = e.previousWalk = 0;
                e.slow = 0; e.attackAge = e.deathAge = -1; e.hitAge = 99;
                e.target = -1; e.struck = false;
            }
            return;
        }
        e.previousX = e.x;
        e.previousDistance = e.distance;
        e.previousWalk = e.walk;
        e.hitAge = Math.min(99, e.hitAge + dt);
        if (e.hp <= 0) {
            e.deathAge += dt;
            e.walk = 0;
            if (e.deathAge >= DEATH_DURATION) { e.active = false; e.spawnIn = 4f; }
            return;
        }
        e.slow = Math.max(0, e.slow - dt);
        float speed = e.slow > 0 ? .25f : .48f;
        float next = e.x - speed * dt;
        int target = -1;
        for (int c = COLS - 1; c >= 0; c--) {
            if (defenders[row][c].slot >= 0 && e.x >= c + .5f && next <= c + 1.10f) {
                target = c; break;
            }
        }
        if (target >= 0) {
            e.x = Math.min(e.x, target + 1.10f);
            e.walk = Math.max(0, e.walk - dt * 5);
            if (e.target != target || e.attackAge < 0) {
                e.target = target; e.attackAge = 0; e.struck = false;
            }
            e.attackAge += dt;
            Defender d = defenders[row][target];
            if (!e.struck && e.attackAge >= .35f) {
                e.struck = true;
                d.hp = Math.max(0, d.hp - 24);
                d.hitAge = 0;
                if (d.hp <= 0) d.slot = -1;
            }
            if (e.attackAge >= 1.1f) { e.attackAge = 0; e.struck = false; }
        } else {
            e.target = -1; e.attackAge = -1; e.struck = false;
            e.x = next;
            e.walk = Math.min(1, e.walk + dt * 5);
            if (e.x < -.45f) {
                breaches++;
                e.active = false;
                e.spawnIn = 5f;
            }
        }
        e.distance += Math.max(0, e.previousX - e.x);
    }
}
