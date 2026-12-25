package going9.laptopgg.web.controller

import going9.laptopgg.application.catalog.DisplayColor
import going9.laptopgg.application.comment.CommentResult
import going9.laptopgg.application.laptop.GetLaptopDetailPageUseCase
import going9.laptopgg.application.laptop.LaptopDetailPageResult
import going9.laptopgg.application.laptop.LaptopDetailResult
import java.math.BigDecimal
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
        )
        Mockito.`when`(getLaptopDetailPageUseCase.get(12L))
            .thenReturn(LaptopDetailPageResult(result, emptyList()))
        val html = mockMvc.perform(get("/laptops/12")).andExpect(status().isOk)
            .andReturn().response.contentAsString

        assertThat(html).contains("https://link.coupang.com/a/test123", "쿠팡에서 보기", "일정액의 수수료",
            "sponsored noopener noreferrer", "2026-12-22")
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

    @Test
    fun `graphics power label distinguishes unknown integrated and discrete tgp`() {
        val cases = listOf<Pair<Long, Int?>>(14L to null, 15L to 0, 16L to 140)
        cases.forEach { (id, tgp) ->
            Mockito.`when`(getLaptopDetailPageUseCase.get(id))
                .thenReturn(LaptopDetailPageResult(laptopDetailResult(id = id, tgp = tgp), emptyList()))
        }

        val expected = listOf(
            14L to "확인 불가",
            15L to "내장 그래픽",
            16L to "140W",
        )
        expected.forEach { (id, label) ->
            val html = mockMvc.perform(get("/laptops/$id")).andExpect(status().isOk)
                .andReturn().response.contentAsString

            val pattern = Regex("""<span class="spec-term">그래픽 전력 정보</span>\s*<span class="spec-desc">${Regex.escape(label)}</span>""")
            assertThat(pattern.containsMatchIn(html)).isTrue()
        }
    }

    @Test
    fun `detail page shows color gamut without accuracy evidence notes or sources`() {
        val result = laptopDetailResult(id = 17L).copy(
            displayColor = DisplayColor(
                colorGamut = "DCI-P3 100%",
                gamutSourceUrl = "https://example.com/spec",
                deltaE = BigDecimal("1"),
                deltaEQualifier = "EQ",
                deltaEMethod = "리뷰 매체 실측",
                accuracySourceUrl = "https://example.com/report",
                evidenceNote = "패널 대조 메모",
            ),
        )
        Mockito.`when`(getLaptopDetailPageUseCase.get(17L))
            .thenReturn(LaptopDetailPageResult(result, emptyList()))
        val html = mockMvc.perform(get("/laptops/17")).andExpect(status().isOk)
            .andReturn().response.contentAsString

        assertThat(html).contains("DCI-P3 100%", "프로세서 · 인텔", "60Wh")
            .doesNotContain("패널 대조 메모", "https://example.com/spec", "색 사양 근거", "색 정확도", "미확인", "프로세서 제조사", "ΔE", "리뷰 매체 실측", "https://example.com/report")
    }

    private fun laptopDetailResult(id: Long, price: Int? = 1_490_000, tgp: Int? = 0): LaptopDetailResult {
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
            tgp = tgp,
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
