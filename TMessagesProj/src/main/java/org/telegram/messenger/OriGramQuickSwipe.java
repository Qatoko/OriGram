package org.telegram.messenger;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Header-only gesture recognition and ordered neighbor selection. */
public final class OriGramQuickSwipe {
    private OriGramQuickSwipe() {}

    public static final int WAIT = 0, REJECT = 2, DOWN = 3;
    public static final int PREVIOUS = -1, NEXT = 1;

    /** A leftward motion advances; vertical/late motions stay with the native view. */
    public static int classify(float dx, float dy, float slop, long elapsed, long longPressTimeout) {
        float x = Math.abs(dx), y = Math.abs(dy);
        if (elapsed >= longPressTimeout || y > slop && y >= x) return REJECT;
        if (x >= slop && x >= 1.8f * y) return dx < 0 ? NEXT : PREVIOUS;
        return WAIT;
    }

    /** Keep disabled directions with the native header; never reinterpret them as another action. */
    public static int classifyHeader(float dx, float dy, float slop, long elapsed, long longPressTimeout,
                                     boolean horizontalEnabled, boolean downEnabled) {
        if (!horizontalEnabled && !downEnabled) return REJECT;
        if (elapsed < longPressTimeout && dy >= slop && dy >= 1.8f * Math.abs(dx)) {
            return downEnabled ? DOWN : REJECT;
        }
        int direction = classify(dx, dy, slop, elapsed, longPressTimeout);
        if (!horizontalEnabled && (direction == NEXT || direction == PREVIOUS)) return REJECT;
        return direction;
    }

    /** Remap the neighbor lookup only; motion and animation keep their physical direction. */
    public static int neighborDirection(int physicalDirection, boolean reverse) {
        return reverse && (physicalDirection == PREVIOUS || physicalDirection == NEXT)
                ? -physicalDirection : physicalDirection;
    }

    public static boolean shouldCommit(int direction, float dx, float dy, float minimum) {
        return (direction == NEXT && dx <= -minimum || direction == PREVIOUS && dx >= minimum)
                && Math.abs(dx) >= 1.8f * Math.abs(dy);
    }

    /** A read current item can remain the anchor; this predicate applies only to candidates. */
    public static boolean matchesUnread(boolean unreadOnly, int unread, int mentions, boolean marked) {
        return !unreadOnly || unread > 0 || mentions > 0 || marked;
    }

    /** Parse once per refresh; all terms must match the same chat or topic.
     * Each explicit @ term is restricted to public username prefixes. */
    public static final class PanelQuery {
        private static final Pattern PUBLIC_LINK = Pattern.compile(
                "[\\s\\p{Z}]*(?:https?://)?(?:t\\.me|telegram\\.me)/([a-z0-9_]{1,32})/?[\\s\\p{Z}]*");
        private final String[] terms;
        private final String exactUsername;

        public PanelQuery(String query) {
            String value = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
            Matcher link = PUBLIC_LINK.matcher(value);
            exactUsername = link.matches() ? link.group(1) : null;
            terms = value.isEmpty() ? new String[0] : value.split("[\\s\\p{Z}]+");
        }

        public boolean isEmpty() { return terms.length == 0; }

        public boolean matches(String normalizedTitle, List<String> normalizedUsernames) {
            // A pasted public address identifies one exact username, not a prefix.
            if (exactUsername != null) return findExactUsername(normalizedUsernames) != null;
            for (String term : terms) {
                if (term.isEmpty()) continue;
                boolean explicitUsername = term.charAt(0) == '@';
                if (!explicitUsername && normalizedTitle != null && normalizedTitle.contains(term)) continue;
                if (findUsername(term, normalizedUsernames) == null) return false;
            }
            return true;
        }

        /** Explain username matches without replacing status for title-only searches.
         * Prefer explicit @ terms, even when they follow an ordinary search term. */
        public String matchingUsername(String normalizedTitle, List<String> normalizedUsernames) {
            if (exactUsername != null) return findExactUsername(normalizedUsernames);
            for (String term : terms) {
                if (!term.isEmpty() && term.charAt(0) == '@') {
                    String username = findUsername(term, normalizedUsernames);
                    if (username != null) return username;
                }
            }
            for (String term : terms) {
                if (term.isEmpty() || term.charAt(0) == '@'
                        || normalizedTitle != null && normalizedTitle.contains(term)) continue;
                String username = findUsername(term, normalizedUsernames);
                if (username != null) return username;
            }
            return null;
        }

        private String findExactUsername(List<String> normalizedUsernames) {
            if (normalizedUsernames != null) for (String username : normalizedUsernames) {
                if (exactUsername.equals(username)) return username;
            }
            return null;
        }

        private static String findUsername(String term, List<String> normalizedUsernames) {
            int offset = term.charAt(0) == '@' ? 1 : 0;
            if (normalizedUsernames != null) for (String username : normalizedUsernames) {
                if (username != null && !username.isEmpty()
                        && username.regionMatches(0, term, offset, term.length() - offset)) return username;
            }
            return null;
        }
    }

    public static boolean matchesPanelQuery(String query, String normalizedTitle, List<String> normalizedUsernames) {
        return new PanelQuery(query).matches(normalizedTitle, normalizedUsernames);
    }

    /** A search gesture commits only on deliberate downward release. */
    public static boolean shouldCommitDown(float dx, float dy, float minimum) {
        return dy >= minimum && dy >= 1.8f * Math.abs(dx);
    }

    public static final float SCREEN_DRAG_FRACTION = .65f;

