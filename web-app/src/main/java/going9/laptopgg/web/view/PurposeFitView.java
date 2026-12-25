package going9.laptopgg.web.view;

import going9.laptopgg.recommendation.Fit;
import going9.laptopgg.recommendation.Purpose;

public record PurposeFitView(String purpose, String purposeLabel, String choiceLabel, String fit, String fitLabel) {
    public static PurposeFitView of(Purpose purpose, Fit fit) {
        return new PurposeFitView(purpose.name(), Labels.purpose(purpose), Labels.needsPurpose(purpose),
                fit.name(), Labels.fit(fit));
    }
}
