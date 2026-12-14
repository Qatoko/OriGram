package org.telegram.messenger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;

public class DownloadQueueOrderTest {
    private static final long MIB = 1024L * 1024;

    private static final class Job {
        int priority = 1;
        long remaining;
        boolean ordinary = true;
        boolean preFinished;

        Job(int mib) {
            remaining = mib * MIB;
        }
    }

    private final DownloadQueueOrder<Job> order = new DownloadQueueOrder<>();
    private final ArrayList<Job> queue = new ArrayList<>();
    private final Job a = new Job(500), b = new Job(400), c = new Job(50), d = new Job(60);

    private void add(Job... jobs) {
        for (Job job : jobs) {
            order.register(job);
            queue.add(job);
        }
    }

    private void cancel(Job job) {
        queue.remove(job);
        order.cancel(job);
    }

    private long schedule(long now, int max) {
        for (Job job : queue) {
            order.snapshot(job, job.priority, job.ordinary, job.preFinished, job.remaining, now);
        }
        order.sort(queue);
        long delay = order.preempt(queue, max, now);
        int selected = 0;
        for (Job job : queue) {
            order.setActive(job, !job.preFinished && selected++ < max, now);
        }
        return delay;
    }

    private void insertSmall(Job job) {
        DownloadQueueOrder.insertByPriority(queue, job, item -> item.priority);
    }

    @Test public void smallVideoGainsAndReleasesPlaybackPriorityWithoutReaddingIt() {
        b.priority = 0;
        insertSmall(a);
        insertSmall(b);
        b.priority = Integer.MAX_VALUE;
        insertSmall(b);
        assertEquals(Arrays.asList(b, a), queue);
        b.priority = 0;
        insertSmall(b);
        assertEquals(Arrays.asList(a, b), queue);
    }

    @Test public void refreshingAnUnchangedSmallFilePreservesItsPlaceAmongTies() {
        insertSmall(a);
        insertSmall(b);
        insertSmall(c);
        insertSmall(b);
        assertEquals(Arrays.asList(a, b, c), queue);
    }

    @Test public void waitingFilesUseRemainingBytesThenOriginalArrival() {
        a.remaining = b.remaining = 80 * MIB;
        add(a, b, c);
        queue.remove(a);
        add(a); // A priority refresh must not assign a new FIFO number.
        assertEquals(0, schedule(0, 2));
        assertEquals(Arrays.asList(c, a, b), queue);
    }

    @Test public void twoSmallerArrivalsGetOneSwapPerIntervalEvenWithoutMoreEvents() {
        add(a, b);
        schedule(0, 2);
        add(c, d);
        assertEquals(10_000, schedule(100, 2));
        assertEquals(Arrays.asList(c, b), queue.subList(0, 2));
        assertEquals(1, schedule(10_099, 2));
        assertEquals(0, schedule(10_100, 2));
        assertEquals(Arrays.asList(d, c), queue.subList(0, 2));
    }

    @Test public void singleReplacementNeedsNoTimer() {
        add(a, b);
        schedule(0, 2);
        add(c);
        assertEquals(0, schedule(1, 2));
        assertEquals(Arrays.asList(c, b), queue.subList(0, 2));
    }

    @Test public void cancelledCandidateDoesNotDisplaceAnotherTransfer() {
        add(a, b);
        schedule(0, 2);
        add(c, d);
        assertEquals(10_000, schedule(1, 2));
        cancel(d);
        assertEquals(0, schedule(2, 2));
        assertEquals(Arrays.asList(b, c), queue.subList(0, 2));
    }

    @Test public void delayedDecisionUsesCurrentRemainingBytes() {
        add(a, b);
        schedule(0, 2);
        add(c, d);
        assertEquals(10_000, schedule(1, 2));
        b.remaining = 32 * MIB;
        c.remaining = 30 * MIB;
        assertEquals(0, schedule(10_001, 2));
        assertEquals(Arrays.asList(b, c), queue.subList(0, 2));
    }

    @Test public void exactlyThirtyTwoMiBRemainingIsProtected() {
        add(a);
        schedule(0, 1);
        a.remaining = 32 * MIB;
        c.remaining = MIB;
        add(c);
        assertEquals(0, schedule(1, 1));
        assertSame(a, queue.get(0));
    }

    @Test public void requiresThirtyPercentLessRemainingData() {
        add(a);
        schedule(0, 1);
        b.remaining = 351 * MIB;
        add(b);
        schedule(1, 1);
        assertSame(a, queue.get(0));
        b.remaining = 350 * MIB;
        schedule(2, 1);
        assertSame(b, queue.get(0));
    }

    @Test public void thresholdRoundsDownToWholeBytes() {
        a.remaining = 100 * MIB + 1;
        add(a);
        schedule(0, 1);
        b.remaining = 70 * MIB + 1;
        add(b);
        schedule(1, 1);
        assertSame(a, queue.get(0));
        b.remaining--;
        schedule(2, 1);
        assertSame(b, queue.get(0));
    }

    @Test public void playbackOutranksBulkAndReleasesTheSlotOnClose() {
        add(a, b, c);
        schedule(0, 2);
        a.priority = Integer.MAX_VALUE;
        a.ordinary = false;
        schedule(1, 2);
        assertSame(a, queue.get(0));
        a.priority = 1;
        a.ordinary = true;
        order.releasePlayback(a);
        schedule(2, 2);
        assertEquals(Arrays.asList(b, c), queue.subList(0, 2));
    }

    @Test public void agedWaiterKeepsItsTurnAfterSlotOpens() {
        add(b);
        schedule(0, 1);
        add(a);
        schedule(1, 1);
        cancel(b);
        add(c);
        schedule(120_001, 1);
        assertSame(a, queue.get(0));
        schedule(135_000, 1);
        assertSame(a, queue.get(0));
    }

    @Test public void preFinishedFilesDoNotOccupyASlotOrDisplaceRunningJobs() {
        add(a, b);
        schedule(0, 2);
        c.preFinished = true;
        c.priority = DownloadQueueOrder.HIGH_PRIORITY;
        add(c, d);
        assertEquals(0, schedule(1, 2));
        assertEquals(Arrays.asList(c, d, b, a), queue);
    }

    @Test public void smallerFileNeverPreemptsAHigherPriorityBand() {
        a.priority = DownloadQueueOrder.HIGH_PRIORITY;
        add(a);
        schedule(0, 1);
        add(c);
        assertEquals(0, schedule(1, 1));
        assertSame(a, queue.get(0));
    }
}
