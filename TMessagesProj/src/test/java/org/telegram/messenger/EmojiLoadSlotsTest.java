package org.telegram.messenger;

import org.junit.Test;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.Assert.*;

public class EmojiLoadSlotsTest {
    @Test public void concurrentPreloadHasOneOwnerAndNoPartialResult() throws InterruptedException {
        EmojiLoadSlots<Object> slots = new EmojiLoadSlots<>(2);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger winners = new AtomicInteger();
        Thread[] threads = new Thread[8];
        for (int i = 0; i < threads.length; i++) {
            threads[i] = new Thread(() -> {
                try {
                    start.await();
                    if (slots.reserve(0)) winners.incrementAndGet();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
            threads[i].start();
        }
        start.countDown();
        for (Thread thread : threads) thread.join();
        assertEquals(1, winners.get());
        assertNull(slots.get(0));
        assertTrue(slots.reserve(1));
        Object bitmap = new Object();
        slots.complete(0, bitmap);
        assertSame(bitmap, slots.get(0));
        assertFalse(slots.reserve(0));
        assertNull(slots.get(1));
    }

    @Test public void failedDecodeReleasesOnlyItsOwnSlot() {
        EmojiLoadSlots<String> slots = new EmojiLoadSlots<>(2);
        assertTrue(slots.reserve(0));
        assertTrue(slots.reserve(1));
        slots.complete(0, null);
        assertTrue(slots.reserve(0));
        assertFalse(slots.reserve(1));
        slots.complete(0, "retry");
        assertEquals("retry", slots.get(0));
    }
}
