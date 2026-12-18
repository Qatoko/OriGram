package org.telegram.messenger;

import java.util.concurrent.atomic.AtomicReferenceArray;

/** One slot per asset, shared between drawing, preloading and the decoder queue. */
final class EmojiLoadSlots<T> {
    private static final Object LOADING = new Object();
    private final AtomicReferenceArray<Object> values;

    EmojiLoadSlots(int size) {
        values = new AtomicReferenceArray<>(size);
    }

    boolean reserve(int index) {
        return values.compareAndSet(index, null, LOADING);
    }

    /** Publish the fully decoded result, or release a failed reservation for retry. */
    void complete(int index, T value) {
        values.set(index, value);
    }

    @SuppressWarnings("unchecked")
    T get(int index) {
        Object value = values.get(index);
        return value == LOADING ? null : (T) value;
    }
}
