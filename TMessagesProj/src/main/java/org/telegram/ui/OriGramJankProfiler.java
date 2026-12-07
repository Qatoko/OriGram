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
    private final long startNs = SystemClock.elapsedRealtimeNanos();
    private final ArrayList<Operation> operations = new ArrayList<>();
    private long exactRepeatedMetrics;
    private long possibleRepeatedMetrics, previousDuration = -1, previousAnimation = -1, previousLayout = -1,
            previousDraw = -1, previousUnknown = -1, previousGpu = -1, previousVsync = -1, previousIntended = -1;
    private final long nominalBudgetNs;
    private final float refreshRate;
    private final long[] histogram = new long[501];
    private final ArrayList<SlowFrame> slowest = new ArrayList<>();
    private long frames, slow, severe, droppedCallbacks, totalNs, maxNs;
    private long systemDeadlineFrames, systemDeadlineMisses, invalidDeadlines;
    private long minDeadline = Long.MAX_VALUE, maxDeadline = Long.MIN_VALUE;
    private long over16ms, over33ms, over100ms;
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

    // Call only from the UI thread, with constant operation names and no user data.
    public static long beginOperation() {
        return active == null ? 0 : SystemClock.elapsedRealtimeNanos();
    }

    public static void endOperation(String name, long start) {
        OriGramJankProfiler profiler = active;
        if (start == 0 || profiler == null || start < profiler.startNs) return;
        long duration = SystemClock.elapsedRealtimeNanos() - start;
        if (duration < 1000000) return;
        // Keep only the longest 80 operations, in bounded memory.
        ArrayList<Operation> list = profiler.operations;
        if (list.size() == 80 && list.get(79).duration >= duration) return;
        list.add(new Operation(name, start - profiler.startNs, duration));
        list.sort(Comparator.comparingLong((Operation op) -> op.duration).reversed());
        if (list.size() > 80) list.remove(80);
    }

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
        // A system deadline is not the same as the initial display refresh interval.
        // Keep both measures independent, and retain the actual value for diagnosis.
        long animation = metrics.getMetric(FrameMetrics.ANIMATION_DURATION);
        long layout = metrics.getMetric(FrameMetrics.LAYOUT_MEASURE_DURATION);
        long draw = metrics.getMetric(FrameMetrics.DRAW_DURATION);
        long unknown = metrics.getMetric(FrameMetrics.UNKNOWN_DELAY_DURATION);
        long gpu = Build.VERSION.SDK_INT >= 31 ? metrics.getMetric(FrameMetrics.GPU_DURATION) : -1;
        long vsync = metrics.getMetric(FrameMetrics.VSYNC_TIMESTAMP);
        long intended = metrics.getMetric(FrameMetrics.INTENDED_VSYNC_TIMESTAMP);
        // Distinguish suspicious pairs from exact timestamp matches. Only discard
        // callbacks with identical timestamps and matching timing signatures.
        if (duration == previousDuration && animation == previousAnimation && layout == previousLayout
                && draw == previousDraw && unknown == previousUnknown && gpu == previousGpu) {
            possibleRepeatedMetrics++;
        }
        if (vsync > 0 && intended > 0 && vsync == previousVsync && intended == previousIntended
                && duration == previousDuration && animation == previousAnimation && layout == previousLayout
                && draw == previousDraw && unknown == previousUnknown && gpu == previousGpu) {
            exactRepeatedMetrics++;
            return;
        }
        previousDuration = duration; previousAnimation = animation; previousLayout = layout;
        previousDraw = draw; previousUnknown = unknown; previousGpu = gpu;
        previousVsync = vsync; previousIntended = intended;
        if (deadline > 0) {
            minDeadline = Math.min(minDeadline, deadline);
            maxDeadline = Math.max(maxDeadline, deadline);
        }
        // Multi-second deadline values seen on some devices are not a useful
        // frame budget. Preserve raw extrema but exclude those from miss counts.
        if (deadline > 0 && deadline <= 1000000000L) {
            systemDeadlineFrames++;
            if (duration >= deadline) systemDeadlineMisses++;
        } else {
            invalidDeadlines++;
        }
        frames++;
        totalNs += duration;
        maxNs = Math.max(maxNs, duration);
        histogram[(int) Math.min(histogram.length - 1, duration / 1000000)]++;
        if (duration > nominalBudgetNs) slow++;
        if (duration >= nominalBudgetNs * 2) severe++;
        if (duration >= 16666667L) over16ms++;
        if (duration >= 33333333L) over33ms++;
        if (duration >= 100000000L) over100ms++;
        // Always retain the longest frames, even if Android reports no missed deadline.
        if (slowest.size() >= MAX_SLOW && slowest.get(slowest.size() - 1).total >= duration) return;
        slowest.add(new SlowFrame(SystemClock.elapsedRealtime() - startMs, duration, deadline,
                metrics.getMetric(FrameMetrics.INPUT_HANDLING_DURATION),
                metrics.getMetric(FrameMetrics.ANIMATION_DURATION),
                metrics.getMetric(FrameMetrics.LAYOUT_MEASURE_DURATION),
                metrics.getMetric(FrameMetrics.DRAW_DURATION),
                metrics.getMetric(FrameMetrics.SYNC_DURATION),
                metrics.getMetric(FrameMetrics.COMMAND_ISSUE_DURATION),
                metrics.getMetric(FrameMetrics.SWAP_BUFFERS_DURATION),
                metrics.getMetric(FrameMetrics.UNKNOWN_DELAY_DURATION),
                Build.VERSION.SDK_INT >= 31 ? metrics.getMetric(FrameMetrics.GPU_DURATION) : -1,
                metrics.getMetric(FrameMetrics.VSYNC_TIMESTAMP) - metrics.getMetric(FrameMetrics.INTENDED_VSYNC_TIMESTAMP)));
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
        out.append(String.format(Locale.US, "Above initial refresh interval %d (%.1f%%) | >=2x interval %d\n",
                slow, frames == 0 ? 0d : 100d * slow / frames, severe));
        out.append(String.format(Locale.US, "Duration >=16.67 ms: %d | >=33.33 ms: %d | >=100 ms: %d\n",
                over16ms, over33ms, over100ms));
        out.append(String.format(Locale.US, "Repeated consecutive timing signatures %d | identical vsync timestamps and timings %d (excluded from totals)\n",
                possibleRepeatedMetrics, exactRepeatedMetrics));
        out.append(String.format(Locale.US, "System deadline misses %d / %d | unavailable/implausible %d\n",
                systemDeadlineMisses, systemDeadlineFrames, invalidDeadlines));
        if (maxDeadline != Long.MIN_VALUE) {
            out.append(String.format(Locale.US, "Raw positive system deadline min %.3f ms | max %.3f ms\n",
                    minDeadline / 1e6, maxDeadline / 1e6));
        }
        if (frames > 0) {
            out.append(String.format(Locale.US, "Mean %.2f ms | p50 %s ms | p95 %s ms | p99 %s ms | max %.2f ms\n",
                    totalNs / (frames * 1e6), percentile(.50), percentile(.95), percentile(.99), maxNs / 1e6));
        }
        out.append("Slowest frames (callback time from start; all durations in ms):\n");
        out.append("time | total | raw deadline | input | animation | layout/measure | draw | sync | commands | swap | unknown delay | GPU | vsync delay\n");
        for (SlowFrame frame : slowest) {
            out.append(String.format(Locale.US, "%.3fs | %.2f | %.2f | %.2f | %.2f | %.2f | %.2f | %.2f | %.2f | %.2f | %.2f | %.2f | %.2f\n",
                    frame.time / 1000d, frame.total / 1e6, frame.budget / 1e6,
                    frame.input / 1e6, frame.animation / 1e6, frame.layout / 1e6, frame.draw / 1e6,
                    frame.sync / 1e6, frame.commands / 1e6, frame.swap / 1e6,
                    frame.unknown / 1e6, frame.gpu / 1e6, frame.vsyncDelay / 1e6));
        }
        out.append("Main-thread operation timings (nested durations overlap; sorted by duration):\n");
        out.append("start | duration | operation\n");
        for (Operation op : operations) {
            out.append(String.format(Locale.US, "%.3fs | %.2f ms | %s\n", op.start / 1e9, op.duration / 1e6, op.name));
        }
        out.append("Refresh interval thresholds are indicative, not missed-vsync counts. System deadlines are reported separately.\n");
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

    private static final class Operation {
        final String name;
        final long start, duration;
        Operation(String name, long start, long duration) {
            this.name = name;
            this.start = start;
            this.duration = duration;
        }
    }

    private static final class SlowFrame {
        final long time, total, budget, input, animation, layout, draw, sync, commands, swap, unknown, gpu, vsyncDelay;
        SlowFrame(long time, long total, long budget, long input, long animation, long layout,
                  long draw, long sync, long commands, long swap, long unknown, long gpu, long vsyncDelay) {
            this.time = time; this.total = total; this.budget = budget;
            this.input = input; this.animation = animation; this.layout = layout;
            this.draw = draw; this.sync = sync; this.commands = commands; this.swap = swap;
            this.unknown = unknown; this.gpu = gpu; this.vsyncDelay = vsyncDelay;
        }
    }
}
