package going9.laptopgg.ai;

import going9.laptopgg.recommendation.Carry;
import going9.laptopgg.recommendation.Purpose;

import java.util.List;
import java.util.Map;
import java.util.Set;

final class ExampleNeeds {
    private static final Map<String, InterpretedNeeds> ANSWERS = Map.of(
            "대학생이고 매일 통학해요. 문서 작업과 가끔 롤을 해요. 예산은 100만원이에요.",
            answer(1_000_000, Purpose.DOCUMENT, List.of(Purpose.LIGHT_GAME), Carry.DAILY),
            "재택근무를 주로 하고 가끔 출장을 가요. 코딩을 해요. 예산은 170만원이에요.",
            answer(1_700_000, Purpose.CODING, List.of(), Carry.SOMETIMES),
            "사진 보정을 자주 해요. 가끔 들고 다녀요. 예산은 150만원이에요.",
            answer(1_500_000, Purpose.PHOTO_DESIGN, List.of(), Carry.SOMETIMES));

    private ExampleNeeds() {
    }

    static InterpretedNeeds find(String prepared) {
        return ANSWERS.get(prepared);
    }

    static Set<String> prompts() {
        return ANSWERS.keySet();
    }

    private static InterpretedNeeds answer(
            int budgetWon,
            Purpose primary,
            List<Purpose> secondary,
            Carry carry
    ) {
        return new InterpretedNeeds(
                budgetWon,
                primary,
                secondary,
                carry,
                List.of(),
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                Set.of(),
                List.of(),
                NeedsRules.questions(budgetWon, primary, carry, List.of()),
                Source.AI);
    }
}
