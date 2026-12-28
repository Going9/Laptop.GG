package going9.laptopgg.question;

import going9.laptopgg.catalog.PublicCatalog;
import going9.laptopgg.catalog.PublicCatalogCard;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class QuestionProductsTest {
    QuestionReply reply(long id, boolean curator, String content) {
        var result = new QuestionReply(null, curator, content, Instant.EPOCH);
        ReflectionTestUtils.setField(result, "id", id);
        return result;
    }

    PublicCatalogCard card(long id) {
        return new PublicCatalogCard(id, "노트북 " + id, null, 1000000, null, 16, 512, Instant.EPOCH);
    }

    @Test
    void extractsOnlyCuratorLocalLinksPreservingOrderWithOnePublicBatch() {
        PublicCatalog catalog = mock(PublicCatalog.class);
        when(catalog.publishedByIds(any())).thenReturn(List.of(card(6), card(4), card(3), card(2), card(5)));
        var result = new QuestionProducts(catalog, org.mockito.Mockito.mock(going9.laptopgg.advice.AdviceService.class)).publicReplies(List.of(
                reply(1, true, "답변\nhttps://laptopgg.com/laptops/3?from=reply\n/laptops/2?a=1&b=2\n/laptops/3\n/laptops/99\n/laptops/4\n/laptops/5\n/laptops/6"),
                reply(2, false, "https://laptopgg.com/laptops/2"),
                reply(3, true, "https://evil.test/laptops/2 https://laptopgg.com.evil.test/laptops/3 https://laptopgg.com/laptops/4/evil")));
        assertThat(result.getFirst().products()).extracting(PublicCatalogCard::id).containsExactly(3L, 2L, 4L, 5L);
        assertThat(result.getFirst().content()).isEqualTo("답변");
        assertThat(result.get(1).products()).isEmpty();
        assertThat(result.get(1).content()).isEqualTo("https://laptopgg.com/laptops/2");
        assertThat(result.get(2).products()).isEmpty();
        assertThat(result.get(2).content()).contains("evil.test", "/4/evil");
        verify(catalog).publishedByIds(new LinkedHashSet<>(List.of(3L, 2L, 99L, 4L, 5L, 6L)));
        verifyNoMoreInteractions(catalog);
    }

    @Test
    void keepsKoreanAndPunctuationSuffixesAndRejectsForeignOrEmbeddedPaths() {
        PublicCatalog catalog = mock(PublicCatalog.class);
        when(catalog.publishedByIds(any())).thenReturn(List.of(card(9032)));
        String body = "https://laptopgg.com/laptops/9032로 추천해요, /laptops/9032.\n"
                + "/laptops/9032?from=reply#pick /laptops/9032#pick\n"
                + "https://elsewhere.test/laptops/9032 한글/laptops/9032 x/laptops/9032 "
                + "//laptops/9032 :/laptops/9032 ./laptops/9032 /laptops/9032/extra "
                + "/laptops/999999999999999999999999999";
        var result = new QuestionProducts(catalog, org.mockito.Mockito.mock(going9.laptopgg.advice.AdviceService.class)).publicReplies(List.of(reply(1, true, body))).getFirst();
        assertThat(result.content()).startsWith("로 추천해요, .\n")
                .contains("https://elsewhere.test/laptops/9032", "한글/laptops/9032", "x/laptops/9032",
                        "//laptops/9032", ":/laptops/9032", "./laptops/9032", "/laptops/9032/extra",
                        "/laptops/999999999999999999999999999")
                .doesNotContain("?from=reply", "#pick");
        assertThat(result.products()).extracting(PublicCatalogCard::id).containsExactly(9032L);
        verify(catalog).publishedByIds(new LinkedHashSet<>(List.of(9032L)));
        verifyNoMoreInteractions(catalog);
    }
}
