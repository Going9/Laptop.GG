package going9.laptopgg.advice;

import going9.laptopgg.recommendation.Carry;
import going9.laptopgg.recommendation.OsChoice;
import going9.laptopgg.recommendation.Priority;
import going9.laptopgg.recommendation.Purpose;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NeedsFormTest {
    @Test
    void mapsLegacyUseCasesToNewPurposes() {
        Map<String, Purpose> legacy = Map.ofEntries(
                Map.entry("NOT_SURE", Purpose.DOCUMENT),
                Map.entry("OFFICE_STUDY", Purpose.DOCUMENT),
                Map.entry("PORTABLE_OFFICE", Purpose.DOCUMENT),
                Map.entry("BATTERY_FIRST", Purpose.DOCUMENT),
                Map.entry("CASUAL_GAME", Purpose.LIGHT_GAME),
                Map.entry("ONLINE_GAME", Purpose.LIGHT_GAME),
                Map.entry("AAA_GAME", Purpose.HEAVY_GAME),
                Map.entry("CREATOR", Purpose.PHOTO_DESIGN),
                Map.entry("OFFICE", Purpose.DOCUMENT),
                Map.entry("OFFICE_LOL", Purpose.LIGHT_GAME),
                Map.entry("LIGHT_OFFICE", Purpose.DOCUMENT),
                Map.entry("LIGHT_GAMING", Purpose.LIGHT_GAME),
                Map.entry("MAINSTREAM_GAMING", Purpose.LIGHT_GAME),
                Map.entry("HEAVY_GAMING", Purpose.HEAVY_GAME),
                Map.entry("LONG_BATTERY", Purpose.DOCUMENT));
        for (Map.Entry<String, Purpose> entry : legacy.entrySet()) {
            NeedsForm form = new NeedsForm();
            form.setPurpose("");
            form.setUseCase(entry.getKey());
            assertThat(form.toBuyerNeeds().primaryPurpose()).as(entry.getKey()).isEqualTo(entry.getValue());
        }
    }

    @Test
    void mapsLegacyWeightAndScreenListsAndKeepsPreferencesUnlessMust() {
        NeedsForm form = new NeedsForm();
        form.setBudget("1200000");
        form.setPurpose("CODING");
        form.setCarry("DAILY");
        form.setOs(List.of("WINDOWS_PREINSTALLED", "MACOS"));
        form.setLicense("true");
        form.setPriority("PORTABILITY");
        form.setCharger("true");
        form.setMaxWeightKg("1.4");
        form.setScreenSizes(List.of("14", "16"));
        form.setMinRam("16");
        form.setRamUpgrade("true");
        form.setMinStorage("512");
        form.setMust(List.of("ram", "screen"));

        var needs = form.toBuyerNeeds();

        assertThat(needs.budgetWon()).isEqualTo(1_200_000);
        assertThat(needs.primaryPurpose()).isEqualTo(Purpose.CODING);
        assertThat(needs.carry()).isEqualTo(Carry.DAILY);
        assertThat(needs.allowedOs()).containsExactlyInAnyOrder(OsChoice.WINDOWS_PREINSTALLED, OsChoice.MACOS);
        assertThat(needs.hasWindowsLicense()).isTrue();
        assertThat(needs.priority()).isEqualTo(Priority.PORTABILITY);
        assertThat(needs.carryCharger()).isTrue();
        assertThat(needs.required().maxWeightKg()).isEqualTo(1.4);
        assertThat(needs.required().minRamGb()).isEqualTo(16);
        assertThat(needs.preferred().ramUpgradeable()).isTrue();
        assertThat(needs.preferred().minStorageGb()).isEqualTo(512);
        assertThat(needs.required().minScreenInch()).isEqualTo(14);
        assertThat(needs.required().maxScreenInch()).isEqualTo(16);
        assertThat(needs.preferred().minRamGb()).isNull();
    }

    @Test
    void validatesReasonsInsteadOfSilentlyDroppingInvalidInput() {
        NeedsForm form = new NeedsForm();
        form.setBudget("abc");
        form.setPurpose("NOPE");
        form.setCarry("SOMETIMES");
        form.setOs(List.of("NOT_AN_OS"));
        form.setPriority("BALANCED");
        form.setMaxWeight("0");
        form.setMinScreen("18");
        form.setMaxScreen("14");
        form.setMust(List.of("unknown"));

        assertThat(form.validate()).hasSizeGreaterThanOrEqualTo(5);
        assertThatThrownBy(form::toBuyerNeeds).isInstanceOf(NeedsValidationException.class)
                .hasMessageContaining("예산");
    }

    @Test
    void canonicalQueryParamsDoNotEmitLegacyNames() {
        NeedsForm form = new NeedsForm();
        form.setUseCase("OFFICE_STUDY");
        form.setPurpose("");
        form.setMaxWeightKg("1.5");
        form.setScreenSizes(List.of("14", "16"));
        var params = form.toQueryParams();

        assertThat(params).containsKey("purpose").doesNotContainKeys("useCase", "maxWeightKg", "screenSizes");
        assertThat(params.get("purpose")).containsExactly("DOCUMENT");
        assertThat(params.get("maxWeight")).containsExactly("1.5");
        assertThat(params.get("minScreen")).containsExactly("14");
        assertThat(params.get("maxScreen")).containsExactly("16");
        assertThat(params.get("must")).contains("weight", "screen");
    }

    @Test
    void mustFieldsWithoutValuesDoNotCreateFiltersOrQueryParams() {
        NeedsForm form = new NeedsForm();
        form.setMust(List.of("weight", "ram", "ramUpgrade", "storage", "screen"));

        var needs = form.toBuyerNeeds();

        assertThat(needs.required().maxWeightKg()).isNull();
        assertThat(needs.required().minRamGb()).isNull();
        assertThat(needs.required().ramUpgradeable()).isNull();
        assertThat(needs.required().minStorageGb()).isNull();
        assertThat(needs.required().minScreenInch()).isNull();
        assertThat(needs.required().maxScreenInch()).isNull();
        assertThat(needs.preferred().maxWeightKg()).isNull();
        assertThat(needs.preferred().minRamGb()).isNull();
        assertThat(needs.preferred().ramUpgradeable()).isNull();
        assertThat(needs.preferred().minStorageGb()).isNull();
        assertThat(needs.preferred().minScreenInch()).isNull();
        assertThat(needs.preferred().maxScreenInch()).isNull();
        assertThat(form.toQueryParams()).doesNotContainKey("must");
    }

    @Test
    void mustOnlyAppliesWhenItsFieldHasAValue() {
        NeedsForm form = new NeedsForm();
        form.setMinRam("32");

        assertThat(form.toBuyerNeeds().required().minRamGb()).isNull();
        assertThat(form.toBuyerNeeds().preferred().minRamGb()).isEqualTo(32);
        assertThat(form.toQueryParams()).doesNotContainKey("must");

        form.setMust(List.of("ram"));
        assertThat(form.toBuyerNeeds().required().minRamGb()).isEqualTo(32);
        assertThat(form.toBuyerNeeds().preferred().minRamGb()).isNull();
        assertThat(form.toQueryParams().get("must")).containsExactly("ram");

        form.setMinRam("");
        assertThat(form.toBuyerNeeds().required().minRamGb()).isNull();
        assertThat(form.toQueryParams()).doesNotContainKey("must");
    }

    @Test
    void legacyUseCaseWinsOnlyWhenPurposeIsNotExplicitlyGiven() {
        NeedsForm implicit = new NeedsForm();
        implicit.setUseCase("AAA_GAME");
        assertThat(implicit.effectivePurpose()).isEqualTo(Purpose.HEAVY_GAME);
        assertThat(implicit.toBuyerNeeds().primaryPurpose()).isEqualTo(Purpose.HEAVY_GAME);

        NeedsForm explicit = new NeedsForm();
        explicit.setPurpose("CODING");
        explicit.setUseCase("AAA_GAME");
        assertThat(explicit.toBuyerNeeds().primaryPurpose()).isEqualTo(Purpose.CODING);

        assertThat(new NeedsForm().toBuyerNeeds().primaryPurpose()).isEqualTo(Purpose.DOCUMENT);
    }

    @Test
    void explicitBlankPurposeIsNotSilentlyDefaulted() {
        NeedsForm form = new NeedsForm();
        form.setPurpose("");
        assertThat(form.validate()).contains("주 용도를 선택해 주세요.");
    }

    @Test
    void parsesBudgetInManwonAndFormattedWonValues() {
        for (String raw : List.of("120", "120만원", "1,200,000", "1,200,000원", "1200000")) {
            NeedsForm form = new NeedsForm();
            form.setBudget(raw);
            assertThat(form.effectiveBudgetWon()).as(raw).isEqualTo(1_200_000);
            assertThat(form.toBuyerNeeds().budgetWon()).as(raw).isEqualTo(1_200_000);
        }
        NeedsForm form = new NeedsForm();
        form.setBudget("850000");
        assertThat(form.toBuyerNeeds().budgetWon()).isEqualTo(850_000);
        form.setBudget("0");
        assertThat(form.validate()).anyMatch(error -> error.contains("0원보다 커야"));
        form.setBudget("abc");
        assertThat(form.validate()).anyMatch(error -> error.contains("예산"));
    }

    @Test
    void formatsBudgetInputInManwonWithoutLosingLegacyValues() {
        NeedsForm form = new NeedsForm();
        assertThat(form.getBudgetInputValue()).isEqualTo("150");
        form.setBudget("1200000");
        assertThat(form.getBudgetInputValue()).isEqualTo("120");
        form.setBudget("120만원");
        assertThat(form.getBudgetInputValue()).isEqualTo("120");
        form.setBudget("");
        assertThat(form.getBudgetInputValue()).isEmpty();
    }

    @Test
    void rejectsMoreThanThreeSecondaryPurposes() {
        NeedsForm form = new NeedsForm();
        form.setAlso(List.of("CODING", "PHOTO_DESIGN", "VIDEO_EDIT", "LIGHT_GAME"));
        assertThat(form.validate()).contains("함께 하는 일은 3개까지 고를 수 있어요.");
    }
}
