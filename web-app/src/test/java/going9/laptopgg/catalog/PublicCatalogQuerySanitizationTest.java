package going9.laptopgg.catalog;

import going9.laptopgg.pricing.LaptopOfferPriceHistoryRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PublicCatalogQuerySanitizationTest {
    @Test
    void publicDirectoryAndCheckSearchesNeverPassControlCharactersToRepository() {
        LaptopRepository repository = mock(LaptopRepository.class);
        when(repository.searchPublishedCardPageNewest(anyString(), any(Pageable.class)))
                .thenReturn(Page.empty());
        PublicCatalog catalog = new PublicCatalog(repository);
        String dirty = " a\u0000b\u0007c\t" + "x".repeat(150);

        catalog.directoryPage(0, 24, dirty, "newest");
        catalog.searchPublished(dirty);

        ArgumentCaptor<String> queries = ArgumentCaptor.forClass(String.class);
        verify(repository, org.mockito.Mockito.times(2))
                .searchPublishedCardPageNewest(queries.capture(), any(Pageable.class));
        assertThat(queries.getAllValues()).allSatisfy(query -> {
            assertThat(query).startsWith("abc").hasSizeLessThanOrEqualTo(100);
            assertThat(query.chars().anyMatch(Character::isISOControl)).isFalse();
        });
    }

    @Test
    void adminSearchAlsoSanitizesBeforeRepository() {
        LaptopRepository repository = mock(LaptopRepository.class);
        when(repository.findTop50ByNameContainingIgnoreCaseOrderByIdDesc(anyString()))
                .thenReturn(List.of());
        when(repository.findTop50ByAffiliateActiveTrueAndAffiliateUrlIsNotNullAndNameContainingIgnoreCaseOrderByIdDesc(anyString()))
                .thenReturn(List.of());
        CatalogService service = new CatalogService(
                repository,
                mock(LaptopOfferPriceHistoryRepository.class),
                Clock.fixed(Instant.parse("2026-12-25T00:00:00Z"), ZoneOffset.UTC));

        service.search("a\u0000b");
        service.searchActive(" a\u0007b ");

        ArgumentCaptor<String> queries = ArgumentCaptor.forClass(String.class);
        verify(repository).findTop50ByNameContainingIgnoreCaseOrderByIdDesc(queries.capture());
        verify(repository).findTop50ByAffiliateActiveTrueAndAffiliateUrlIsNotNullAndNameContainingIgnoreCaseOrderByIdDesc(
                queries.capture());
        assertThat(queries.getAllValues()).containsExactly("ab", "ab");
    }
}
