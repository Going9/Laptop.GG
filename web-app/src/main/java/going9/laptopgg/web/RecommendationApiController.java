package going9.laptopgg.web;

import going9.laptopgg.advice.AdviceService;
import going9.laptopgg.advice.NeedsForm;
import going9.laptopgg.recommendation.Difference;
import going9.laptopgg.recommendation.Fit;
import going9.laptopgg.recommendation.LaptopOffer;
import going9.laptopgg.recommendation.Note;
import going9.laptopgg.recommendation.Pick;
import going9.laptopgg.recommendation.Purpose;
import going9.laptopgg.recommendation.Recommendation;
import going9.laptopgg.recommendation.Relaxation;
import going9.laptopgg.web.dto.response.RecommendationApiResponse;
import going9.laptopgg.web.view.RecommendationPageModelFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
public class RecommendationApiController {
    private final AdviceService advice;
    private final RecommendationPageModelFactory pageModelFactory;

    public RecommendationApiController(AdviceService advice, RecommendationPageModelFactory pageModelFactory) {
        this.advice = advice;
        this.pageModelFactory = pageModelFactory;
    }

    @GetMapping("/api/recommendations")
    public RecommendationApiResponse recommendations(@ModelAttribute NeedsForm needsForm) {
        Recommendation recommendation = advice.recommend(needsForm);
        List<RecommendationApiResponse.RecommendationApiPick> picks = new ArrayList<>();
        recommendation.economical().ifPresent(pick -> picks.add(apiPick(pick)));
        recommendation.alternative().ifPresent(pick -> picks.add(apiPick(pick)));
        List<RecommendationApiResponse.ExclusionResponse> excluded = recommendation.excluded().entrySet()
                .stream()
                .filter(entry -> entry.getValue() > 0)
                .sorted(Map.Entry.comparingByKey())
                .map(entry -> new RecommendationApiResponse.ExclusionResponse(
                        entry.getKey().name(), entry.getValue()))
                .toList();
        List<RecommendationApiResponse.RelaxationResponse> relaxations = recommendation.relaxations().stream()
                .map(relaxation -> apiRelaxation(needsForm, relaxation))
                .toList();
        RecommendationApiResponse.RelaxationResponse cheaper = recommendation.cheaperTradeoff()
                .map(relaxation -> apiRelaxation(needsForm, relaxation))
                .orElse(null);
        return new RecommendationApiResponse(
                needsForm.toBuyerNeeds().budgetWon(),
                needsForm.toBuyerNeeds().primaryPurpose().name(),
                picks,
                excluded,
                relaxations,
                cheaper);
    }

    private RecommendationApiResponse.RecommendationApiPick apiPick(Pick pick) {
        LaptopOffer offer = pick.offer();
        Map<String, String> fits = new java.util.LinkedHashMap<>();
        for (Purpose purpose : Purpose.values()) {
            fits.put(purpose.name(), pick.fits().getOrDefault(purpose, Fit.UNKNOWN).name());
        }
        return new RecommendationApiResponse.RecommendationApiPick(
                offer.id(),
                offer.name(),
                offer.modelFamily(),
                offer.priceWon() == null ? 0 : offer.priceWon(),
                pick.totalCostWon(),
                pick.windowsCostUnknown(),
                pick.primaryFit().name(),
                fits,
                score(pick.primaryFit()),
                pick.reasons().stream().map(RecommendationApiController::note).toList(),
                pick.cautions().stream().map(RecommendationApiController::note).toList(),
                pick.unknowns().stream().map(RecommendationApiController::note).toList(),
                pick.differences().stream().map(RecommendationApiController::difference).toList(),
                advice.eligible(offer) ? offer.affiliateUrl() : null);
    }

    private RecommendationApiResponse.RelaxationResponse apiRelaxation(NeedsForm needsForm, Relaxation relaxation) {
        return new RecommendationApiResponse.RelaxationResponse(
                relaxation.kind().name(),
                relaxation.value(),
                relaxation.exampleLaptopId(),
                relaxation.exampleTotalCostWon(),
                pageModelFactory.relaxationResultUrl(needsForm, relaxation));
    }

    private static RecommendationApiResponse.NoteResponse note(Note note) {
        return new RecommendationApiResponse.NoteResponse(note.code(), note.text());
    }

    private static RecommendationApiResponse.DifferenceResponse difference(Difference difference) {
        return new RecommendationApiResponse.DifferenceResponse(
                difference.field(),
                difference.baseValue(),
                difference.otherValue(),
                difference.direction().name(),
                difference.text());
    }

    // score: 주 용도 판정 UNKNOWN=0, INSUFFICIENT=50, POSSIBLE=80, SUFFICIENT=100을 비교용 점수로 환산한다.
    private static double score(Fit fit) {
        return switch (fit) {
            case UNKNOWN -> 0.0;
            case INSUFFICIENT -> 50.0;
            case POSSIBLE -> 80.0;
            case SUFFICIENT -> 100.0;
        };
    }
}