    public static float screenCommitDistance(float width, float slop, float minimum) {
        return Math.max(minimum, Math.max(0f, slop) + Math.max(0f, width) * .30f);
    }

    /** A slow drag must travel far enough; a deliberate flick can be shorter.
     * A fast reversal cancels even after the distance threshold was crossed. */
    public static boolean shouldCommitScreen(int direction, float dx, float dy, float vx, float vy,
            float width, float slop, float minimum, float flingSpeed) {
        if (!shouldCommit(direction, dx, dy, minimum)) return false;
        final float forwardVelocity = -direction * vx;
        final boolean horizontalVelocity = Math.abs(vx) >= 1.5f * Math.abs(vy);
        if (horizontalVelocity && forwardVelocity <= -flingSpeed) return false;
        return Math.abs(dx) >= screenCommitDistance(width, slop, minimum)
                || horizontalVelocity && forwardVelocity >= flingSpeed;
    }

    /** Shorter remaining distance settles sooner; speed only accelerates a committed slide. */
    public static long screenSettleDuration(float width, float offset, float forwardVelocity) {
        float remaining = Math.max(0f, width - Math.abs(offset));
        float fraction = width > 0f ? Math.min(1f, remaining / width) : 1f;
        float duration = 160f + 100f * fraction;
        if (forwardVelocity > 0f && remaining > 0f) {
            duration = Math.min(duration, 1000f * remaining / forwardVelocity);
        }
        return Math.round(Math.max(140f, Math.min(260f, duration)));
    }

    /** Follow the finger after recognition, bounded until a real destination is attached. */
    public static float screenDragOffset(int direction, float dx, float slop, float width, float maxDistance) {
        if (direction != NEXT && direction != PREVIOUS) return 0f;
        float cap = Math.max(0f, Math.min(width * SCREEN_DRAG_FRACTION, maxDistance));
        return -direction * Math.min(cap, Math.max(0f, -direction * dx - Math.max(0f, slop)));
    }

    /** Opt-in, bounded in-memory visit order. No disk history or drawer preference changes. */
    public static final RecentHistory RECENT = new RecentHistory();

    public static final class RecentHistory {
        private static final int MAX_VISITS = 30, MAX_SCOPES = 16;
        private final HashMap<Integer, AccountHistory> accounts = new HashMap<>();
        private long generation;

        private static final class AccountHistory {
            final long owner;
            final LinkedHashMap<Long, ArrayList<Long>> scopes = new LinkedHashMap<>(16, .75f, true);
            AccountHistory(long owner) { this.owner = owner; }
        }

        public synchronized void clear() {
            accounts.clear();
            generation++;
        }

        public synchronized long generation() { return generation; }

        private AccountHistory account(int slot, long owner) {
            AccountHistory history = accounts.get(slot);
            if (owner == 0) {
                accounts.remove(slot);
                return null;
            }
            if (history == null || history.owner != owner) {
                history = new AccountHistory(owner);
                accounts.put(slot, history);
            }
            return history;
        }

        public synchronized void visit(int slot, long owner, long scope, long id) {
            if (id == 0) return;
            AccountHistory history = account(slot, owner);
            if (history == null) return;
            ArrayList<Long> ids = history.scopes.get(scope);
            if (ids == null) {
                ids = new ArrayList<>();
                history.scopes.put(scope, ids);
                while (history.scopes.size() > MAX_SCOPES) {
                    history.scopes.remove(history.scopes.keySet().iterator().next());
                }
            }
            if (!ids.isEmpty() && ids.get(0) == id) return;
            ids.remove(Long.valueOf(id));
            ids.add(0, id);
            if (ids.size() > MAX_VISITS) ids.remove(ids.size() - 1);
        }

        public synchronized ArrayList<Long> snapshot(int slot, long owner, long scope) {
            AccountHistory history = account(slot, owner);
            ArrayList<Long> ids = history == null ? null : history.scopes.get(scope);
            return ids == null ? new ArrayList<>() : new ArrayList<>(ids);
        }
    }

    /** Separate, in-memory sample sequence; never reads or mutates RECENT. */
    public static final class SampleVisits {
        private final ArrayList<Integer> visits = new ArrayList<>();
        private ArrayList<Integer> frozen;

        public SampleVisits(List<Integer> newestFirst) {
            for (Integer id : newestFirst) if (id != null && !visits.contains(id)) visits.add(id);
        }

        public void visit(int id, boolean independentSelection) {
            visits.remove(Integer.valueOf(id));
            visits.add(0, id);
            if (independentSelection) frozen = null;
        }

        public int rank(int id) { return visits.indexOf(id); }

        public void resetSequence() { frozen = null; }

        public Integer neighbor(int current, Predicate<Integer> eligible, int direction) {
            if (frozen == null || !frozen.contains(current)) {
                visit(current, false);
                frozen = new ArrayList<>(visits);
            }
            return OriGramQuickSwipe.neighbor(frozen, id -> id == current, eligible, direction);
        }
    }

    public static <T> T neighbor(List<T> ordered, Predicate<T> current, Predicate<T> eligible, int direction) {
        if (ordered == null || direction != NEXT && direction != PREVIOUS) return null;
        int n = ordered.size();
        for (int i = 0; i < n; i++) {
            if (!current.test(ordered.get(i))) continue;
            for (int j = i + direction; j >= 0 && j < n; j += direction) {
                T value = ordered.get(j);
                if (eligible.test(value)) return value;
            }
            return null;
        }
        return null;
    }
}
