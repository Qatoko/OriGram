package org.telegram.utils.recorder.round;

/** The legacy 2 Mbps choice now means an adaptive bitrate, without changing its storage key. */
public final class RoundVideoBitratePolicy {
    public static final int ADAPTIVE = 2_000_000;
    // Leave additional headroom below Telegram's recommended 12 MiB budget.
    // The limit applies to the complete MP4, including audio and container data.
    static final long FILE_LIMIT_BYTES = 11_000_000L;
    static final int AUDIO_BITRATE = 64_000;
    static final int SAFE_FIXED_BITRATE = 1_200_000;
    private static final long CONTAINER_RESERVE_BYTES = 650_000L;
    private static final int MIN_BITRATE = 350_000;
    private static final int STEP = 50_000;

    private RoundVideoBitratePolicy() {}

    // ADAPTIVE is a stored mode, not a fixed rate to scale for dual-camera frames.
    static int forFrame(int setting, boolean tall) {
        return tall && setting != ADAPTIVE ? setting * 3 / 2 : setting;
    }

    static int target(long elapsedMs, long videoBytes, long maxDurationMs) {
        long remainingMs = Math.max(1000L, maxDurationMs - elapsedMs);
        long remainingBytes = Math.max(0L, videoBudget(maxDurationMs) - videoBytes);
        // Give the start extra quality, fading the boost over the first 12 seconds.
        long boost = 700_000L * Math.max(0L, 12_000L - elapsedMs) / 12_000L;
        return quantize(remainingBytes * 8000L / remainingMs + boost);
    }

    static int fallback(long durationMs, int attempt) {
        long budgetRate = videoBudget(durationMs) * 8000L / Math.max(1L, durationMs);
        return quantize(Math.min(SAFE_FIXED_BITRATE, budgetRate * (attempt == 0 ? 85 : 60) / 100));
    }

    private static long videoBudget(long durationMs) {
        return Math.max(0L, FILE_LIMIT_BYTES - CONTAINER_RESERVE_BYTES
                - AUDIO_BITRATE * durationMs / 8000L);
    }

    private static int quantize(long bitrate) {
        long bounded = Math.max(MIN_BITRATE, Math.min(ADAPTIVE, bitrate));
        return (int) (bounded / STEP * STEP);
    }
}
