package going9.laptopgg.web;

import going9.laptopgg.advice.NeedsForm;
import going9.laptopgg.catalog.DisplayColor;
import going9.laptopgg.catalog.LaptopDetail;
import going9.laptopgg.catalog.LaptopDetailPageData;
import going9.laptopgg.catalog.LaptopDetailService;
import going9.laptopgg.comment.CommentModels;
import going9.laptopgg.comment.CommentService;
import going9.laptopgg.insight.InsightRecorder;
import going9.laptopgg.recommendation.Assessment;
import going9.laptopgg.web.dto.response.CommentResponse;
import going9.laptopgg.web.view.LaptopDetailPageModel;
import going9.laptopgg.web.view.LaptopDetailPageModelFactory;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.ui.ExtendedModelMap;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LaptopPageControllerTest {
    private final LaptopDetailService detailService = mock(LaptopDetailService.class);
    private final CommentService commentService = mock(CommentService.class);
    private final InsightRecorder insights = mock(InsightRecorder.class);
    private final LaptopPageController controller = new LaptopPageController(
            detailService, commentService, new LaptopDetailPageModelFactory(), insights);

    @Test
    void laptopDetailDelegatesToServicesAndKeepsModelAttributes() {
        LaptopDetail detail = detail(10L);
        LaptopDetailPageData data = new LaptopDetailPageData(
                detail, List.of(), null, new Assessment(Map.of(), 2, 1, List.of()),
                List.of(), List.of(), List.of());
        when(detailService.getPage(10L)).thenReturn(data);
        when(commentService.listByLaptop(10L)).thenReturn(
                List.of(new CommentModels.CommentResult(1L, "iggy", "좋아요")));
        ExtendedModelMap model = new ExtendedModelMap();

        String viewName = controller.showLaptopDetail(
                10L, new NeedsForm(), model, new MockHttpServletRequest());

        assertThat(viewName).isEqualTo("laptop-detail");
        LaptopDetailPageModel page = (LaptopDetailPageModel) model.get("laptopPage");
        assertThat(page.laptopDetail()).isEqualTo(LaptopDetailResponse.from(detail));
        assertThat(page.comments()).containsExactly(new CommentResponse(1L, "iggy", "좋아요"));
        assertThat(page.commentRequest().getLaptopId()).isEqualTo(10L);
        verify(detailService).getPage(10L);
    }

    @Test
    void publicApiReturnsCanonicalInternalDetailUrlOnlyForManagedProducts() {
        LaptopDetail source = detail(10L);
        LaptopDetail managed = new LaptopDetail(
                source.id(), source.name(), source.imageUrl(), source.manufacturer(), source.detailPage(),
                source.price(), source.cpuManufacturer(), source.cpu(), source.os(), source.screenSize(),
                source.resolution(), source.brightness(), source.refreshRate(), source.ramSize(),
                source.ramType(), source.isRamReplaceable(), source.graphicsType(), source.tgp(),
                source.thunderboltCount(), source.usbCCount(), source.usbACount(), source.sdCard(),
                source.isSupportsPdCharging(), source.batteryCapacity(), source.storageCapacity(),
                source.storageSlotCount(), source.weight(), source.usage(),
                "https://link.coupang.com/a/example", source.displayColor(), true,
                "2026-12-22", true);
        LaptopDetailService service = mock(LaptopDetailService.class);
        LaptopController api = new LaptopController(service);
        when(service.get(10L)).thenReturn(source, managed);

        assertThat(api.getLaptopDetail(10L).detailPage()).isEqualTo(source.detailPage());
        assertThat(api.getLaptopDetail(10L).detailPage()).isEqualTo("/laptops/10");
        assertThat(api.getLaptopDetail(10L).affiliateUrl()).isEqualTo("https://link.coupang.com/a/example");
    }

    private static LaptopDetail detail(long id) {
        return new LaptopDetail(
                id, "테스트 노트북", "https://example.com/laptop.jpg", "테스트",
                "https://prod.danawa.com/info/?pcode=1&cate=112758", 1_490_000, "인텔", "Core Ultra",
                "윈도우 11 홈", 14, "1920x1200", 300, 60, 16, "LPDDR5X", false, "Intel Graphics",
                0, 1, 2, 1, null, true, 60.0, 512, 1, 1.2, List.of("사무/인강용"),
                null, new DisplayColor(), false, null, false);
    }
}
