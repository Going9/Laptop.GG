package going9.laptopgg.advice;

import going9.laptopgg.recommendation.Carry;
import going9.laptopgg.recommendation.OsChoice;
import going9.laptopgg.recommendation.Priority;
import going9.laptopgg.recommendation.Purpose;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NeedsFormTest {
    @Test
    void mapsLegacyUseCasesToNewPurposes() {
        List<String> document = List.of("NOT_SURE", "OFFICE_STUDY", "PORTABLE_OFFICE", "BATTERY_FIRST",
                "OFFICE", "LIGHT_OFFICE", "LONG_BATTERY");
        for (String legacy : document) {
            NeedsForm form = new NeedsForm();
            form.setPurpose("");
            form.setUseCase(legacy);
            assertThat(form.toBuyerNeeds().primaryPurpose()).as(legacy).isEqualTo(Purpose.DOCUMENT);
        }
        assertThat(legacyPurpose("CASUAL_GAME")).isEqualTo(Purpose.LIGHT_GAME);
        assertThat(legacyPurpose("ONLINE_GAME")).isEqualTo(Purpose.LIGHT_GAME);
        assertThat(legacyPurpose("AAA_GAME")).isEqualTo(Purpose.HEAVY_GAME);
        assertThat(legacyPurpose("CREATOR")).isEqualTo(Purpose.PHOTO_DESIGN);
        assertThat(legacyPurpose("OFFICE_LOL")).isEqualTo(Purpose.LIGHT_GAME);
        assertThat(legacyPurpose("HEAVY_GAMING")).isEqualTo(Purpose.HEAVY_GAME);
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

    private static Purpose legacyPurpose(String value) {
        return NeedsForm.legacyPurpose(value);
    }
}
