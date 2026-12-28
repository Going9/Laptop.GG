package going9.laptopgg.web.view;

import going9.laptopgg.recommendation.Condition;
import going9.laptopgg.recommendation.Difference;
import going9.laptopgg.recommendation.Note;
import going9.laptopgg.recommendation.Relaxation;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ResultShortCopyTest {
    @Test
    void shortensEveryCautionCodeAndKeepsOriginalTextForUnknownCodes() {
        assertThat(ResultShortCopy.caution(note("PRIMARY_FIT_POSSIBLE", "코딩을 하기에는 가능한 수준이지만 여유가 크지 않아요."),
                null, null, null, false)).isEqualTo("주 용도에 여유가 크지 않아요.");
        assertThat(ResultShortCopy.caution(note("WINDOWS_PURCHASE_REQUIRED", "윈도우가 포함되지 않아 별도로 구매해 설치해야 해요."),
                null, null, null, false)).isEqualTo("윈도우를 따로 사서 설치해야 해요.");
        assertThat(ResultShortCopy.caution(note("WINDOWS_PURCHASE_REQUIRED", "윈도우가 포함되지 않아 직접 설치해야 해요."),
                null, null, null, true)).isEqualTo("윈도우를 직접 설치해야 해요.");
        assertThat(ResultShortCopy.caution(note("RAM_UPGRADE_FIXED", "RAM을 나중에 늘릴 수 없어요."),
                null, null, null, false)).isEqualTo("RAM을 나중에 못 늘려요.");
        assertThat(ResultShortCopy.caution(note("RAM_LOW", "RAM이 8GB라 부족할 수 있어요."),
                8, false, null, false)).isEqualTo("RAM 8GB는 부족할 수 있어요.");
        assertThat(ResultShortCopy.caution(note("RAM_LOW", "RAM이 8GB라 부족할 수 있어요."),
                8, true, null, false)).isEqualTo("RAM 8GB가 부족하면 늘릴 수 있어요.");
        assertThat(ResultShortCopy.caution(note("RAM_LOW", "RAM이 8GB라 부족할 수 있어요."),
                8, null, null, false)).isEqualTo("RAM 8GB는 부족할 수 있어요.");
        assertThat(ResultShortCopy.caution(note("STORAGE_LOW", "저장 공간이 256GB라 부족할 수 있어요."),
                null, null, 256, false)).isEqualTo("저장 256GB는 부족할 수 있어요.");
        assertThat(ResultShortCopy.caution(note("BRIGHTNESS_LOW", "밝은 곳에서는 화면이 어둡게 보일 수 있어요."),
                null, null, null, false)).isEqualTo("밝은 곳에선 어두울 수 있어요.");
        assertThat(ResultShortCopy.caution(note("SRGB_LOW", "색 표현 범위가 좁아 사진 색을 맞추는 작업에는 맞지 않아요."),
                null, null, null, false)).isEqualTo("사진 색을 맞추는 데는 안 맞아요.");
        assertThat(ResultShortCopy.caution(note("WEIGHT_HEAVY", "무게가 2kg이라 들고 다니기 부담스러울 수 있어요."),
                null, null, null, false)).isEqualTo("들고 다니기 무거울 수 있어요.");
        assertThat(ResultShortCopy.caution(note("CARRY_WEIGHT", "무게가 2.5kg이라 이동 기준 2.3kg을 넘어요."),
                null, null, null, false)).isEqualTo("이동 기준 2.3kg을 넘어요.");
        assertThat(ResultShortCopy.caution(note("SNAPDRAGON_COMPAT", "일부 프로그램이 동작하지 않을 수 있어요."),
                null, null, null, false)).isEqualTo("일부 프로그램이 안 될 수 있어요.");
        assertThat(ResultShortCopy.caution(note("MAC_COMPAT", "윈도우 전용 프로그램은 바로 쓸 수 없어요."),
                null, null, null, false)).isEqualTo("윈도우 전용 앱은 바로 못 써요.");
        Note unlisted = note("SECONDARY_FIT_INSUFFICIENT", "사진 보정과 디자인 작업도 함께 하기에는 성능이 부족해요.");
        assertThat(ResultShortCopy.caution(unlisted, 16, null, 512, false)).isEqualTo(unlisted.text());
        Note unknown = note("NEW_CAUTION_CODE", "새 주의 문구");
        assertThat(ResultShortCopy.caution(unknown, 16, null, 512, false)).isEqualTo("새 주의 문구");
    }

    @Test
    void shortensUnknownLabelsAndKeepsOriginalTextForUnknownCodes() {
        assertThat(ResultShortCopy.unknownLabel(note("COLOR_UNKNOWN", "색역 커버리지가 확인되지 않았어요.")))
                .isEqualTo("화면 색 범위");
        assertThat(ResultShortCopy.unknownLabel(note("BATTERY_UNKNOWN", "배터리 용량이 확인되지 않았어요.")))
                .isEqualTo("배터리 용량");
        assertThat(ResultShortCopy.unknownLabel(note("TGP_UNKNOWN", "외장 GPU의 소비전력이 확인되지 않았어요.")))
                .isEqualTo("그래픽 소비전력");
        assertThat(ResultShortCopy.unknownLabel(note("RAM_UPGRADE_UNKNOWN", "RAM 증설 가능 여부가 확인되지 않았어요.")))
                .isEqualTo("RAM 추가 가능 여부");
        assertThat(ResultShortCopy.unknownLabel(note("WINDOWS_COST_UNKNOWN", "윈도우 구입비는 별도이며 확인되지 않았어요.")))
                .isEqualTo("윈도우 구입비");
        assertThat(ResultShortCopy.unknownLabel(note("CHARGER_WEIGHT_UNKNOWN", "충전기 무게가 확인되지 않았어요.")))
                .isEqualTo("충전기 무게");
        assertThat(ResultShortCopy.unknownLabel(note("WEIGHT_UNKNOWN", "무게가 확인되지 않았어요.")))
                .isEqualTo("무게");
        assertThat(ResultShortCopy.unknownLabel(note("OS_UNKNOWN", "운영체제가 확인되지 않았어요.")))
                .isEqualTo("운영체제");
        assertThat(ResultShortCopy.unknownLabel(note("CPU_UNKNOWN", "CPU가 무엇인지 확인되지 않았어요.")))
                .isEqualTo("CPU");
        assertThat(ResultShortCopy.unknownLabel(note("GPU_UNKNOWN", "GPU가 무엇인지 확인되지 않았어요.")))
                .isEqualTo("GPU");
        assertThat(ResultShortCopy.unknownLabel(note("RAM_UNKNOWN", "RAM 용량이 확인되지 않았어요.")))
                .isEqualTo("RAM 용량");
        assertThat(ResultShortCopy.unknownLabel(note("STORAGE_UNKNOWN", "저장 공간이 확인되지 않았어요.")))
                .isEqualTo("저장 공간");
        assertThat(ResultShortCopy.unknownLabel(note("SCREEN_UNKNOWN", "화면 크기가 확인되지 않았어요.")))
                .isEqualTo("화면 크기");
        Note unlisted = note("NEW_UNKNOWN_CODE", "새 확인 항목");
        assertThat(ResultShortCopy.unknownLabel(unlisted)).isEqualTo("새 확인 항목");
    }

    @Test
    void groupsUnknownLabelsIntoOneSentenceWithMatchingParticle() {
        assertThat(ResultShortCopy.unknownSentence(List.of("화면 색 범위")))
                .isEqualTo("화면 색 범위는 확인하지 못했어요.");
        assertThat(ResultShortCopy.unknownSentence(List.of("화면 색 범위", "배터리 용량")))
                .isEqualTo("화면 색 범위, 배터리 용량은 확인하지 못했어요.");
        assertThat(ResultShortCopy.unknownSentence(List.of("배터리 용량", "화면 색 범위")))
                .isEqualTo("배터리 용량, 화면 색 범위는 확인하지 못했어요.");
        assertThat(ResultShortCopy.unknownSentence(List.of())).isEmpty();
    }

    @Test
    void keepsEveryReasonSentenceAsWritten() {
        Note mobility = note("MOBILITY_OK", "1.2kg이라 매일 들고 다니기 가벼워요.");
        assertThat(ResultShortCopy.reason(mobility)).isEqualTo("1.2kg이라 매일 들고 다니기 가벼워요.");
        Note unlisted = note("PRIMARY_FIT_OK", "문서 작업과 강의 듣기에 충분해요.");
        assertThat(ResultShortCopy.reason(unlisted)).isEqualTo("문서 작업과 강의 듣기에 충분해요.");
    }

    @Test
    void shortensEveryDifferenceFieldAndFallsBackWhenValuesAreMissingOrUnknown() {
        assertThat(ResultShortCopy.difference(difference("weight", "1.49", "0.998", Difference.Direction.BETTER,
                "본체가 492g 가벼워요."), "본체가 492g 가벼워요.")).isEqualTo("무게 1.49 → 0.998kg");
        assertThat(ResultShortCopy.difference(difference("battery", "58", "43", Difference.Direction.WORSE,
                "배터리 용량이 58Wh에서 43Wh로 줄어요."), "배터리 용량이 58Wh에서 43Wh로 줄어요."))
                .isEqualTo("배터리 58 → 43Wh");
        assertThat(ResultShortCopy.difference(difference("screenSize", "16", "13", Difference.Direction.NEUTRAL,
                "화면이 16형에서 13형으로 작아져요."), "화면이 16형에서 13형으로 작아져요."))
                .isEqualTo("화면 16 → 13형");
        assertThat(ResultShortCopy.difference(difference("ram", "16", "32", Difference.Direction.BETTER,
                "RAM이 16GB에서 32GB로 늘어요."), "RAM이 16GB에서 32GB로 늘어요."))
                .isEqualTo("RAM 16 → 32GB");
        assertThat(ResultShortCopy.difference(difference("storage", "256", "512", Difference.Direction.BETTER,
                "저장 공간이 256GB에서 512GB로 늘어요."), "저장 공간이 256GB에서 512GB로 늘어요."))
                .isEqualTo("저장 256 → 512GB");
        assertThat(ResultShortCopy.difference(difference("storage", "1024", "512", Difference.Direction.WORSE,
                "저장 공간이 1024GB에서 512GB로 줄어요."), "저장 공간이 1024GB에서 512GB로 줄어요."))
                .isEqualTo("저장 1TB → 512GB");
        assertThat(ResultShortCopy.difference(difference("cpuTier", "2", "3", Difference.Direction.BETTER,
                "처리 속도가 한 단계 빨라요."), "처리 속도가 한 단계 빨라요."))
                .isEqualTo("처리 속도 한 단계 빨라요");
        assertThat(ResultShortCopy.difference(difference("cpuTier", "4", "3", Difference.Direction.WORSE,
                "처리 속도가 한 단계 느려요."), "처리 속도가 한 단계 느려요."))
                .isEqualTo("처리 속도 한 단계 느려요");
        assertThat(ResultShortCopy.difference(difference("cpuTier", "1", "3", Difference.Direction.BETTER,
                "처리 속도가 크게 빨라요."), "처리 속도가 크게 빨라요."))
                .isEqualTo("처리 속도 크게 빨라요");
        assertThat(ResultShortCopy.difference(difference("gpuTier", "1", "2", Difference.Direction.BETTER,
                "그래픽 성능이 한 단계 높아요."), "그래픽 성능이 한 단계 높아요."))
                .isEqualTo("그래픽 한 단계 높아요");
        assertThat(ResultShortCopy.difference(difference("gpuTier", "3", "1", Difference.Direction.WORSE,
                "그래픽 성능이 크게 낮아요."), "그래픽 성능이 크게 낮아요."))
                .isEqualTo("그래픽 크게 낮아요");
        assertThat(ResultShortCopy.difference(difference("os", "미포함", "포함", Difference.Direction.BETTER,
                "운영체제가 포함돼요."), "운영체제가 포함돼요.")).isEqualTo("운영체제 포함");
        assertThat(ResultShortCopy.difference(difference("os", "포함", "미포함", Difference.Direction.WORSE,
                "운영체제가 포함되지 않아요."), "운영체제가 포함되지 않아요.")).isEqualTo("운영체제 미포함");
        String missing = "RAM 정보가 확인되지 않아 비교할 수 없어요.";
        assertThat(ResultShortCopy.difference(difference("ram", null, "32", Difference.Direction.NEUTRAL, missing), missing))
                .isEqualTo(missing);
        String unknownField = "새 항목 정보가 확인되지 않아 비교할 수 없어요.";
        assertThat(ResultShortCopy.difference(difference("newField", "a", "b", Difference.Direction.BETTER, unknownField),
                unknownField)).isEqualTo(unknownField);
    }

    @Test
    void freedosToMacOsDifferenceSaysOperatingSystemIncludedNotWindows() {
        Difference difference = difference("os", "미포함", "포함", Difference.Direction.BETTER, "운영체제가 포함돼요.");
        assertThat(ResultShortCopy.difference(difference, difference.text())).isEqualTo("운영체제 포함");
    }

    @Test
    void shortensDisplayNameOnlyWhenTheSameValuesAreShownInTheBodyLines() {
        String windowsBody = "16형 · 1.49kg · 윈도우 11 홈";
        assertThat(ResultShortCopy.displayName("MSI 모던 A16 LE J1M-R7 WIN11 (16GB/512GB)", 16, 512, windowsBody))
                .isEqualTo("MSI 모던 A16 LE J1M-R7");
        assertThat(ResultShortCopy.displayName("HP 옴니북 7 Aero 13-bg1043AU W11", 16, 512, windowsBody))
                .isEqualTo("HP 옴니북 7 Aero 13-bg1043AU");
        assertThat(ResultShortCopy.displayName("MSI 모던 A16 LE J1M-R7 WIN11 (16GB/512GB)", 32, 512, windowsBody))
                .isEqualTo("MSI 모던 A16 LE J1M-R7 (16GB/512GB)");
        assertThat(ResultShortCopy.displayName("MSI 모던 A16 LE J1M-R7 WIN11 (16GB/512GB)", 16, 512, "16형 · 1.49kg · 프리도스"))
                .isEqualTo("MSI 모던 A16 LE J1M-R7 WIN11");
        assertThat(ResultShortCopy.displayName("MSI 모던 A16 LE J1M-R7", 16, 512, windowsBody))
                .isEqualTo("MSI 모던 A16 LE J1M-R7");
    }

    @Test
    void buildsThreeShortSpecLinesAndDropsEmptyValues() {
        assertThat(ResultShortCopy.performanceLine("Intel Core Ultra 5 125H", "Intel Graphics"))
                .isEqualTo("Core Ultra 5 125H · Intel Graphics");
        assertThat(ResultShortCopy.performanceLine("인텔 N100", null)).isEqualTo("N100");
        assertThat(ResultShortCopy.performanceLine(null, null)).isNull();
        assertThat(ResultShortCopy.bodyLine(16, 1.49, "윈도우 11 홈")).isEqualTo("16형 · 1.49kg · 윈도우 11 홈");
        assertThat(ResultShortCopy.bodyLine(null, 0.998, "윈도우 11 홈")).isEqualTo("0.998kg · 윈도우 11 홈");
        assertThat(ResultShortCopy.bodyLine(null, null, null)).isNull();
    }

    @Test
    void shortensEveryRelaxationKindAndKeepsExistingLabelForTheRest() {
        assertThat(ResultShortCopy.relaxationLabel(relaxation(Relaxation.Kind.ALLOW_SELF_INSTALL, "WINDOWS_SELF_INSTALL", 1_599_000)))
                .isEqualTo("윈도우 직접 설치하기");
        assertThat(ResultShortCopy.relaxationLabel(relaxation(Relaxation.Kind.SECONDARY_PURPOSE, "HEAVY_GAME", 840_000)))
                .isEqualTo("고사양 게임 빼기");
        assertThat(ResultShortCopy.relaxationLabel(relaxation(Relaxation.Kind.SECONDARY_PURPOSE, "LIGHT_GAME", 840_000)))
                .isEqualTo("롤·발로란트 빼기");
        assertThat(ResultShortCopy.relaxationLabel(relaxation(Relaxation.Kind.SECONDARY_PURPOSE, "DOCUMENT", 840_000)))
                .isEqualTo("문서·강의 빼기");
        assertThat(ResultShortCopy.relaxationLabel(relaxation(Relaxation.Kind.RAISE_BUDGET, "1050000", 1_050_000)))
                .isEqualTo("예산 올리기");
        assertThat(ResultShortCopy.relaxationLabel(
                relaxation(Relaxation.Kind.ALLOW_SELF_INSTALL_AND_RAISE_BUDGET, "1599000", 1_599_000)))
                .isEqualTo("직접 설치하고 예산 올리기");
        assertThat(ResultShortCopy.relaxationLabel(relaxation(Relaxation.Kind.ALLOW_MACOS, "MACOS", 1_200_000)))
                .isEqualTo("맥북도 보기");
        assertThat(ResultShortCopy.relaxationLabel(conditionRelaxation(Condition.WEIGHT, "2.1", 840_000)))
                .isEqualTo("2.1kg까지 보기");
        assertThat(ResultShortCopy.relaxationLabel(conditionRelaxation(Condition.RAM_UPGRADE, "false", 840_000)))
                .isEqualTo("RAM 추가 조건 빼기");
        assertThat(ResultShortCopy.relaxationLabel(conditionRelaxation(Condition.RAM, "16", 840_000)))
                .isEqualTo("RAM 16GB까지 보기");
        assertThat(ResultShortCopy.relaxationLabel(conditionRelaxation(Condition.STORAGE, "256", 840_000)))
                .isEqualTo("저장 256GB까지 보기");
        assertThat(ResultShortCopy.relaxationLabel(conditionRelaxation(Condition.SCREEN_MIN, "16", 840_000)))
                .isEqualTo("화면 16형까지 보기");
        Relaxation heavier = relaxation(Relaxation.Kind.HEAVIER, "HOME", 840_000);
        assertThat(ResultShortCopy.relaxationLabel(heavier)).isEqualTo("더 무거운 상품도 허용하기");
        Relaxation preferred = relaxation(Relaxation.Kind.PREFERRED_CONDITION, "maxWeightKg", 840_000);
        assertThat(ResultShortCopy.relaxationLabel(preferred)).isEqualTo("선호 조건 maxWeightKg 양보하기");
    }

    @Test
    void relaxationBadgeNamesTheConditionToChange() {
        assertThat(ResultShortCopy.relaxationBadge(
                relaxation(Relaxation.Kind.RAISE_BUDGET, "1390000", 1_390_000)))
                .isEqualTo("예산 1,390,000원이면");
        assertThat(ResultShortCopy.relaxationBadge(
                relaxation(Relaxation.Kind.ALLOW_SELF_INSTALL, "WINDOWS_SELF_INSTALL", 700_000)))
                .isEqualTo("윈도우를 직접 설치하면");
        assertThat(ResultShortCopy.relaxationBadge(
                relaxation(Relaxation.Kind.ALLOW_SELF_INSTALL_AND_RAISE_BUDGET, "1290000", 1_290_000)))
                .isEqualTo("직접 설치하고 예산 1,290,000원이면");
        assertThat(ResultShortCopy.relaxationBadge(
                relaxation(Relaxation.Kind.SECONDARY_PURPOSE, "LIGHT_GAME", 840_000)))
                .isEqualTo("롤·발로란트를 빼면");
        assertThat(ResultShortCopy.relaxationBadge(
                relaxation(Relaxation.Kind.SECONDARY_PURPOSE, "HEAVY_GAME", 840_000)))
                .isEqualTo("고사양 게임을 빼면");
        assertThat(ResultShortCopy.relaxationBadge(
                relaxation(Relaxation.Kind.ALLOW_MACOS, "MACOS", 840_000)))
                .isEqualTo("맥북도 괜찮다면");
        assertThat(ResultShortCopy.relaxationBadge(
                conditionRelaxation(Condition.WEIGHT, "1.4", 840_000)))
                .isEqualTo("무게 1.4kg까지 보면");
        assertThat(ResultShortCopy.relaxationBadge(
                conditionRelaxation(Condition.RAM, "16", 840_000)))
                .isEqualTo("RAM 16GB까지 보면");
        assertThat(ResultShortCopy.relaxationBadge(
                conditionRelaxation(Condition.STORAGE, "256", 840_000)))
                .isEqualTo("저장 공간 256GB까지 보면");
        assertThat(ResultShortCopy.relaxationBadge(
                conditionRelaxation(Condition.SCREEN_MIN, "16", 840_000)))
                .isEqualTo("화면 16형까지 보면");
    }

    @Test
    void formatsRelaxationAmountAndAddsWindowsCostOnlyWhenItIsUnknown() {
        Relaxation selfInstall = relaxation(Relaxation.Kind.ALLOW_SELF_INSTALL, "WINDOWS_SELF_INSTALL", 1_599_000);
        assertThat(ResultShortCopy.relaxationAmount(selfInstall, false, null))
                .isEqualTo("1,599,000원 + 윈도우 구입비");
        assertThat(ResultShortCopy.relaxationAmount(selfInstall, true, null)).isEqualTo("1,599,000원");
        assertThat(ResultShortCopy.relaxationAmount(selfInstall, false, 100_000)).isEqualTo("1,599,000원");
        Relaxation combined = relaxation(
                Relaxation.Kind.ALLOW_SELF_INSTALL_AND_RAISE_BUDGET, "1599000", 1_599_000);
        assertThat(ResultShortCopy.relaxationAmount(combined, false, null))
                .isEqualTo("1,599,000원 + 윈도우 구입비");
        Relaxation budget = relaxation(Relaxation.Kind.RAISE_BUDGET, "1050000", 1_050_000);
        assertThat(ResultShortCopy.relaxationAmount(budget, false, null)).isEqualTo("1,050,000원");
    }

    private static Relaxation relaxation(Relaxation.Kind kind, String value, long exampleTotalCostWon) {
        return new Relaxation(kind, value, 4L, exampleTotalCostWon);
    }

    private static Relaxation conditionRelaxation(Condition condition, String value, long exampleTotalCostWon) {
        return new Relaxation(Relaxation.Kind.CONDITION, value, 4L, exampleTotalCostWon, condition);
    }

    private static Note note(String code, String text) {
        return new Note(code, text);
    }

    private static Difference difference(String field, String base, String other,
                                         Difference.Direction direction, String text) {
        return new Difference(field, base, other, direction, text);
    }
}
