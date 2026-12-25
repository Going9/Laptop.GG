package going9.laptopgg.web.dto.request;

import going9.laptopgg.advice.NeedsForm;
import going9.laptopgg.recommendation.RecommendationUseCase;

import java.util.ArrayList;
import java.util.List;

public class LaptopRecommendationRequest {
    public static final List<Integer> COMMON_SCREEN_SIZES = List.of(13, 14, 15, 16);
    public static final List<Integer> ALL_SELECTABLE_SCREEN_SIZES = List.of(13, 14, 15, 16, 17, 18);

    private int budget = 1_500_000;
    private double maxWeightKg = 1.5;
    private List<Integer> screenSizes = new ArrayList<>();
    private ScreenSizeMode screenSizeMode;
    private RecommendationUseCase useCase;
    private LegacyRecommendationPurpose purpose;

    public LaptopRecommendationRequest() {
    }

    public int getBudget() {
        return budget;
    }

    public void setBudget(int budget) {
        this.budget = budget;
    }

    public double getMaxWeightKg() {
        return maxWeightKg;
    }

    public void setMaxWeightKg(double maxWeightKg) {
        this.maxWeightKg = maxWeightKg;
    }

    public List<Integer> getScreenSizes() {
        return screenSizes;
    }

    public void setScreenSizes(List<Integer> screenSizes) {
        this.screenSizes = screenSizes == null ? new ArrayList<>() : new ArrayList<>(screenSizes);
    }

    public ScreenSizeMode getScreenSizeMode() {
        return screenSizeMode;
    }

    public void setScreenSizeMode(ScreenSizeMode screenSizeMode) {
        this.screenSizeMode = screenSizeMode;
    }

    public RecommendationUseCase getUseCase() {
        return useCase;
    }

    public void setUseCase(RecommendationUseCase useCase) {
        this.useCase = useCase;
    }

    public LegacyRecommendationPurpose getPurpose() {
        return purpose;
    }

    public void setPurpose(LegacyRecommendationPurpose purpose) {
        this.purpose = purpose;
    }

    public RecommendationUseCase resolvedUseCase() {
        if (useCase != null) {
            return useCase;
        }
        if (purpose == null) {
            return RecommendationUseCase.NOT_SURE;
        }
        return switch (purpose) {
            case OFFICE -> RecommendationUseCase.OFFICE_STUDY;
            case OFFICE_LOL -> RecommendationUseCase.CASUAL_GAME;
            case LIGHT_OFFICE -> RecommendationUseCase.PORTABLE_OFFICE;
            case CREATOR -> RecommendationUseCase.CREATOR;
            case LIGHT_GAMING, MAINSTREAM_GAMING -> RecommendationUseCase.ONLINE_GAME;
            case HEAVY_GAMING -> RecommendationUseCase.AAA_GAME;
            case LONG_BATTERY -> RecommendationUseCase.BATTERY_FIRST;
        };
    }

    public NeedsForm toNeedsForm() {
        NeedsForm form = new NeedsForm();
        form.setBudget(String.valueOf(budget));
        form.setMaxWeightKg(String.valueOf(maxWeightKg));
        List<String> sizes = new ArrayList<>();
        for (Integer size : screenSizes) {
            if (size != null) {
                sizes.add(String.valueOf(size));
            }
        }
        form.setScreenSizes(sizes);
        if (useCase != null) {
            form.setPurpose("");
            form.setUseCase(useCase.name());
        } else if (purpose != null) {
            form.setPurpose(resolvedUseCase().name());
        } else {
            form.setPurpose(RecommendationUseCase.NOT_SURE.name());
        }
        return form;
    }
}
