package org.telegram.messenger;



import java.util.ArrayList;

public class FileLoaderPriorityQueue {

    public static final int TYPE_SMALL = 0;
    public static final int TYPE_LARGE = 1;
    String name;
    int type;
    int currentAccount;

    public ArrayList<FileLoadOperation> allOperations = new ArrayList<>();
    public ArrayList<FileLoadOperation> tmpListOperations = new ArrayList<>();

    // Queue-thread only; weak keys preserve FIFO across remove/add priority refreshes
    // without retaining finished operations.
    private final java.util.WeakHashMap<FileLoadOperation, Long> v9Arrival = new java.util.WeakHashMap<>();
    private long v9NextArrival;
    private final ArrayList<FileLoadOperation> v9PreviousActive = new ArrayList<>();
    private static final long V9_PREEMPT_INTERVAL_MS = 10_000L;
    private static final long V9_FAIR_WAIT_MS = 120_000L;
    private static final long V9_FINISH_BYTES = 32L * 1024 * 1024;
    private long v9LastPreemption = -V9_PREEMPT_INTERVAL_MS;
    private final java.util.WeakHashMap<FileLoadOperation, Long> v9WaitingSince = new java.util.WeakHashMap<>();
    private final java.util.WeakHashMap<FileLoadOperation, Boolean> v9Protected = new java.util.WeakHashMap<>();
    private final java.util.HashMap<FileLoadOperation, Long> v9Remaining = new java.util.HashMap<>();
    private final Runnable v9RecheckRunnable = () -> checkLoadingOperations();

    private static int v9PriorityBand(FileLoadOperation operation) {
        int p = operation.getPriority();
        return p == Integer.MAX_VALUE ? 3 : p >= PRIORITY_VALUE_MAX ? 2
                : p > PRIORITY_VALUE_LOW ? 1 : 0;
    }

    private boolean v9Aged(FileLoadOperation operation, long now) {
        Long since = v9WaitingSince.get(operation);
        return since != null && now - since >= V9_FAIR_WAIT_MS;
    }

    private void sortV9Queue(long now) {
        // Snapshot all remaining sizes once, outside the comparator.
        // Keep Telegram's ordered list for priority gates and queue positions.
        v9Remaining.clear();
        for (FileLoadOperation operation : allOperations) {
            if (!v9Arrival.containsKey(operation)) {
                v9Arrival.put(operation, ++v9NextArrival);
            }
            if (!v9PreviousActive.contains(operation) && !v9WaitingSince.containsKey(operation)) {
                v9WaitingSince.put(operation, now);
            }
            v9Remaining.put(operation, operation.v9RemainingBytes());
        }
        allOperations.sort((a, b) -> {
            int band = Integer.compare(v9PriorityBand(b), v9PriorityBand(a));
            if (band != 0) {
                return band;
            }
            boolean ordinaryA = a.isV9OrdinaryLargeDownload(), ordinaryB = b.isV9OrdinaryLargeDownload();
            if (ordinaryA != ordinaryB) {
                return ordinaryA ? 1 : -1;
            }
            if (!ordinaryA) {
                return Integer.compare(b.getPriority(), a.getPriority());
            }
            boolean activeA = v9PreviousActive.contains(a), activeB = v9PreviousActive.contains(b);
            if (activeA != activeB) {
                return activeA ? -1 : 1;
            }
            if (!activeA) {
                // Older waiting jobs get the next free slot, then run to completion
                // unless Telegram's higher-priority interactive traffic needs it.
                boolean agedA = v9Aged(a, now), agedB = v9Aged(b, now);
                if (agedA != agedB) {
                    return agedA ? -1 : 1;
                }
                int order = agedA
                        ? Long.compare(v9WaitingSince.get(a), v9WaitingSince.get(b))
                        : Long.compare(v9Remaining.get(a), v9Remaining.get(b));
                if (order != 0) {
                    return order;
                }
            }
            return Long.compare(v9Arrival.get(a), v9Arrival.get(b));
        });
    }

