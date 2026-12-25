package going9.laptopgg.recommendation;

import java.util.List;
import java.util.Optional;

public record PurchaseCheck(
        Verdict verdict,
        Optional<Pick> evaluated,
        List<Note> passed,
        List<Note> warnings,
        List<Note> unknowns,
        List<String> sellerQuestions,
        Optional<LaptopOffer> betterOption,
        boolean purchasable
) {
    public enum Verdict {
        BUY,
        CONDITIONAL,
        OTHER_OPTION,
        INSUFFICIENT_INFO
    }

    public PurchaseCheck {
        evaluated = evaluated == null ? Optional.empty() : evaluated;
        passed = passed == null ? List.of() : List.copyOf(passed);
        warnings = warnings == null ? List.of() : List.copyOf(warnings);
        unknowns = unknowns == null ? List.of() : List.copyOf(unknowns);
        sellerQuestions = sellerQuestions == null ? List.of() : List.copyOf(sellerQuestions);
        betterOption = betterOption == null ? Optional.empty() : betterOption;
    }
}
