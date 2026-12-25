package going9.laptopgg.catalog;

public class CatalogConflictException extends IllegalArgumentException {
    public CatalogConflictException() {
        super("이미 다른 상품에 등록된 파트너스 링크입니다.");
    }
}
