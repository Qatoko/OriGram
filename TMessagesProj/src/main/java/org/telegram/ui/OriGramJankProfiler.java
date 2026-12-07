package org.telegram.ui;

import android.app.Activity;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.SystemClock;
import android.view.FrameMetrics;
import android.view.Window;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Locale;

/** Opt-in, bounded frame timing capture. No message/account contents or stack traces. */
public final class OriGramJankProfiler {
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final int MAX_SLOW = 24;
    private static OriGramJankProfiler active;
    private static String lastReport;
    private final Window window;
    private final HandlerThread worker;
    private final long startMs = SystemClock.elapsedRealtime();
    private final long nominalBudgetNs;
    private final float refreshRate;
    private final long[] histogram = new long[501];
    private final ArrayList<SlowFrame> slowest = new ArrayList<>();
    private long frames, slow, severe, droppedCallbacks, totalNs, maxNs;
    private boolean closed;
    private final Window.OnFrameMetricsAvailableListener listener = this::onFrame;
    private final Runnable timeout = OriGramJankProfiler::stop;

    private OriGramJankProfiler(Activity activity) {
        window = activity.getWindow();
        float hz = activity.getWindowManager().getDefaultDisplay().getRefreshRate();
        refreshRate = hz > 0 ? hz : 60f;
        nominalBudgetNs = Math.round(1000000000d / refreshRate);
        worker = new HandlerThread("OriGramFrameCapture");
        worker.start();
    }

    public static boolean isRunning() { return active != null; }
    public static boolean hasReport() { return lastReport != null; }
    public static String getReport() { return lastReport; }

    public static boolean start(Activity activity) {
        if (active != null || activity == null || activity.isFinishing()
                || Build.VERSION.SDK_INT < 24) return false;
        OriGramJankProfiler profiler = new OriGramJankProfiler(activity);
        try {
            profiler.window.addOnFrameMetricsAvailableListener(profiler.listener, new Handler(profiler.worker.getLooper()));
        } catch (RuntimeException e) {
            profiler.worker.quitSafely();
            return false;
        }
        active = profiler;
        MAIN.postDelayed(profiler.timeout, 120000);
        return true;
    }

    public static void stop() {
        OriGramJankProfiler profiler = active;
        if (profiler == null) return;
        active = null;
        MAIN.removeCallbacks(profiler.timeout);
        try {
            profiler.window.removeOnFrameMetricsAvailableListener(profiler.listener);
        } catch (RuntimeException ignored) {
        }
        lastReport = profiler.finish();
        profiler.worker.quitSafely();
    }

    private synchronized void onFrame(Window window, FrameMetrics metrics, int dropped) {
        if (closed) return;
        droppedCallbacks += dropped;
        long duration = metrics.getMetric(FrameMetrics.TOTAL_DURATION);
        if (duration < 0) return;
        long deadline = Build.VERSION.SDK_INT >= 31 ? metrics.getMetric(FrameMetrics.DEADLINE) : -1;
        if (deadline <= 0) deadline = nominalBudgetNs;
        frames++;
        totalNs += duration;
        maxNs = Math.max(maxNs, duration);
        histogram[(int) Math.min(histogram.length - 1, duration / 1000000)]++;
        if (duration <= deadline) return;
        slow++;
        if (duration >= deadline * 2) severe++;
        if (slowest.size() >= MAX_SLOW && slowest.get(slowest.size() - 1).total >= duration) return;
        slowest.add(new SlowFrame(SystemClock.elapsedRealtime() - startMs, duration, deadline,
                metrics.getMetric(FrameMetrics.INPUT_HANDLING_DURATION),
                metrics.getMetric(FrameMetrics.ANIMATION_DURATION),
                metrics.getMetric(FrameMetrics.LAYOUT_MEASURE_DURATION),
                metrics.getMetric(FrameMetrics.DRAW_DURATION),
                metrics.getMetric(FrameMetrics.SYNC_DURATION),
                metrics.getMetric(FrameMetrics.COMMAND_ISSUE_DURATION),
                metrics.getMetric(FrameMetrics.SWAP_BUFFERS_DURATION)));
        slowest.sort(Comparator.comparingLong((SlowFrame frame) -> frame.total).reversed());
        if (slowest.size() > MAX_SLOW) slowest.remove(slowest.size() - 1);
    }

    private synchronized String finish() {
        closed = true;
        StringBuilder out = new StringBuilder("OriGram frame timing report\n");
        out.append(String.format(Locale.US, "Android %d | initial refresh %.1f Hz | nominal budget %.2f ms\n",
                Build.VERSION.SDK_INT, refreshRate, nominalBudgetNs / 1e6));
        out.append(String.format(Locale.US, "Recording %.1f s | measured frames %d | lost metric callbacks %d\n",
                (SystemClock.elapsedRealtime() - startMs) / 1000d, frames, droppedCallbacks));
        out.append(String.format(Locale.US, "Over budget %d (%.1f%%) | >=2x budget %d\n",
                slow, frames == 0 ? 0d : 100d * slow / frames, severe));
        if (frames > 0) {
            out.append(String.format(Locale.US, "Mean %.2f ms | p50 %s ms | p95 %s ms | p99 %s ms | max %.2f ms\n",
                    totalNs / (frames * 1e6), percentile(.50), percentile(.95), percentile(.99), maxNs / 1e6));
        }
        out.append("Slowest frames (callback time from start; all durations in ms):\n");
        out.append("time | total | budget | input | animation | layout/measure | draw | sync | commands | swap\n");
        for (SlowFrame frame : slowest) {
            out.append(String.format(Locale.US, "%.3fs | %.2f | %.2f | %.2f | %.2f | %.2f | %.2f | %.2f | %.2f | %.2f\n",
                    frame.time / 1000d, frame.total / 1e6, frame.budget / 1e6,
                    frame.input / 1e6, frame.animation / 1e6, frame.layout / 1e6, frame.draw / 1e6,
                    frame.sync / 1e6, frame.commands / 1e6, frame.swap / 1e6));
        }
        out.append("FrameMetrics durations are not an FPS trace or a method-level CPU profile. No personal content collected.\n");
        return out.toString();
    }

    private String percentile(double fraction) {
        long target = (long) Math.ceil(frames * fraction), cumulative = 0;
        for (int i = 0; i < histogram.length; i++) {
            cumulative += histogram[i];
            if (cumulative >= target) return i == histogram.length - 1 ? "500+" : Integer.toString(i);
        }
        return "n/a";
    }

    private static final class SlowFrame {
        final long time, total, budget, input, animation, layout, draw, sync, commands, swap;
        SlowFrame(long time, long total, long budget, long input, long animation, long layout,
                  long draw, long sync, long commands, long swap) {
            this.time = time; this.total = total; this.budget = budget;
            this.input = input; this.animation = animation; this.layout = layout;
            this.draw = draw; this.sync = sync; this.commands = commands; this.swap = swap;
        }
    }
}
