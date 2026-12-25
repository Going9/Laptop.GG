package going9.laptopgg.recommendation;

public record Difference(String field, String baseValue, String otherValue, Direction direction, String text) {
    public enum Direction {
        BETTER,
        WORSE,
        NEUTRAL
    }
}
