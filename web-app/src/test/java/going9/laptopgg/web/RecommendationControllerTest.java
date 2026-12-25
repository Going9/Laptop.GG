package going9.laptopgg.web;

import going9.laptopgg.advice.AdviceService;
import going9.laptopgg.advice.NeedsForm;
import going9.laptopgg.catalog.PublicCatalog;
import going9.laptopgg.recommendation.Purpose;
import going9.laptopgg.recommendation.Recommendation;
import going9.laptopgg.recommendation.RecommendationUseCase;
import going9.laptopgg.web.dto.request.LaptopRecommendationRequest;
import going9.laptopgg.web.dto.request.LegacyRecommendationPurpose;
import going9.laptopgg.web.dto.response.PagedResponse;
import going9.laptopgg.web.view.RecommendationPageModelFactory;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.util.LinkedMultiValueMap;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RecommendationControllerTest {
    private final AdviceService advice = mock(AdviceService.class);
    private final PublicCatalog catalog = mock(PublicCatalog.class);
    private final RecommendationPageModelFactory factory = mock(RecommendationPageModelFactory.class);
    private final RecommendationApiController controller = new RecommendationApiController(advice, catalog, factory);

    @Test
    void legacyPurposeIsAdaptedAtWebBoundary() {
        LaptopRecommendationRequest request = new LaptopRecommendationRequest();
        request.setPurpose(LegacyRecommendationPurpose.OFFICE_LOL);

        assertThat(request.resolvedUseCase()).isEqualTo(RecommendationUseCase.CASUAL_GAME);
        assertThat(request.toNeedsForm().toBuyerNeeds().primaryPurpose()).isEqualTo(Purpose.LIGHT_GAME);
    }

    @Test
    void explicitUseCaseWinsOverLegacyPurpose() {
        LaptopRecommendationRequest request = new LaptopRecommendationRequest();
        request.setUseCase(RecommendationUseCase.CREATOR);
        request.setPurpose(LegacyRecommendationPurpose.OFFICE);

        assertThat(request.resolvedUseCase()).isEqualTo(RecommendationUseCase.CREATOR);
        assertThat(request.toNeedsForm().toBuyerNeeds().primaryPurpose()).isEqualTo(Purpose.PHOTO_DESIGN);
    }

    @Test
    void recommendApiParsesPageQueryAndKeepsSortShape() {
        Recommendation empty = new Recommendation(Optional.empty(), Optional.empty(), Map.of(), List.of(),
                Optional.empty());
        when(advice.recommend(any(NeedsForm.class))).thenReturn(empty);
        LinkedMultiValueMap<String, String> parameters = new LinkedMultiValueMap<>();
        parameters.add("sort", "price,desc");
        LaptopRecommendationRequest request = new LaptopRecommendationRequest();
        request.setUseCase(RecommendationUseCase.OFFICE_STUDY);

        PagedResponse<?> response = controller.recommendLaptops(request, 1, 25, parameters);

        assertThat(response.page()).isEqualTo(1);
        assertThat(response.size()).isEqualTo(25);
        assertThat(response.totalElements()).isZero();
        assertThat(response.totalPages()).isZero();
        assertThat(response.hasNext()).isFalse();
        assertThat(response.hasPrevious()).isFalse();
        assertThat(response.sort()).containsExactly(new PagedResponse.SortOrderResponse("price", "DESC"));
        ArgumentCaptor<NeedsForm> captor = ArgumentCaptor.forClass(NeedsForm.class);
        verify(advice).recommend(captor.capture());
        assertThat(captor.getValue().toBuyerNeeds().primaryPurpose()).isEqualTo(Purpose.DOCUMENT);
    }

    @Test
    void recommendApiKeepsPaginationWithinOperationalBounds() {
        Recommendation empty = new Recommendation(Optional.empty(), Optional.empty(), Map.of(), List.of(),
                Optional.empty());
        when(advice.recommend(any(NeedsForm.class))).thenReturn(empty);
        LinkedMultiValueMap<String, String> parameters = new LinkedMultiValueMap<>();
        parameters.add("sort", "unknown,desc");

        PagedResponse<?> response = controller.recommendLaptops(new LaptopRecommendationRequest(), -1, 5_000,
                parameters);

        assertThat(response.page()).isZero();
        assertThat(response.size()).isEqualTo(100);
        assertThat(response.sort()).containsExactly(new PagedResponse.SortOrderResponse("recommended", "DESC"));
    }

    @Test
    void recommendApiHugePageDoesNotOverflowPageTimesSize() {
        Recommendation empty = new Recommendation(Optional.empty(), Optional.empty(), Map.of(), List.of(),
                Optional.empty());
        when(advice.recommend(any(NeedsForm.class))).thenReturn(empty);
        PagedResponse<?> response = controller.recommendLaptops(
                new LaptopRecommendationRequest(), Integer.MAX_VALUE, 100, new LinkedMultiValueMap<>());

        assertThat(response.content()).isEmpty();
        assertThat(response.totalElements()).isZero();
        assertThat(response.hasNext()).isFalse();

        PagedResponse<String> direct = PagedResponse.of(
                List.of("a", "b"), Integer.MAX_VALUE, 100, null);
        assertThat(direct.content()).isEmpty();
        assertThat(direct.hasNext()).isFalse();
    }

    @Test
    void pagedResponseKeepsPublicSortPropertyAndSlicesContent() {
        PagedResponse<String> response = PagedResponse.of(
                List.of("a", "b", "c"), 1, 2,
                List.of(new PagedResponse.SortOrderResponse("price", "ASC")));

        assertThat(response.content()).containsExactly("c");
        assertThat(response.totalElements()).isEqualTo(3);
        assertThat(response.totalPages()).isEqualTo(2);
        assertThat(response.hasNext()).isFalse();
        assertThat(response.hasPrevious()).isTrue();
        assertThat(response.sort().get(0).property()).isEqualTo("price");
    }
}
