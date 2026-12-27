package org.telegram.ui.Components;

import org.junit.Test;
import static org.junit.Assert.*;

public class OriGramDraftStoragePolicyTest {
    @Test public void metadataBoundary() {
        assertEquals(0, OriGramDraftStoragePolicy.checkedLength(0));
        assertEquals(16 * 1024 * 1024, OriGramDraftStoragePolicy.checkedLength(16L * 1024 * 1024));
    }

    @Test(expected = IllegalArgumentException.class)
    public void oversizedMetadataRejected() {
        OriGramDraftStoragePolicy.checkedLength(16L * 1024 * 1024 + 1);
    }

    @Test(expected = IllegalArgumentException.class)
    public void negativeLengthRejected() {
        OriGramDraftStoragePolicy.checkedLength(-1);
    }

    @Test public void chunkedReadIncludesTail() {
        int total = 2 * OriGramDraftStoragePolicy.READ_CHUNK_BYTES + 7;
        int offset = 0, chunks = 0;
        while (offset < total) {
            int length = OriGramDraftStoragePolicy.chunkLength(total, offset);
            assertTrue(length > 0 && length <= OriGramDraftStoragePolicy.READ_CHUNK_BYTES);
            offset += length;
            chunks++;
        }
        assertEquals(total, offset);
        assertEquals(3, chunks);
        assertEquals(0, OriGramDraftStoragePolicy.chunkLength(total, total));
    }

    @Test public void boundedReclaimThreshold() {
        assertFalse(OriGramDraftStoragePolicy.shouldReclaimPages(127));
        assertTrue(OriGramDraftStoragePolicy.shouldReclaimPages(128));
    }

    @Test public void duplicateAssetPathsShareDestination() {
        OriGramDraftAssetVault vault = new OriGramDraftAssetVault(new java.io.File("/tmp/draft-test"));
        String first = "/tmp/a/report.pdf", second = "/tmp/b/report.pdf";
        java.util.Map<String, String> names = new java.util.HashMap<>();
        names.put(first, "report.pdf");
        names.put(second, "report.pdf");
        OriGramDraftAssetVault.Plan plan = vault.plan(java.util.Arrays.asList(first, first, second), names);
        assertEquals(plan.destination(first), plan.destination(first));
        assertNotEquals(plan.destination(first), plan.destination(second));
        assertTrue(plan.destination(first).endsWith("/item-0/report.pdf"));
        assertTrue(plan.destination(second).endsWith("/item-1/report.pdf"));
    }
}
