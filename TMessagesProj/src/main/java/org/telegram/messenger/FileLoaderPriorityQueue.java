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

    private static int v9PriorityBand(FileLoadOperation operation) {
        int p = operation.getPriority();
        return p == Integer.MAX_VALUE ? 3 : p >= PRIORITY_VALUE_MAX ? 2
                : p > PRIORITY_VALUE_LOW ? 1 : 0;
    }

    private void sortV9Queue() {
        // Populate before comparison: comparators must not mutate arrival order.
        for (FileLoadOperation operation : allOperations) {
            if (!v9Arrival.containsKey(operation)) {
                v9Arrival.put(operation, ++v9NextArrival);
            }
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
            // Keep the selected downloads stable within their priority band.
            // New files compete only for a free slot, smallest first.
            boolean activeA = v9PreviousActive.contains(a), activeB = v9PreviousActive.contains(b);
            if (activeA != activeB) {
                return activeA ? -1 : 1;
            }
            if (!activeA) {
                int size = Long.compare(a.totalBytesCount, b.totalBytesCount);
                if (size != 0) {
                    return size;
                }
            }
            return Long.compare(v9Arrival.get(a), v9Arrival.get(b));
        });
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
        if (stable && !v9Arrival.containsKey(operation)) {
            v9Arrival.put(operation, ++v9NextArrival);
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
        if (stable) {
            sortV9Queue();
        }
    }

    public void cancel(FileLoadOperation operation) {
        if (operation == null) {
            return;
        }
        if (allOperations.remove(operation)) {
            v9Arrival.remove(operation);
            v9PreviousActive.remove(operation);
            operation.cancel();
            // The async failure callback cannot advance the queue: cancel() already
            // removed the operation, so FileLoader.checkDownloadQueue sees false.
            // Coalesce batch cancellations, then refill the newly freed slot(s).
            checkLoadingOperations();
        }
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
        if (stable) {
            max = Math.min(max, 2);
            sortV9Queue();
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
                    + " activeBytes=" + v9ActiveSizes(tmpListOperations));
            v9PreviousActive.clear();
            v9PreviousActive.addAll(tmpListOperations);
        }
        for (int i = 0; i < tmpListOperations.size(); i++) {
            tmpListOperations.get(i).start();
        }
    }

    private static String v9ActiveSizes(ArrayList<FileLoadOperation> operations) {
        StringBuilder sizes = new StringBuilder();
        for (FileLoadOperation operation : operations) {
            if (sizes.length() != 0) {
                sizes.append(',');
            }
            sizes.append(operation.totalBytesCount);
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
