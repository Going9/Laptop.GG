package going9.laptopgg.recommendation;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Immutable mapping from Condition to its desired value. */
public final class Conditions {
    private static final Conditions NONE = new Conditions(Map.of());

    private final Map<Condition, Object> values;

    private Conditions(Map<Condition, ?> source) {
        EnumMap<Condition, Object> copy = new EnumMap<>(Condition.class);
        if (source != null) {
            for (Map.Entry<Condition, ?> entry : source.entrySet()) {
                Objects.requireNonNull(entry.getKey(), "condition");
                if (entry.getValue() != null) {
                    copy.put(entry.getKey(), entry.getValue());
                }
            }
        }
        this.values = Collections.unmodifiableMap(copy);
    }

    public static Conditions none() {
        return NONE;
    }

    public static Conditions empty() {
        return NONE;
    }

    public static Conditions of(Condition condition, Object value) {
        if (value == null) {
            return NONE;
        }
        return new Conditions(Map.of(Objects.requireNonNull(condition, "condition"), value));
    }

    public static Conditions of(Map<Condition, ?> values) {
        if (values == null || values.isEmpty()) {
            return NONE;
        }
        return new Conditions(values);
    }

    public static Builder builder() {
        return new Builder();
    }

    public Object get(Condition condition) {
        return values.get(condition);
    }

    public boolean contains(Condition condition) {
        return values.containsKey(condition);
    }

    public boolean isEmpty() {
        return values.isEmpty();
    }

    public int size() {
        return values.size();
    }

    public Map<Condition, Object> asMap() {
        return values;
    }

    public Map<Condition, Object> values() {
        return values;
    }

    public Set<Map.Entry<Condition, Object>> entries() {
        return values.entrySet();
    }

    public Conditions with(Condition condition, Object value) {
        Objects.requireNonNull(condition, "condition");
        if (value == null) {
            return without(condition);
        }
        EnumMap<Condition, Object> copy = new EnumMap<>(Condition.class);
        copy.putAll(values);
        copy.put(condition, value);
        return new Conditions(copy);
    }

    public Conditions without(Condition condition) {
        if (!values.containsKey(condition)) {
            return this;
        }
        EnumMap<Condition, Object> copy = new EnumMap<>(Condition.class);
        copy.putAll(values);
        copy.remove(condition);
        return copy.isEmpty() ? NONE : new Conditions(copy);
    }

    public Conditions merge(Conditions other) {
        if (other == null || other.isEmpty()) {
            return this;
        }
        EnumMap<Condition, Object> copy = new EnumMap<>(Condition.class);
        copy.putAll(values);
        copy.putAll(other.values);
        return new Conditions(copy);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Conditions conditions && values.equals(conditions.values);
    }

    @Override
    public int hashCode() {
        return values.hashCode();
    }

    @Override
    public String toString() {
        return values.toString();
    }

    public static final class Builder {
        private final EnumMap<Condition, Object> values = new EnumMap<>(Condition.class);

        private Builder() {
        }

        public Builder put(Condition condition, Object value) {
            Objects.requireNonNull(condition, "condition");
            if (value == null) {
                values.remove(condition);
            } else {
                values.put(condition, value);
            }
            return this;
        }

        public Builder putAll(Conditions conditions) {
            if (conditions != null) {
                values.putAll(conditions.values);
            }
            return this;
        }

        public Builder remove(Condition condition) {
            values.remove(condition);
            return this;
        }

        public Conditions build() {
            return values.isEmpty() ? NONE : new Conditions(values);
        }
    }
}
