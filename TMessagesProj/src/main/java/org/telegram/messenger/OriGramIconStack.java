package org.telegram.messenger;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** Immutable priority list. Index zero wins; disabled packs stay installed. */
public final class OriGramIconStack {
    public static final int MAX_PACKS = 8;
    public static final class Layer {
        public final String id, name, generation;
        public final boolean enabled;
        public Layer(String id, String name, String generation, boolean enabled) {
            this.id = Objects.requireNonNull(id);
            this.name = Objects.requireNonNull(name);
            this.generation = Objects.requireNonNull(generation);
            this.enabled = enabled;
        }
        @Override public boolean equals(Object obj) {
            if (!(obj instanceof Layer)) return false;
            Layer other = (Layer) obj;
            return id.equals(other.id) && name.equals(other.name) && generation.equals(other.generation) && enabled == other.enabled;
        }
        @Override public int hashCode() { return Objects.hash(id, name, generation, enabled); }
    }
    private final List<Layer> layers;
    public OriGramIconStack(List<Layer> entries) {
        if (entries.size() > MAX_PACKS) throw new IllegalArgumentException("Too many icon packs");
        List<Layer> copy = new ArrayList<>();
        for (Layer layer : entries) {
            for (Layer existing : copy) if (existing.id.equals(layer.id) || existing.generation.equals(layer.generation))
                throw new IllegalArgumentException("Duplicate icon pack");
            copy.add(layer);
        }
        layers = Collections.unmodifiableList(copy);
    }
    public List<Layer> layers() { return layers; }
    public List<String> enabledGenerations() {
        List<String> ids = new ArrayList<>();
        for (Layer layer : layers) if (layer.enabled) ids.add(layer.generation);
        return Collections.unmodifiableList(ids);
    }
    public OriGramIconStack install(Layer layer) {
        List<Layer> next = new ArrayList<>(layers);
        for (int i = 0; i < next.size(); i++) {
            Layer old = next.get(i);
            if (old.id.equals(layer.id)) {
                next.set(i, new Layer(layer.id, layer.name, layer.generation, old.enabled));
                return new OriGramIconStack(next);
            }
        }
        next.add(0, layer);
        return new OriGramIconStack(next);
    }
    /** Move to the original target index; missing or replaced generations are a no-op. */
    public OriGramIconStack moveTo(String generation, String targetGeneration) {
        int from = -1, to = -1;
        for (int i = 0; i < layers.size(); i++) {
            if (layers.get(i).generation.equals(generation)) from = i;
            if (layers.get(i).generation.equals(targetGeneration)) to = i;
        }
        if (from < 0 || to < 0 || from == to) return this;
        List<Layer> next = new ArrayList<>(layers);
        next.add(to, next.remove(from));
        return new OriGramIconStack(next);
    }
    /** A stale generation from a dismissed settings sheet never edits its replacement. */
    public OriGramIconStack edit(String generation, int action) {
        List<Layer> next = new ArrayList<>(layers);
        for (int i = 0; i < next.size(); i++) {
            Layer layer = next.get(i);
            if (!layer.generation.equals(generation)) continue;
            switch (action) {
                case 0: next.set(i, new Layer(layer.id, layer.name, layer.generation, !layer.enabled)); break;
                case 1: if (i > 0) Collections.swap(next, i, i - 1); break;
                case 2: if (i + 1 < next.size()) Collections.swap(next, i, i + 1); break;
                case 3: next.remove(i); break;
                default: throw new IllegalArgumentException("Unknown icon pack action");
            }
            return new OriGramIconStack(next);
        }
        return this;
    }
}
