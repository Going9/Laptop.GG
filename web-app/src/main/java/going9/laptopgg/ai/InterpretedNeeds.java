package going9.laptopgg.ai;

import going9.laptopgg.recommendation.Carry;
import going9.laptopgg.recommendation.OsChoice;
import going9.laptopgg.recommendation.Priority;
import going9.laptopgg.recommendation.Purpose;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public record InterpretedNeeds(
        Integer budgetWon,
        Purpose primaryPurpose,
        List<Purpose> secondaryPurposes,
        Carry carry,
        List<OsChoice> allowedOs,
        Boolean hasWindowsLicense,
        Priority priority,
        Double maxWeightKg,
        Integer minRamGb,
        Boolean ramUpgradeable,
        Integer minStorageGb,
        Integer minScreenInch,
        Integer maxScreenInch,
        Set<String> must,
        List<String> programs,
        List<Question> questions,
        Source source
) {
    public InterpretedNeeds {
        secondaryPurposes = secondaryPurposes == null ? List.of() : List.copyOf(secondaryPurposes);
        allowedOs = allowedOs == null ? List.of() : List.copyOf(allowedOs);
        must = must == null ? Set.of()
                : Collections.unmodifiableSet(new LinkedHashSet<>(must));
        programs = programs == null ? List.of() : List.copyOf(programs);
        questions = questions == null ? List.of() : List.copyOf(questions);
    }
}
