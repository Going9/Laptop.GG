package going9.laptopgg.web.controller

import going9.laptopgg.application.comment.CommentResult
import going9.laptopgg.application.laptop.GetLaptopDetailPageUseCase
import going9.laptopgg.application.laptop.LaptopDetailPageResult
import going9.laptopgg.application.laptop.LaptopDetailResult
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LaptopDetailPageRenderingTest {
    @Autowired
    lateinit var mockMvc: MockMvc

    @MockitoBean
    lateinit var getLaptopDetailPageUseCase: GetLaptopDetailPageUseCase

    @Test
    fun `laptop detail page renders comment create list edit and delete surface`() {
        Mockito.`when`(getLaptopDetailPageUseCase.get(10L))
            .thenReturn(
                LaptopDetailPageResult(
                    laptopDetail = laptopDetailResult(id = 10L),
                    comments = listOf(CommentResult(id = 1L, author = "iggy", content = "좋아요")),
                ),
            )

        val html = mockMvc.perform(get("/laptops/10"))
            .andExpect(status().isOk)
            .andReturn()
            .response
            .contentAsString

        assertThat(html).contains(
            "사용자 의견",
            "댓글 남기기",
            "좋아요",
            "comment-action",
            "/comments/1/edit",
            "/comments/1/delete",
        )
        assertThat(Regex("""name="laptopId"""").findAll(html).count()).isEqualTo(1)
    }

    @Test
    fun `laptop detail page renders unknown price fallback`() {
        Mockito.`when`(getLaptopDetailPageUseCase.get(11L))
            .thenReturn(
                LaptopDetailPageResult(
                    laptopDetail = laptopDetailResult(id = 11L, price = null),
                    comments = emptyList(),
                ),
            )

        val html = mockMvc.perform(get("/laptops/11"))
            .andExpect(status().isOk)
            .andReturn()
            .response
            .contentAsString

        assertThat(html).contains("가격 확인 불가")
    }

    @Test
    fun `active offer shows the affiliate disclosure and never the legacy purchase link`() {
        val result = laptopDetailResult(id = 12L).copy(
            affiliateUrl = "https://link.coupang.com/a/test123",
            affiliateManaged = true,
            affiliatePriceDate = "2026-12-22",
            recommendationReason = "가벼운 문서 작업용",
        )
        Mockito.`when`(getLaptopDetailPageUseCase.get(12L))
            .thenReturn(LaptopDetailPageResult(result, emptyList()))
        val html = mockMvc.perform(get("/laptops/12")).andExpect(status().isOk)
            .andReturn().response.contentAsString

        assertThat(html).contains("https://link.coupang.com/a/test123", "쿠팡에서 보기", "일정액의 수수료",
            "sponsored noopener noreferrer", "2026-12-22", "가벼운 문서 작업용")
            .doesNotContain("다나와에서 보기")
    }

    @Test
    fun `disabled offer preserves its detail but has no purchase destination`() {
        val result = laptopDetailResult(id = 13L).copy(affiliateManaged = true)
        Mockito.`when`(getLaptopDetailPageUseCase.get(13L))
            .thenReturn(LaptopDetailPageResult(result, emptyList()))
        val html = mockMvc.perform(get("/laptops/13")).andExpect(status().isOk)
            .andReturn().response.contentAsString

        assertThat(html).contains("테스트 노트북").doesNotContain("쿠팡에서 보기", "다나와에서 보기")
    }

    private fun laptopDetailResult(id: Long, price: Int? = 1_490_000): LaptopDetailResult {
        return LaptopDetailResult(
            id = id,
            name = "테스트 노트북",
            imageUrl = "https://example.com/laptop.jpg",
            manufacturer = "테스트",
            detailPage = "https://prod.danawa.com/info/?pcode=1&cate=112758",
            price = price,
            cpuManufacturer = "인텔",
            cpu = "Core Ultra",
            os = "윈도우11홈",
            screenSize = 14,
            resolution = "1920x1200",
            brightness = 300,
            refreshRate = 60,
            ramSize = 16,
            ramType = "LPDDR5X",
            isRamReplaceable = false,
            graphicsType = "Intel Graphics",
            tgp = 0,
            thunderboltCount = 1,
            usbCCount = 2,
            usbACount = 1,
            sdCard = null,
            isSupportsPdCharging = true,
            batteryCapacity = 60.0,
            storageCapacity = 512,
            storageSlotCount = 1,
            weight = 1.2,
            usage = listOf("사무/인강용"),
        )
    }
}
