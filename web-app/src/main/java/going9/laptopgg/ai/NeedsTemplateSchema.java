package going9.laptopgg.ai;

final class NeedsTemplateSchema {
    static final String SCHEMA = """
            {"type":"object","properties":{"budget":{"type":["integer","null"]},"purpose":{"type":["string","null"],"enum":["DOCUMENT","CODING","PHOTO_DESIGN","VIDEO_EDIT","LIGHT_GAME","HEAVY_GAME","CAD_3D",null]},"also":{"type":"array","maxItems":3,"items":{"type":"string","enum":["DOCUMENT","CODING","PHOTO_DESIGN","VIDEO_EDIT","LIGHT_GAME","HEAVY_GAME","CAD_3D"]}},"carry":{"type":["string","null"],"enum":["DAILY","SOMETIMES","HOME",null]},"os":{"type":"array","items":{"type":"string","enum":["WINDOWS_PREINSTALLED","WINDOWS_SELF_INSTALL","MACOS"]}},"license":{"type":["boolean","null"]},"charger":{"type":["boolean","null"]},"priority":{"type":["string","null"],"enum":["BALANCED","PERFORMANCE","PORTABILITY",null]},"maxWeight":{"type":["number","null"]},"minRam":{"type":["integer","null"]},"ramUpgrade":{"type":["boolean","null"]},"minStorage":{"type":["integer","null"]},"minScreen":{"type":["integer","null"]},"maxScreen":{"type":["integer","null"]},"flexible":{"type":"array","maxItems":5,"items":{"type":"string","enum":["weight","ram","ramUpgrade","storage","screen"]}},"unsupported":{"type":"array","maxItems":5,"items":{"type":"string"}}},"required":["budget","purpose","also","carry","os","license","charger","priority","maxWeight","minRam","ramUpgrade","minStorage","minScreen","maxScreen","flexible","unsupported"],"additionalProperties":false}
            """;

    private NeedsTemplateSchema() {
    }
}
