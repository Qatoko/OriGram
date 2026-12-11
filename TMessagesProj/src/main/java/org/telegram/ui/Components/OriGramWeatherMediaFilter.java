package org.telegram.ui.Components;

import android.media.SoundPool;
import android.media.audiofx.Equalizer;
import android.os.Handler;
import android.os.Looper;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import java.util.IdentityHashMap;
import java.util.ArrayList;

/** Weather acoustics on private Telegram playback sessions only, never the global output mix. */
public final class OriGramWeatherMediaFilter {
    private static final Handler main = new Handler(Looper.getMainLooper());
    private static final IdentityHashMap<ExoPlayer, Binding> bindings = new IdentityHashMap<>();
    private static volatile float water, frost;
    private static long lastUpdate;
    private OriGramWeatherMediaFilter() {}

    private static void runMain(Runnable task) {
        if (Looper.myLooper() == Looper.getMainLooper()) task.run();
        else main.post(task);
    }

    private static final class Binding implements Player.Listener {
        final ExoPlayer player;
        int session;
        boolean playing;
        boolean closed;
        Equalizer eq;
        short[] waterCut, frostCut;
        int lastWater = -1, lastFrost = -1;
        boolean failed;

        Binding(ExoPlayer player) { this.player = player; }
        void publish(int session, boolean playing) {
            runMain(() -> {
                if (closed) return;
                if (this.session != session) {
                    releaseEffect();
                    failed = false;
                    this.session = session;
                }
                this.playing = playing;
                apply();
            });
        }
        @Override public void onAudioSessionIdChanged(int sessionId) {
            publish(sessionId, player.isPlaying());
        }
        @Override public void onIsPlayingChanged(boolean isPlaying) {
            publish(player.getAudioSessionId(), isPlaying);
        }
        void releaseEffect() {
            if (eq != null) {
                try { eq.release(); } catch (RuntimeException ignored) {}
                eq = null;
            }
            lastWater = lastFrost = -1;
        }
        void apply() {
            int w = Math.round(water * 24f), f = Math.round(frost * 24f);
            if (!playing || session <= 0 || (w == 0 && f == 0)) {
                releaseEffect();
                failed = false;
                return;
            }
            if (failed || (w == lastWater && f == lastFrost)) return;
            try {
                if (eq == null) {
                    eq = new Equalizer(0, session);
                    short count = eq.getNumberOfBands();
                    waterCut = new short[count];
                    frostCut = new short[count];
                    for (short i = 0; i < count; i++) {
                        float hz = eq.getCenterFreq(i) / 1000f;
                        float high = clamp((float) (Math.log(Math.max(180f, hz) / 180f) / Math.log(35f)));
                        float frozen = clamp((float) (Math.log(Math.max(450f, hz) / 450f) / Math.log(14f)));
                        waterCut[i] = (short) -Math.round(2200f * high);
                        frostCut[i] = (short) -Math.round(1500f * frozen + 240f);
                    }
                }
                short min = eq.getBandLevelRange()[0];
                for (short i = 0; i < waterCut.length; i++) {
                    int cut = Math.round(waterCut[i] * w / 24f + frostCut[i] * f / 24f);
                    eq.setBandLevel(i, (short) Math.max(min, cut));
                }
                if (!eq.getEnabled() && eq.setEnabled(true) != 0) throw new IllegalStateException();
                lastWater = w;
                lastFrost = f;
            } catch (RuntimeException ignored) {
                releaseEffect();
                failed = true;
            }
        }
    }

    public static void attach(ExoPlayer player) {
        final Binding binding = new Binding(player);
        player.addListener(binding);
        runMain(() -> bindings.put(player, binding));
        binding.publish(player.getAudioSessionId(), player.isPlaying());
    }

    public static void detach(ExoPlayer player) {
        // Release is called on the player's application looper, as with the other player operations.
        runMain(() -> {
            Binding binding = bindings.remove(player);
            if (binding != null) {
                binding.closed = true;
                binding.releaseEffect();
            }
        });
    }

    static void update(long now) {
        if (now - lastUpdate < 100L) return;
        lastUpdate = now;
        boolean enabled = OriGramWeatherAudio.getOption("weather_audio_underwater");
        float w = enabled ? OriGramFloodEngine.acousticCoverage() : 0f;
        float f = enabled ? OriGramFrostEngine.acousticCoverage() : 0f;
        float visibility = OriGramSnowEngine.editorScreenAlpha();
        water = approach(water, clamp(w) * visibility);
        frost = approach(frost, clamp(f) * visibility);
        for (Binding binding : bindings.values()) binding.apply();
    }

    static void clear() {
        water = frost = 0f;
        lastUpdate = 0L;
        for (Binding binding : bindings.values()) binding.apply();
    }

    private static float clamp(float x) { return Math.max(0f, Math.min(1f, x)); }
    private static float approach(float value, float target) {
        return Math.abs(value - target) < .008f ? target : value + (target - value) * .38f;
    }

    /** SoundPool does not expose a session ID. Match the gain and soften pitch instead. */
    public static void playChatSound(SoundPool pool, int sampleId) {
        float w = water, f = frost;
        float gain = Math.max(.3f, 1f - .4f * w - .25f * f);
        float rate = Math.max(.65f, 1f - .24f * w - .10f * f);
        pool.play(sampleId, gain, gain, 1, 0, rate);
    }
}
