package org.telegram.messenger;

import org.junit.Test;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.*;

public class OriGramDraftWorkingReferencesTest {
    private static final String FIRST = "01234567-89ab-cdef-0123-456789abcdef";
    private static final String SECOND = "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee";

    private static String path(String generation) {
        return "/data/user/0/org.origram.messenger/no_backup/origram_draft_work/"
                + generation + "/item-0/photo.jpg";
    }

    private static void collect(String value, Set<String> result) {
        ByteBuffer blob = ByteBuffer.wrap(value.getBytes(StandardCharsets.ISO_8859_1));
        OriGramDraftWorkingReferences.collect(blob, result, Base64.getMimeDecoder()::decode);
        assertEquals(0, blob.position());
    }

    @Test public void directAndEmbeddedPathsAreDeduplicated() {
        Set<String> result = new HashSet<>();
        collect("\u0000||poll_attach_path_at_0|=|" + path(FIRST)
                + "||originalPath|=|" + path(SECOND) + "||" + path(FIRST), result);
        assertEquals(2, result.size());
        assertTrue(result.contains(FIRST));
        assertTrue(result.contains(SECOND));
    }

    @Test public void previousMediaCanRetainAnOldGeneration() {
        Set<String> result = new HashSet<>();
        String encoded = Base64.getMimeEncoder().encodeToString(
                ("\u0000" + path(SECOND)).getBytes(StandardCharsets.ISO_8859_1));
        collect("||prevMedia|=|" + encoded + "||" + path(FIRST), result);
        assertEquals(2, result.size());
        assertTrue(result.contains(FIRST));
        assertTrue(result.contains(SECOND));
    }

    @Test public void stagingAndUnrelatedPathsAreNotGenerations() {
        Set<String> result = new HashSet<>();
        collect("/origram_draft_work/" + FIRST + ".part/photo.jpg "
                + "/other/" + SECOND + "/photo.jpg", result);
        assertTrue(result.isEmpty());
    }

    @Test(expected = IllegalArgumentException.class)
    public void truncatedPreviousMediaDoesNotLookLikeAnEmptySnapshot() {
        collect("||prevMedia|=|abc", new HashSet<>());
    }
}
