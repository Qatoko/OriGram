package org.telegram.messenger;

import java.util.Arrays;
import java.util.Collections;

public final class OriGramIconStackTest {
    private static int count;
    private static void check(boolean ok) { if (!ok) throw new AssertionError("Test " + (count + 1)); count++; }
    private static OriGramIconStack.Layer layer(String id, String gen) { return new OriGramIconStack.Layer(id, id, gen, true); }
    public static void main(String[] args) {
        OriGramIconStack empty = new OriGramIconStack(Collections.emptyList());
        OriGramIconStack a = empty.install(layer("a", "a1"));
        OriGramIconStack ab = a.install(layer("b", "b1"));
        check(ab.enabledGenerations().equals(Arrays.asList("b1", "a1")));
        check(a.enabledGenerations().equals(Collections.singletonList("a1")));
        OriGramIconStack reordered = ab.edit("a1", 1);
        check(reordered.enabledGenerations().equals(Arrays.asList("a1", "b1")));
        check(reordered.edit("a1", 2).enabledGenerations().equals(ab.enabledGenerations()));
        check(ab.edit("b1", 1).enabledGenerations().equals(ab.enabledGenerations()));
        check(ab.edit("a1", 2).enabledGenerations().equals(ab.enabledGenerations()));
        OriGramIconStack disabled = ab.edit("b1", 0);
        check(disabled.layers().size() == 2 && disabled.enabledGenerations().equals(Collections.singletonList("a1")));
        check(disabled.edit("b1", 0).enabledGenerations().equals(ab.enabledGenerations()));
        OriGramIconStack updated = disabled.install(layer("b", "b2"));
        check(updated.layers().get(0).generation.equals("b2") && !updated.layers().get(0).enabled);
        check(updated.edit("b1", 3) == updated);
        check(updated.edit("b2", 3).layers().size() == 1);
        check(ab.install(layer("a", "a2")).enabledGenerations().equals(Arrays.asList("b1", "a2")));
        OriGramIconStack full = empty;
        for (int i=0; i<8; i++) full=full.install(layer("p"+i, "g"+i));
        check(full.layers().size() == 8);
        try { full.install(layer("extra", "extra")); throw new AssertionError(); } catch (IllegalArgumentException expected) { count++; }
        check(full.install(layer("p0", "new")).layers().size() == 8);
        try { new OriGramIconStack(Arrays.asList(layer("a", "1"), layer("a", "2"))); throw new AssertionError(); } catch (IllegalArgumentException expected) { count++; }
        try { new OriGramIconStack(Arrays.asList(layer("a", "1"), layer("b", "1"))); throw new AssertionError(); } catch (IllegalArgumentException expected) { count++; }
        try { ab.layers().clear(); throw new AssertionError(); } catch (UnsupportedOperationException expected) { count++; }
        OriGramIconStack three = ab.install(layer("c", "c1"));
        check(three.moveTo("c1", "a1").enabledGenerations().equals(Arrays.asList("b1", "a1", "c1")));
        check(three.moveTo("a1", "c1").enabledGenerations().equals(Arrays.asList("a1", "c1", "b1")));
        check(three.moveTo("b1", "b1") == three);
        check(three.moveTo("stale", "b1") == three);
        check(three.moveTo("a1", "missing") == three);
        check(three.moveTo("a1", null) == three);
        OriGramIconStack mixed = three.edit("b1", 0).moveTo("b1", "c1");
        check(mixed.layers().get(0).generation.equals("b1") && !mixed.layers().get(0).enabled);
        check(mixed.enabledGenerations().equals(Arrays.asList("c1", "a1")));
        check(three.enabledGenerations().equals(Arrays.asList("c1", "b1", "a1")));
        check(three.install(layer("b", "b2")).moveTo("b1", "a1").layers().get(1).generation.equals("b2"));
        System.out.println("Icon stack: " + count + " checks passed");
    }
}
