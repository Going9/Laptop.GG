package going9.laptopgg.recommendation;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

public record BuyerNeeds(
        int budgetWon,
        Purpose primaryPurpose,
        Set<Purpose> secondaryPurposes,
        Carry carry,
        Set<OsChoice> allowedOs,
        boolean hasWindowsLicense,
        Priority priority,
        boolean carryCharger,
        Conditions required,
        Conditions preferred,
        Conditions categoryPreferred,
        AsWeight asWeight
) {
    public BuyerNeeds {
        if (budgetWon < 1) {
            throw new IllegalArgumentException("budgetWon must be at least 1");
        }
        if (primaryPurpose == null) {
            throw new IllegalArgumentException("primaryPurpose must not be null");
        }
        if (carry == null) {
            throw new IllegalArgumentException("carry must not be null");
        }
        if (priority == null) {
            throw new IllegalArgumentException("priority must not be null");
        }
        if (allowedOs == null || allowedOs.isEmpty()) {
            throw new IllegalArgumentException("allowedOs must not be empty");
        }
        if (secondaryPurposes != null) {
            for (Purpose purpose : secondaryPurposes) {
                if (purpose == null) {
                    throw new IllegalArgumentException("secondaryPurposes must not contain null");
                }
            }
        }
        Set<OsChoice> allowed = new HashSet<>();
        for (OsChoice choice : allowedOs) {
            if (choice == null) {
                throw new IllegalArgumentException("allowedOs must not contain null");
            }
            allowed.add(choice);
        }
        if (allowed.contains(OsChoice.WINDOWS_SELF_INSTALL)) {
            allowed.add(OsChoice.WINDOWS_PREINSTALLED);
        }
        Set<Purpose> secondary = new HashSet<>();
        if (secondaryPurposes != null) {
            secondary.addAll(secondaryPurposes);
        }
        secondary.remove(primaryPurpose);
        secondaryPurposes = Set.copyOf(secondary);
        allowedOs = Set.copyOf(allowed);
        required = Objects.requireNonNullElse(required, Conditions.none());
        preferred = Objects.requireNonNullElse(preferred, Conditions.none());
        categoryPreferred = Objects.requireNonNullElse(categoryPreferred, Conditions.none());
        asWeight = Objects.requireNonNullElse(asWeight, AsWeight.LOW);
    }

    public BuyerNeeds(
            int budgetWon,
            Purpose primaryPurpose,
            Set<Purpose> secondaryPurposes,
            Carry carry,
            Set<OsChoice> allowedOs,
            boolean hasWindowsLicense,
            Priority priority,
            boolean carryCharger,
            Conditions required,
            Conditions preferred
    ) {
        this(budgetWon, primaryPurpose, secondaryPurposes, carry, allowedOs, hasWindowsLicense,
                priority, carryCharger, required, preferred, Conditions.none(), AsWeight.LOW);
    }

    /** Alias for the user's preferred conditions. */
    public Conditions userPreferred() {
        return preferred;
    }
}
