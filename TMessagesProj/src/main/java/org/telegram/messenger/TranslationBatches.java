package org.telegram.messenger;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Owned by TranslateController under its lock. Keep sent batches cancellable until completion. */
final class TranslationBatches<B extends TranslationBatches.Batch> {
    static class Batch {
        final ArrayList<Integer> messageIds = new ArrayList<>();
        Runnable runnable;
        int reqId = -1;
        String language;
        int symbolsCount;
        boolean sent;
        boolean cancelled;
    }

    private final HashMap<Long, ArrayList<B>> dialogs = new HashMap<>();
    private final Supplier<B> factory;

    TranslationBatches(Supplier<B> factory) {
        this.factory = factory;
    }

    boolean contains(long dialogId, int id) {
        ArrayList<B> batches = dialogs.get(dialogId);
        if (batches == null) return false;
        for (int i = 0; i < batches.size(); i++) {
            if (batches.get(i).messageIds.contains(id)) return true;
        }
        return false;
    }

    // Only the unsent tail can be extended. Never try to flush an empty batch
    // when the first message alone exceeds the grouping threshold.
    B enqueue(long dialogId, int id, String language, int symbols, int maxSymbols, int maxCount,
              Consumer<Runnable> flush) {
        if (contains(dialogId, id)) return null;
        ArrayList<B> batches = dialogs.computeIfAbsent(dialogId, key -> new ArrayList<>());
        B batch = batches.isEmpty() ? null : batches.get(batches.size() - 1);
        if (batch != null && !batch.sent && (!Objects.equals(batch.language, language)
                || (long) batch.symbolsCount + symbols >= maxSymbols || batch.messageIds.size() + 1 >= maxCount)) {
            flush.accept(batch.runnable);
            batch = null;
        }
        if (batch == null || batch.sent) {
            batch = factory.get();
            batch.language = language;
            batches.add(batch);
        }
        batch.messageIds.add(id);
        batch.symbolsCount += symbols;
        return batch;
    }

    boolean finish(long dialogId, B batch) {
        ArrayList<B> batches = dialogs.get(dialogId);
        if (batches == null || !batches.remove(batch)) return false;
        if (batches.isEmpty()) dialogs.remove(dialogId);
        return true;
    }

    void cancel(Long dialogId, Consumer<Batch> cancel) {
        if (dialogId == null) {
            for (ArrayList<B> batches : dialogs.values()) cancel(batches, cancel);
            dialogs.clear();
        } else {
            cancel(dialogs.remove(dialogId), cancel);
        }
    }

    private void cancel(ArrayList<B> batches, Consumer<Batch> cancel) {
        if (batches == null) return;
        for (B batch : batches) {
            batch.cancelled = true;
            cancel.accept(batch);
        }
    }
}
