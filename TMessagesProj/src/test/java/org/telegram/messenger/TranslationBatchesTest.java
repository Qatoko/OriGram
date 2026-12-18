package org.telegram.messenger;

import org.junit.Test;
import java.util.ArrayList;
import static org.junit.Assert.*;

public class TranslationBatchesTest {
    private final TranslationBatches<TranslationBatches.Batch> queue =
            new TranslationBatches<>(TranslationBatches.Batch::new);
    private final ArrayList<Runnable> flushed = new ArrayList<>();

    private TranslationBatches.Batch add(long dialog, int id, int symbols) {
        return queue.enqueue(dialog, id, "ru", symbols, 100, 3, flushed::add);
    }

    @Test public void sameMessageIdInDifferentDialogsIsIndependent() {
        var a = add(-1, 7, 1);
        var b = add(-2, 7, 1);
        assertNotSame(a, b);
        assertTrue(queue.finish(-1, a));
        assertFalse(queue.contains(-1, 7));
        assertTrue(queue.contains(-2, 7));
        assertFalse(queue.finish(-1, a));
    }

    @Test public void sentBatchCannotBeExtendedOrSubmittedAgain() {
        var a = add(1, 2, 10);
        a.sent = true;
        assertNull(add(1, 2, 10));
        var b = add(1, 3, 10);
        assertNotSame(a, b);
        assertTrue(queue.finish(1, b));
        assertTrue(queue.contains(1, 2));
        assertTrue(queue.finish(1, a));
        assertNotNull(add(1, 2, 10));
        assertTrue(flushed.isEmpty());
    }

    @Test public void cancellationInvalidatesQueuedAndSentBatchesBeforeSlotReuse() {
        var a = add(1, 7, 10);
        a.sent = true;
        var b = add(1, 8, 10);
        var other = add(2, 7, 10);
        ArrayList<TranslationBatches.Batch> cancelled = new ArrayList<>();
        queue.cancel(1L, cancelled::add);
        assertEquals(2, cancelled.size());
        assertTrue(a.cancelled && b.cancelled && !other.cancelled);
        var retry = add(1, 7, 10);
        assertFalse(queue.finish(1, a));
        assertTrue(queue.contains(1, 7));
        queue.cancel(null, cancelled::add);
        assertTrue(retry.cancelled && other.cancelled);
        assertFalse(queue.contains(2, 7));
        assertEquals(4, cancelled.size());
    }

    @Test public void flushRequiresAnExistingBatchAndRespectsLanguageAndSize() {
        var huge = add(1, 1, 150);
        assertTrue(flushed.isEmpty());
        huge.runnable = () -> {};
        var a = add(1, 2, 10);
        assertSame(huge.runnable, flushed.get(0));
        a.runnable = () -> {};
        assertSame(a, add(1, 3, 10));
        var b = add(1, 4, 10);
        assertSame(a.runnable, flushed.get(1));
        b.runnable = () -> {};
        var c = queue.enqueue(1, 5, "fr", 10, 100, 3, flushed::add);
        assertNotSame(b, c);
        assertSame(b.runnable, flushed.get(2));
        assertNull(add(1, 2, 5));
    }
}
