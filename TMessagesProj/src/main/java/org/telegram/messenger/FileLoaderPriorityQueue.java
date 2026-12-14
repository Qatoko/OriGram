package org.telegram.messenger;

import java.util.ArrayList;

public class FileLoaderPriorityQueue {

    public static final int TYPE_SMALL = 0;
    public static final int TYPE_LARGE = 1;
    public static final int PRIORITY_VALUE_MAX = DownloadQueueOrder.HIGH_PRIORITY;
    public static final int PRIORITY_VALUE_NORMAL = 1 << 16;
    public static final int PRIORITY_VALUE_LOW = 0;

    private final int type;
    private final int currentAccount;
    private final DispatchQueue2 workerQueue;
    private final ArrayList<FileLoadOperation> allOperations = new ArrayList<>();
    private final ArrayList<FileLoadOperation> selectedOperations = new ArrayList<>();
    private final DownloadQueueOrder<FileLoadOperation> largeOrder;

    private boolean checkOperationsScheduled;
    private final Runnable checkOperationsRunnable = () -> {
        checkOperationsScheduled = false;
        checkLoadingOperationInternal();
    };

    // A visible story blocks size-based preemption, so only one recheck can be due.
    private boolean recheckScheduled;
    private final Runnable recheckRunnable = () -> {
        recheckScheduled = false;
        checkLoadingOperations();
    };

    FileLoaderPriorityQueue(int currentAccount, int type, DispatchQueue2 workerQueue) {
        this.currentAccount = currentAccount;
        this.type = type;
        this.workerQueue = workerQueue;
        largeOrder = type == TYPE_LARGE && FileLoadOperation.isDownloadV9Enabled()
                ? new DownloadQueueOrder<>() : null;
    }

    public void add(FileLoadOperation operation) {
        if (operation == null) {
            return;
        }
        if (largeOrder == null) {
            DownloadQueueOrder.insertByPriority(allOperations, operation, FileLoadOperation::getPriority);
        } else if (!allOperations.contains(operation)) {
            // The coalesced scheduling pass orders the entire batch.
            largeOrder.register(operation);
            allOperations.add(operation);
        }
    }

    private boolean removeCancelled(FileLoadOperation operation) {
        if (!allOperations.remove(operation)) return false;
        if (largeOrder != null) largeOrder.cancel(operation);
        return true;
    }

    public void cancelOriGramUpdate(FileLoadOperation operation) {
        if (operation == null) return;
        boolean removed = removeCancelled(operation);
        // The transfer may already have reached its final file rename.
        operation.discardOriGramUpdate();
        if (removed) checkLoadingOperations();
    }

    public void cancel(FileLoadOperation operation) {
        if (operation != null && removeCancelled(operation)) {
            operation.cancel();
            // The async failure callback cannot advance an already removed operation.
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
        if (largeOrder == null) {
            DownloadQueueOrder.insertByPriority(allOperations, operation, FileLoadOperation::getPriority);
        } else if (releasedPlayback) {
            largeOrder.releasePlayback(operation);
        }
        checkLoadingOperations();
    }

    public void checkLoadingOperations() {
        checkLoadingOperations(false);
    }

    public void checkLoadingOperations(boolean immediate) {
        if (immediate) {
            if (checkOperationsScheduled) workerQueue.cancelRunnable(checkOperationsRunnable);
            checkOperationsRunnable.run();
        } else if (!checkOperationsScheduled) {
            checkOperationsScheduled = workerQueue.postRunnable(checkOperationsRunnable, 20);
        }
    }

    private FileLoadOperation orderLargeDownloads(int max, long now) {
        if (largeOrder != null) {
            for (int i = 0; i < allOperations.size(); i++) {
                FileLoadOperation operation = allOperations.get(i);
                boolean ordinary = operation.isV9OrdinaryLargeDownload();
                largeOrder.snapshot(operation, operation.getPriority(), ordinary, operation.preFinished,
                        ordinary ? operation.v9RemainingBytes() : 0, now);
            }
            largeOrder.sort(allOperations);
        }

        FileLoadOperation first = allOperations.isEmpty() ? null : allOperations.get(0);
        boolean waitForStory = first != null && first.isStory && first.getPriority() >= PRIORITY_VALUE_MAX
                && !first.preFinished && !first.hasStoryStartData();
        long delay = 0;
        if (waitForStory) {
            delay = 250;
        } else if (largeOrder != null) {
            delay = largeOrder.preempt(allOperations, max, now);
        }
        if (recheckScheduled) workerQueue.cancelRunnable(recheckRunnable);
        recheckScheduled = delay > 0 && workerQueue.postRunnable(recheckRunnable, delay);
        return waitForStory ? first : null;
    }

    private void checkLoadingOperationInternal() {
        MessagesController controller = MessagesController.getInstance(currentAccount);
        int max = type == TYPE_LARGE ? controller.config.largeQueueMaxActiveOperations.get()
                : controller.config.smallQueueMaxActiveOperations.get();
        if (largeOrder != null) max = Math.min(max, DownloadQueueOrder.MAX_ACTIVE);
        long now = android.os.SystemClock.elapsedRealtime();
        FileLoadOperation visibleStory = type == TYPE_LARGE ? orderLargeDownloads(max, now) : null;

        selectedOperations.clear();
        int lastPriority = 0;
        boolean pauseAllNextOperations = false;
        for (int i = 0; i < allOperations.size(); i++) {
            FileLoadOperation operation = allOperations.get(i);
            // On a fast connection the visible story's own thumbnail and video load together.
            boolean blockedByStory = visibleStory != null && operation != visibleStory
                    && !(operation.parentObject == visibleStory.parentObject && DownloadSpeedEstimator.isFast());
            boolean selected = false;
            if (!blockedByStory) {
                int priority = operation.getPriority();
                if (i > 0 && !pauseAllNextOperations) {
                    FileLoadOperation previous = allOperations.get(i - 1);
                    boolean afterStory = type == TYPE_LARGE && previous.isStory
                            && previous.getPriority() >= PRIORITY_VALUE_MAX;
                    pauseAllNextOperations = (afterStory && priority <= PRIORITY_VALUE_LOW)
                            || (lastPriority > PRIORITY_VALUE_LOW && priority == PRIORITY_VALUE_LOW);
                }
                if (!operation.preFinished) {
                    selected = !pauseAllNextOperations && selectedOperations.size() < max;
                    lastPriority = priority;
                }
            }
            if (largeOrder != null) largeOrder.setActive(operation, selected, now);
            if (selected) {
                selectedOperations.add(operation);
            } else if ((blockedByStory || !operation.preFinished) && operation.wasStarted()) {
                operation.pause();
            }
        }
        // Pause displaced operations before any newly selected transfer starts.
        for (int i = 0; i < selectedOperations.size(); i++) {
            selectedOperations.get(i).start();
        }
        selectedOperations.clear();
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
