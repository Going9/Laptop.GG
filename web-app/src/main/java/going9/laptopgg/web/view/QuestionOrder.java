package going9.laptopgg.web.view;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public final class QuestionOrder {
    public static final List<String> DEFAULT = List.of("OS", "PURPOSE", "CARRY", "BUDGET", "MORE");
    public static final List<String> ASKABLE = List.of("OS", "PURPOSE", "CARRY", "BUDGET");

    private QuestionOrder() {
    }

    public static List<String> withAskedFirst(Collection<String> asked) {
        List<String> ordered = new ArrayList<>();
        for (String key : DEFAULT) {
            if (asked != null && asked.contains(key)) {
                ordered.add(key);
            }
        }
        for (String key : DEFAULT) {
            if (!ordered.contains(key)) {
                ordered.add(key);
            }
        }
        return List.copyOf(ordered);
    }
}
