package org.telegram.messenger;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.function.ToLongFunction;

/** Ordering only: identity is the Telegram document ID, never the download path. */
final class OriGramGifOrder {
    private OriGramGifOrder() {}

    private static LinkedHashSet<Long> decode(String order) {
        LinkedHashSet<Long> ids = new LinkedHashSet<>();
        if (order != null && !order.isEmpty()) {
            for (String token : order.split(",")) {
                try {
                    long id = Long.parseLong(token);
                    if (id != 0) ids.add(id);
                } catch (NumberFormatException ignored) {}
            }
        }
        return ids;
    }

    private static String encode(Iterable<Long> ids) {
        StringBuilder result = new StringBuilder();
        for (long id : ids) {
            if (result.length() != 0) result.append(',');
            result.append(id);
        }
        return result.toString();
    }

    static String touch(String order, long id) {
        if (id == 0) return order;
        LinkedHashSet<Long> ids = new LinkedHashSet<>();
        ids.add(id);
        ids.addAll(decode(order));
        return encode(ids);
    }

    static String remove(String order, long id) {
        LinkedHashSet<Long> ids = decode(order);
        ids.remove(id);
        return encode(ids);
    }

    static <T> ArrayList<T> prioritize(List<T> input, ToLongFunction<T> id, String order) {
        LinkedHashMap<Long, T> available = new LinkedHashMap<>();
        for (T item : input) {
            long key = id.applyAsLong(item);
            if (!available.containsKey(key)) available.put(key, item);
        }
        ArrayList<T> result = new ArrayList<>(available.size());
        for (long key : decode(order)) {
            T item = available.remove(key);
            if (item != null) result.add(item);
        }
        result.addAll(available.values());
        return result;
    }
}
