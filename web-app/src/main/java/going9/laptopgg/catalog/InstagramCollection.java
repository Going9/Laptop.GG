package going9.laptopgg.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;

@Entity
@Table(name = "instagram_collection")
public class InstagramCollection {
    @Id
    @Column(length = 64)
    private String slug;

    @Column(nullable = false, length = 120)
    private String title;

    @Column(name = "post_code", nullable = false, length = 64)
    private String postCode;

    @Column(name = "posted_on", nullable = false)
    private LocalDate postedOn;

    @Column(name = "product_ids", nullable = false)
    private String productIds;

    protected InstagramCollection() {
    }

    public InstagramCollection(String slug, String title, String postCode, LocalDate postedOn, String productIds) {
        this.slug = slug;
        this.title = title;
        this.postCode = postCode;
        this.postedOn = postedOn;
        this.productIds = productIds;
    }

    public String getSlug() {
        return slug;
    }

    public String getTitle() {
        return title;
    }

    public String getPostCode() {
        return postCode;
    }

    public LocalDate getPostedOn() {
        return postedOn;
    }

    public String getProductIds() {
        return productIds;
    }
}
