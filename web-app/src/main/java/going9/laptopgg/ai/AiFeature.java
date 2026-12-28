package going9.laptopgg.ai;

public enum AiFeature {
    NEEDS("needs"),
    NEEDS_TEMPLATE("needs_template"),
    WARMUP("warmup");

    private final String key;

    AiFeature(String key) {
        this.key = key;
    }

    public String key() {
        return key;
    }
}
