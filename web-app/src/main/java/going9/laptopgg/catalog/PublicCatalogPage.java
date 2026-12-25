package going9.laptopgg.catalog;

import java.util.List;

public record PublicCatalogPage(List<PublicCatalogCard> rows, long total, int pages) {
    public List<PublicCatalogCard> getRows() {
        return rows;
    }

    public long getTotal() {
        return total;
    }

    public int getPages() {
        return pages;
    }
}