    private void maybePreemptV9(int max, long now) {
        workerQueue.cancelRunnable(v9RecheckRunnable);
        if (max <= 0 || allOperations.isEmpty()) {
            return;
        }
        FileLoadOperation first = allOperations.get(0);
        if (first.isStory && first.getPriority() >= PRIORITY_VALUE_MAX
                && !first.preFinished && !first.hasStoryStartData()) {
            return;
        }

        // At most two occupied slots; no pairwise comparison of queued files.
        int[] active = new int[max];
        int count = 0;
        int next = 0;
        for (; next < allOperations.size() && count < max; next++) {
            if (!allOperations.get(next).preFinished) {
                active[count++] = next;
            }
        }
        if (count < max) {
            return;
        }

        for (int i = next; i < allOperations.size(); i++) {
            FileLoadOperation candidate = allOperations.get(i);
            if (candidate.preFinished || !candidate.isV9OrdinaryLargeDownload()
                    || v9PreviousActive.contains(candidate)) {
                continue;
            }
            long remaining = v9Remaining.get(candidate);
            if (remaining <= 0) {
                continue;
            }
            int victimIndex = -1;
            long victimRemaining = 0;
            for (int j = 0; j < count; j++) {
                int index = active[j];
                FileLoadOperation victim = allOperations.get(index);
                if (!v9PreviousActive.contains(victim) || !victim.isV9OrdinaryLargeDownload()
                        || v9PriorityBand(candidate) != v9PriorityBand(victim)
                        || v9Protected.containsKey(victim)) {
                    continue;
                }
                long bytes = v9Remaining.get(victim);
                // At least 30% less remaining data; protect near-finished jobs.
                if (bytes <= V9_FINISH_BYTES || remaining > bytes - bytes / 10 * 3) {
                    continue;
                }
                if (bytes > victimRemaining) {
                    victimIndex = index;
                    victimRemaining = bytes;
                }
            }
            if (victimIndex < 0) {
                continue;
            }
            long cooldown = V9_PREEMPT_INTERVAL_MS - (now - v9LastPreemption);
            if (cooldown > 0) {
                // One deferred reconsideration, not polling progress every second.
                workerQueue.postRunnable(v9RecheckRunnable, cooldown);
                return;
            }
            // Same priority band, ordinary downloads only. The native pass pauses
            // the displaced operation (not cancel), then starts the new one.
            java.util.Collections.swap(allOperations, victimIndex, i);
            v9LastPreemption = now;
            android.util.Log.i("OriGramDownload", "queue v=9.2 preempt account=" + currentAccount
                    + " name=" + name + " fromRemaining=" + victimRemaining
                    + " toRemaining=" + remaining);
            return;
        }
    }

    public final static int PRIORITY_VALUE_MAX = (1 << 20);
    public final static int PRIORITY_VALUE_NORMAL = (1 << 16);
    public final static int PRIORITY_VALUE_LOW = 0;

    final DispatchQueue2 workerQueue;

    boolean checkOperationsScheduled = false;
    private final Runnable checkVisibleStoryRunnable = () -> checkLoadingOperations();

    Runnable checkOperationsRunnable = () -> {
        checkLoadingOperationInternal();
        checkOperationsScheduled = false;
    };

    FileLoaderPriorityQueue(int currentAccount, String name, int type, DispatchQueue2 workerQueue) {
        this.currentAccount = currentAccount;
        this.name = name;
        this.type = type;
        this.workerQueue = workerQueue;
    }

    public void add(FileLoadOperation operation) {
        if (operation == null) {
            return;
        }
        boolean stable = type == TYPE_LARGE && FileLoadOperation.isDownloadV9Enabled();
        if (stable) {
            if (!v9Arrival.containsKey(operation)) {
                v9Arrival.put(operation, ++v9NextArrival);
            }
            // An unchanged existing entry need not be reinserted. Priority
            // changes are sorted by the coalesced check on fileLoaderQueue.
            if (allOperations.contains(operation)) {
                return;
            }
        }
        int index = -1;
        for (int i = 0; i < allOperations.size(); i++) {
            if (allOperations.get(i) == operation) {
                allOperations.remove(i);
                i--;
            }
        }
        for (int i = 0; i < allOperations.size(); i++) {
            if (operation.getPriority() > allOperations.get(i).getPriority()) {
                index = i;
                break;
            }
        }
        if (index >= 0) {
            allOperations.add(index, operation);
        } else {
            allOperations.add(operation);
        }
        // V9 ordering is rebuilt only in the coalesced scheduling pass.
    }

