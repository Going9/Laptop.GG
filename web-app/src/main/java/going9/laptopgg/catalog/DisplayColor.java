package going9.laptopgg.catalog;

import java.math.BigDecimal;
import java.net.URI;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/** Gamut coverage and color difference are independent observations, not convertible measures. */
public class DisplayColor {
    // Preserve the source's qualifier, coverage/volume and values above 100% rather than converting gamuts.
    private static final Pattern GAMUT = Pattern.compile(
            "(?:sRGB|DCI-P3|Display P3|P3|Adobe RGB|NTSC|BT\\.2020|Rec\\.2020|Rec\\.709)(?:\\s+[^,\\p{Cntrl}]{1,64})?",
            Pattern.CASE_INSENSITIVE);
    private static final Set<String> QUALIFIERS = Set.of("LT", "LE", "EQ");

    private String colorGamut;
    private String gamutSourceUrl;
    private BigDecimal deltaE;
    private String deltaEQualifier;
    private String deltaEMethod;
    private String accuracySourceUrl;
    private String evidenceNote;

    public DisplayColor() {
    }

    public DisplayColor(String colorGamut, String gamutSourceUrl, BigDecimal deltaE,
                        String deltaEQualifier, String deltaEMethod, String accuracySourceUrl,
                        String evidenceNote) {
        this.colorGamut = colorGamut;
        this.gamutSourceUrl = gamutSourceUrl;
        this.deltaE = deltaE;
        this.deltaEQualifier = deltaEQualifier;
        this.deltaEMethod = deltaEMethod;
        this.accuracySourceUrl = accuracySourceUrl;
        this.evidenceNote = evidenceNote;
    }

    public static DisplayColor ofGamut(String colorGamut) {
        return new DisplayColor(colorGamut, null, null, null, null, null, null);
    }

    public String getColorGamut() {
        return colorGamut;
    }

    public void setColorGamut(String colorGamut) {
        this.colorGamut = colorGamut;
    }

    public String getGamutSourceUrl() {
        return gamutSourceUrl;
    }

    public void setGamutSourceUrl(String gamutSourceUrl) {
        this.gamutSourceUrl = gamutSourceUrl;
    }

    public BigDecimal getDeltaE() {
        return deltaE;
    }

    public void setDeltaE(BigDecimal deltaE) {
        this.deltaE = deltaE;
    }

    public String getDeltaEQualifier() {
        return deltaEQualifier;
    }

    public void setDeltaEQualifier(String deltaEQualifier) {
        this.deltaEQualifier = deltaEQualifier;
    }

    public String getDeltaEMethod() {
        return deltaEMethod;
    }

    public void setDeltaEMethod(String deltaEMethod) {
        this.deltaEMethod = deltaEMethod;
    }

    public String getAccuracySourceUrl() {
        return accuracySourceUrl;
    }

    public void setAccuracySourceUrl(String accuracySourceUrl) {
        this.accuracySourceUrl = accuracySourceUrl;
    }

    public String getEvidenceNote() {
        return evidenceNote;
    }

    public void setEvidenceNote(String evidenceNote) {
        this.evidenceNote = evidenceNote;
    }

    public String accuracyLabel() {
        if (deltaE == null) {
            return null;
        }
        String op = switch (deltaEQualifier == null ? "" : deltaEQualifier) {
            case "LT" -> "<";
            case "LE" -> "≤";
            default -> "=";
        };
        return "ΔE " + op + " " + deltaE.stripTrailingZeros().toPlainString()
                + (deltaEMethod != null ? " (" + deltaEMethod + ")" : "");
    }

    public DisplayColor validated() {
        InputText.requireNoControl(colorGamut, "색 공간");
        InputText.requireNoControl(gamutSourceUrl, "색역 출처");
        InputText.requireNoControl(deltaEQualifier, "ΔE 비교 기호");
        InputText.requireNoControl(deltaEMethod, "ΔE 측정 방법");
        InputText.requireNoControl(accuracySourceUrl, "정확도 출처");
        InputText.requireNoControl(evidenceNote, "근거 설명");
        String cGamut = clean(colorGamut);
        String cGamutSourceUrl = clean(gamutSourceUrl);
        String cQualifier = clean(deltaEQualifier);
        String cMethod = clean(deltaEMethod);
        String cAccuracySourceUrl = clean(accuracySourceUrl);
        String cEvidenceNote = clean(evidenceNote);
        DisplayColor cleaned = new DisplayColor(cGamut, cGamutSourceUrl, deltaE, cQualifier, cMethod,
                cAccuracySourceUrl, cEvidenceNote);

        if (cGamut != null) {
            require(cGamut.length() <= 255, "색 공간과 원문 수치를 입력하세요. 예: sRGB 100%, DCI-P3 95%");
            String[] parts = cGamut.split(",", -1);
            for (String part : parts) {
                require(GAMUT.matcher(part.trim()).matches(),
                        "색 공간과 원문 수치를 입력하세요. 예: sRGB 100%, DCI-P3 95%");
            }
        }
        require((cGamut == null) == (cGamutSourceUrl == null), "색역과 해당 출처를 함께 입력하세요.");
        require(deltaE == null || (deltaE.compareTo(BigDecimal.ZERO) >= 0
                        && deltaE.compareTo(new BigDecimal("999")) <= 0
                        && deltaE.stripTrailingZeros().scale() <= 4),
                "ΔE 수치는 0~999, 소수점 이하 최대 4자리입니다.");
        boolean accuracyComplete = deltaE == null
                ? cQualifier == null && cMethod == null && cAccuracySourceUrl == null
                : cQualifier != null && QUALIFIERS.contains(cQualifier) && cAccuracySourceUrl != null;
        require(accuracyComplete, "ΔE 수치, 비교 기호, 정확도 출처를 함께 입력하세요.");
        require((cMethod == null ? 0 : cMethod.length()) <= 255
                && (cEvidenceNote == null ? 0 : cEvidenceNote.length()) <= 1000,
                "근거 설명이 너무 깁니다.");
        if (cGamutSourceUrl != null) {
            validateSourceUrl(cGamutSourceUrl);
        }
        if (cAccuracySourceUrl != null) {
            validateSourceUrl(cAccuracySourceUrl);
        }
        return cleaned;
    }

    private static void validateSourceUrl(String url) {
        URI uri = parseUri(url);
        require(url.length() <= 2048 && uri != null && "https".equalsIgnoreCase(uri.getScheme())
                        && uri.getHost() != null && uri.getRawUserInfo() == null,
                "출처는 HTTPS 웹 주소로 입력하세요.");
    }

    private static URI parseUri(String value) {
        try {
            return URI.create(value);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static String clean(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalArgumentException(message);
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof DisplayColor that)) {
            return false;
        }
        return Objects.equals(colorGamut, that.colorGamut)
                && Objects.equals(gamutSourceUrl, that.gamutSourceUrl)
                && Objects.equals(deltaE, that.deltaE)
                && Objects.equals(deltaEQualifier, that.deltaEQualifier)
                && Objects.equals(deltaEMethod, that.deltaEMethod)
                && Objects.equals(accuracySourceUrl, that.accuracySourceUrl)
                && Objects.equals(evidenceNote, that.evidenceNote);
    }

    @Override
    public int hashCode() {
        return Objects.hash(colorGamut, gamutSourceUrl, deltaE, deltaEQualifier, deltaEMethod,
                accuracySourceUrl, evidenceNote);
    }
}
