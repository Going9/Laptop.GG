package going9.laptopgg.catalog;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class InputTextTest {
    @Test
    void removesAllControlCharactersAndTrims() {
        assertThat(InputText.sanitize(" a\u0000b\u0007c\t ", 100)).isEqualTo("abc");
        assertThat(InputText.sanitize("a\nb\rc", 100)).isEqualTo("abc");
        assertThat(InputText.sanitize(null, 100)).isNull();
        assertThat(InputText.sanitize("  ", 100)).isEmpty();
    }

    @Test
    void limitsLengthWithoutSplittingSurrogatePairs() {
        assertThat(InputText.sanitize("a".repeat(150), 100)).hasSize(100);
        assertThat(InputText.sanitize("가".repeat(150), 100)).hasSize(100);
        String emoji = "😀".repeat(60);
        String limited = InputText.sanitize(emoji, 5);
        assertThat(limited).hasSizeLessThanOrEqualTo(5).isEqualTo("😀😀");
    }
}