    public void cancel(FileLoadOperation operation) {
        if (operation == null) {
            return;
        }
        if (allOperations.remove(operation)) {
            v9Arrival.remove(operation);
            v9WaitingSince.remove(operation);
            v9Protected.remove(operation);
            v9PreviousActive.remove(operation);
            operation.cancel();
            // The async failure callback cannot advance the queue: cancel() already
            // removed the operation, so FileLoader.checkDownloadQueue sees false.
            // Coalesce batch cancellations, then refill the newly freed slot(s).
            checkLoadingOperations();
        }
    }

    // FileLoader queue only. A playback slot is temporary; after leaving the
    // viewer, select the next ordinary file by remaining size without disturbing
    // other active downloads or their waiting-time protection.
    void onV94VideoPriorityChanged(FileLoadOperation operation, boolean releasedPlayback) {
        if (!allOperations.contains(operation)) {
            return;
        }
        if (releasedPlayback) {
            v9PreviousActive.remove(operation);
        }
        checkLoadingOperations();
    }

    public void checkLoadingOperations() {
        checkLoadingOperations(false);
    }

    public void checkLoadingOperations(boolean immediate) {
        if (immediate) {
            workerQueue.cancelRunnable(checkOperationsRunnable);
            checkOperationsRunnable.run();
            return;
        }
        if (checkOperationsScheduled) {
            return;
        }
        checkOperationsScheduled = true;
        workerQueue.cancelRunnable(checkOperationsRunnable);
        workerQueue.postRunnable(checkOperationsRunnable, 20);
    }

