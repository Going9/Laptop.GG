package going9.laptopgg.ai;

final class StrictJsonSchema {
    static final String SCHEMA = """
            {"type":"object","properties":{"allowedOs":{"type":["array","null"],"items":{"type":"string"}},"budgetWon":{"type":["integer","null"]},"carry":{"type":["string","null"]},"hasWindowsLicense":{"type":["boolean","null"]},"must":{"type":["array","null"],"items":{"type":"string"}},"primaryPurpose":{"type":["string","null"]},"priority":{"type":["string","null"]},"ramUpgradeable":{"type":["boolean","null"]},"secondaryPurposes":{"type":["array","null"],"items":{"type":"string"}}},"additionalProperties":false,"required":["allowedOs","budgetWon","carry","hasWindowsLicense","must","primaryPurpose","priority","ramUpgradeable","secondaryPurposes"]}
            """;

    private StrictJsonSchema() {
    }
}
