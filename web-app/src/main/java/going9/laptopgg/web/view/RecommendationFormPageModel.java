package going9.laptopgg.web.view;

import java.util.List;

public record RecommendationFormPageModel(
        List<Option> categories,
        FieldView carryField,
        FieldView osField,
        FieldView priorityField,
        FieldView licenseField,
        FieldView chargerField,
        List<FieldGroup> groups,
        String categoryTemplatesJson
) {
    public record Option(String value, String label) {
    }

    public record FieldGroup(String title, List<FieldView> fields) {
    }

    public record FieldView(
            String key,
            String label,
            String type,
            boolean multi,
            boolean singleLevel,
            boolean booleanField,
            boolean brandField,
            List<Option> options,
            String mustValue,
            String wantValue,
            List<String> selectedValues,
            String mustParam,
            String wantParam
    ) {
    }
}
