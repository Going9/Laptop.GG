package going9.laptopgg.ai;

public enum AiFeature {
    NEEDS("needs"),
    PRODUCT("product"),
    WARMUP("warmup");

    private final String key;

    AiFeature(String key) {
        this.key = key;
    }

    public String key() {
        return key;
    }
}
