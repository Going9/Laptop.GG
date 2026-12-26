package going9.laptopgg.web;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CatalogSearchTest {

    @Test
    void matchesAllWhitespaceTokensIgnoringOrderCaseSpacesAndHyphens() {
        assertThat(CatalogSearch.matches("LG전자 2025 그램 프로16 16Z90TR", "LG 그램 16")).isTrue();
        assertThat(CatalogSearch.matches("LG전자 2025 그램 프로16 16Z90TR", "16 그램 LG")).isTrue();
        assertThat(CatalogSearch.matches("LG전자 2025 그램 프로16 16Z90TR", "lg-그램 16")).isTrue();
        assertThat(CatalogSearch.matches("LG-그램 16", "lg그램16")).isTrue();
        assertThat(CatalogSearch.matches("LG전자 2025 그램 프로16 16Z90TR", "LG 그램 15")).isFalse();
        assertThat(CatalogSearch.matches("삼성전자 갤럭시북6 울트라", "갤럭시 북")).isTrue();
        assertThat(CatalogSearch.matches("HP 오멘 16-am0123TX", "오멘 hp")).isTrue();
        assertThat(CatalogSearch.matches("APPLE 맥북에어15 M5", "맥북 에어")).isTrue();
        assertThat(CatalogSearch.matches("Apple 맥북 에어 13 M5", "맥북에어")).isTrue();
    }

    @Test
    void treatsListedEnglishAndKoreanNamesAsTheSameWord() {
        assertThat(CatalogSearch.matches("레노버 아이디어패드 Slim3 15IPH11", "슬림 3")).isTrue();
        assertThat(CatalogSearch.matches("레노버 아이디어패드 슬림 3 15AHP10", "Slim3")).isTrue();
        assertThat(CatalogSearch.matches("LG전자 2025 그램 프로16", "gram")).isTrue();
        assertThat(CatalogSearch.matches("LG gram 16", "그램")).isTrue();
        assertThat(CatalogSearch.matches("삼성전자 갤럭시북6", "galaxy")).isTrue();
        assertThat(CatalogSearch.matches("Samsung Galaxy Book 4", "갤럭시")).isTrue();
        assertThat(CatalogSearch.matches("APPLE 맥북에어15", "macbook")).isTrue();
        assertThat(CatalogSearch.matches("Apple MacBook Air 13", "맥북")).isTrue();
        assertThat(CatalogSearch.matches("HP 오멘 16", "omen")).isTrue();
        assertThat(CatalogSearch.matches("HP Omen 16", "오멘")).isTrue();
        assertThat(CatalogSearch.matches("HP 옴니북 7", "OmniBook")).isTrue();
        assertThat(CatalogSearch.matches("HP OmniBook 5", "옴니북")).isTrue();
        assertThat(CatalogSearch.matches("ASUS 비보북 S 14", "VivoBook")).isTrue();
        assertThat(CatalogSearch.matches("ASUS VivoBook S 14", "비보북")).isTrue();
        assertThat(CatalogSearch.matches("레노버 아이디어패드 Slim5", "IdeaPad")).isTrue();
        assertThat(CatalogSearch.matches("레노버 IdeaPad Slim 5", "아이디어패드")).isTrue();
        assertThat(CatalogSearch.matches("레노버 씽크패드 X1", "ThinkPad")).isTrue();
        assertThat(CatalogSearch.matches("레노버 ThinkPad X1", "씽크패드")).isTrue();
    }
}