    private void checkLoadingOperationInternal() {
        int activeCount = 0;
        int lastPriority = 0;
        boolean pauseAllNextOperations = false;
        int max = type == TYPE_LARGE ? MessagesController.getInstance(currentAccount).config.largeQueueMaxActiveOperations.get() : MessagesController.getInstance(currentAccount).config.smallQueueMaxActiveOperations.get();
        boolean stable = type == TYPE_LARGE && FileLoadOperation.isDownloadV9Enabled();
        long now = android.os.SystemClock.elapsedRealtime();
        if (stable) {
            max = Math.min(max, 2);
            sortV9Queue(now);
            maybePreemptV9(max, now);
        }
        tmpListOperations.clear();
        // Until the visible story can be shown, other large downloads wait, as they would share its bandwidth.
        FileLoadOperation visibleStory = null;
        if (type == TYPE_LARGE && !allOperations.isEmpty()) {
            FileLoadOperation first = allOperations.get(0);
            if (first.isStory && first.getPriority() >= PRIORITY_VALUE_MAX && !first.preFinished && !first.hasStoryStartData()) {
                visibleStory = first;
                workerQueue.cancelRunnable(checkVisibleStoryRunnable);
                workerQueue.postRunnable(checkVisibleStoryRunnable, 250);
            }
        }
        for (int i = 0; i < allOperations.size(); i++) {
            FileLoadOperation prevOperation = i > 0 ? allOperations.get(i - 1) : null;
            FileLoadOperation operation = allOperations.get(i);
            // On a fast connection the visible story's own thumbnail and video load together.
            if (visibleStory != null && operation != visibleStory && !(operation.parentObject == visibleStory.parentObject && DownloadSpeedEstimator.isFast())) {
                if (operation.wasStarted()) {
                    operation.pause();
                }
                continue;
            }
            if (i > 0 && !pauseAllNextOperations) {
                if (type == TYPE_LARGE) {
                    if (prevOperation != null && prevOperation.isStory && prevOperation.getPriority() >= PRIORITY_VALUE_MAX && operation.getPriority() <= PRIORITY_VALUE_LOW) {
                        pauseAllNextOperations = true;
                    }
                }
                if (lastPriority > PRIORITY_VALUE_LOW && operation.getPriority() == PRIORITY_VALUE_LOW) {
                    pauseAllNextOperations = true;
                }
            }
            if (operation.preFinished) {
                //operation will not use connections
                //just skip
                max++;
//                if (BuildVars.DEBUG_PRIVATE_VERSION)
//                    FileLog.d("{"+name+"}.checkLoadingOperationInternal: #" + i + " "+operation.getFileName()+" priority="+operation.getPriority()+" isStory="+operation.isStory+" preFinished="+ operation.preFinished+" pauseAllNextOperations=" + pauseAllNextOperations + " max=" + max + " => skip");
                continue;
            } else if (!pauseAllNextOperations && i < max) {
//                if (BuildVars.DEBUG_PRIVATE_VERSION)
//                    FileLog.d("{"+name+"}.checkLoadingOperationInternal: #" + i + " " +operation.getFileName()+" priority="+operation.getPriority()+" isStory="+operation.isStory+" preFinished="+ operation.preFinished+" pauseAllNextOperations=" + pauseAllNextOperations + " max=" + max + " => start");
                tmpListOperations.add(operation);
                activeCount++;
            } else {
//                if (BuildVars.DEBUG_PRIVATE_VERSION)
//                    FileLog.d("{"+name+"}.checkLoadingOperationInternal: #" + i + " " +operation.getFileName()+" priority="+operation.getPriority()+" isStory="+operation.isStory+" preFinished="+ operation.preFinished+" pauseAllNextOperations=" + pauseAllNextOperations + " max=" + max + " => pause");
                if (operation.wasStarted()) {
                    operation.pause();
                }
            }
            lastPriority = operation.getPriority();
        }
        if (stable) {
            for (FileLoadOperation operation : v9PreviousActive) {
                if (!tmpListOperations.contains(operation) && allOperations.contains(operation)) {
                    v9WaitingSince.put(operation, now);
                }
            }
            for (FileLoadOperation operation : tmpListOperations) {
                if (operation.isV9OrdinaryLargeDownload() && v9Aged(operation, now)) {
                    v9Protected.put(operation, Boolean.TRUE);
                }
                v9WaitingSince.remove(operation);
            }
            v9Remaining.clear();
        }
        if (stable && !v9PreviousActive.equals(tmpListOperations)) {
            int retained = 0;
            for (FileLoadOperation operation : tmpListOperations) {
                if (v9PreviousActive.contains(operation)) {
                    retained++;
                }
            }
            android.util.Log.i("OriGramDownload", "queue v=9 account=" + currentAccount + " name=" + name
                    + " active=" + tmpListOperations.size() + " waiting=" + Math.max(0, allOperations.size() - tmpListOperations.size())
                    + " retained=" + retained
                    + " activeBytes=" + v9ActiveSizes(tmpListOperations, false)
                    + " activeRemaining=" + v9ActiveSizes(tmpListOperations, true));
            v9PreviousActive.clear();
            v9PreviousActive.addAll(tmpListOperations);
        }
        for (int i = 0; i < tmpListOperations.size(); i++) {
            tmpListOperations.get(i).start();
        }
    }

    private static String v9ActiveSizes(ArrayList<FileLoadOperation> operations, boolean remaining) {
        StringBuilder sizes = new StringBuilder();
        for (FileLoadOperation operation : operations) {
            if (sizes.length() != 0) {
                sizes.append(',');
            }
            sizes.append(remaining ? operation.v9RemainingBytes() : operation.totalBytesCount);
        }
        return sizes.toString();
    }

    public boolean remove(FileLoadOperation operation) {
        if (operation == null) {
            return false;
        }
        return allOperations.remove(operation);
    }

    public int getCount() {
        return allOperations.size();
    }

    public int getPosition(FileLoadOperation fileLoadOperation) {
        return allOperations.indexOf(fileLoadOperation);
    }
}
