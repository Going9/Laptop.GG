package going9.laptopgg.catalog;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.regex.Pattern;

public record InstagramPostInput(
        @JsonProperty(required = true) @JsonSetter(nulls = Nulls.FAIL) String title,
        @JsonProperty(required = true) @JsonSetter(nulls = Nulls.FAIL) String postCode,
        @JsonProperty(required = true) @JsonSetter(nulls = Nulls.FAIL) LocalDate postedOn,
        @JsonProperty(required = true) @JsonSetter(nulls = Nulls.FAIL) List<Long> productIds
) {
    private static final Pattern SLUG = Pattern.compile("[a-z0-9]+(?:-[a-z0-9]+)*");
    private static final Pattern POST_CODE = Pattern.compile("[A-Za-z0-9_-]{4,64}");

    public void check(String slug) {
        InputText.requireNoControl(slug, "주소");
        InputText.requireNoControl(title, "게시물 제목");
        InputText.requireNoControl(postCode, "인스타그램 코드");
        require(slug != null && SLUG.matcher(slug).matches() && slug.length() <= 64,
                "영문 소문자, 숫자, 하이픈으로 주소를 입력하세요.");
        require(title != null && !title.isBlank() && title.length() <= 120
                        && postCode != null && POST_CODE.matcher(postCode).matches(),
                "게시물 제목 또는 인스타그램 코드가 올바르지 않습니다.");
        require(productIds != null && productIds.size() >= 1 && productIds.size() <= 12
                        && productIds.stream().allMatch(id -> id != null && id > 0)
                        && new HashSet<>(productIds).size() == productIds.size(),
                "공개 상품 ID 1~12개를 중복 없이 입력하세요.");
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalArgumentException(message);
        }
    }
}
