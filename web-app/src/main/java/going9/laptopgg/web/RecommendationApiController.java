package going9.laptopgg.web;

import going9.laptopgg.advice.AdviceService;
import going9.laptopgg.advice.NeedsParseResult;
import going9.laptopgg.advice.NeedsQueryService;
import going9.laptopgg.advice.NeedsValidationException;
import going9.laptopgg.advice.RecommendationNeeds;
import going9.laptopgg.advice.TemplateNeedsAdapter;
import going9.laptopgg.recommendation.Difference;
import going9.laptopgg.recommendation.Fit;
import going9.laptopgg.recommendation.BuyerNeeds;
import going9.laptopgg.recommendation.LaptopOffer;
import going9.laptopgg.recommendation.Note;
import going9.laptopgg.recommendation.Pick;
import going9.laptopgg.recommendation.Purpose;
import going9.laptopgg.recommendation.Recommendation;
import going9.laptopgg.recommendation.Relaxation;
import going9.laptopgg.web.dto.response.RecommendationApiResponse;
import going9.laptopgg.web.view.RecommendationPageModelFactory;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
public class RecommendationApiController {
    private final AdviceService advice;
    private final RecommendationPageModelFactory pageModelFactory;
    private final NeedsQueryService queryService;
    private final TemplateNeedsAdapter needsAdapter;

    public RecommendationApiController(AdviceService advice, RecommendationPageModelFactory pageModelFactory,
                                       NeedsQueryService queryService, TemplateNeedsAdapter needsAdapter) {
        this.advice = advice;
        this.pageModelFactory = pageModelFactory;
        this.queryService = queryService;
        this.needsAdapter = needsAdapter;
    }

    @GetMapping("/api/recommendations")
    public RecommendationApiResponse recommendations(HttpServletRequest request) {
        NeedsParseResult parsed = queryService.parse(request, true);
        if (!parsed.valid()) {
            throw new NeedsValidationException(parsed.errors());
        }
        RecommendationNeeds conditions = parsed.needs();
        BuyerNeeds needs = needsAdapter.toBuyerNeeds(conditions);
        Recommendation recommendation = advice.recommend(needs);
        List<RecommendationApiResponse.RecommendationApiPick> picks = new ArrayList<>();
        recommendation.best().ifPresent(pick -> picks.add(apiPick(pick)));
        recommendation.alternative().ifPresent(pick -> picks.add(apiPick(pick)));
        List<RecommendationApiResponse.ExclusionResponse> excluded = recommendation.excluded().entrySet()
                .stream()
                .filter(entry -> entry.getValue() > 0)
                .sorted(Map.Entry.comparingByKey())
                .map(entry -> new RecommendationApiResponse.ExclusionResponse(
                        entry.getKey().name(), entry.getValue()))
                .toList();
        List<RecommendationApiResponse.RelaxationResponse> relaxations = recommendation.relaxations().stream()
                .map(relaxation -> apiRelaxation(conditions, relaxation))
                .toList();
        RecommendationApiResponse.RelaxationResponse cheaper = recommendation.cheaperTradeoff()
                .map(relaxation -> apiRelaxation(conditions, relaxation))
                .orElse(null);
        return new RecommendationApiResponse(
                needs.budgetWon(),
                needs.primaryPurpose().name(),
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
                pick.score(),
                pick.reasons().stream().map(RecommendationApiController::note).toList(),
                pick.cautions().stream().map(RecommendationApiController::note).toList(),
                pick.unknowns().stream().map(RecommendationApiController::note).toList(),
                pick.differences().stream().map(RecommendationApiController::difference).toList(),
                advice.eligible(offer) ? offer.affiliateUrl() : null);
    }

    private RecommendationApiResponse.RelaxationResponse apiRelaxation(
            RecommendationNeeds conditions, Relaxation relaxation) {
        return new RecommendationApiResponse.RelaxationResponse(
                relaxation.kind().name(),
                relaxation.value(),
                relaxation.exampleLaptopId(),
                relaxation.exampleTotalCostWon(),
                pageModelFactory.relaxationResultUrl(conditions, relaxation));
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

}
