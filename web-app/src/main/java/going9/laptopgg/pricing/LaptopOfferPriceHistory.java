package going9.laptopgg.pricing;

import going9.laptopgg.catalog.Laptop;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "laptop_offer_price_history")
public class LaptopOfferPriceHistory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "laptop_id", nullable = false)
    private Laptop laptop;

    @Column(name = "affiliate_url", nullable = false, length = 2048)
    private String affiliateUrl;

    @Column(nullable = false)
    private int price;

    @Column(name = "captured_at", nullable = false)
    private Instant capturedAt;

    protected LaptopOfferPriceHistory() {
    }

    public LaptopOfferPriceHistory(Laptop laptop, String affiliateUrl, int price, Instant capturedAt) {
        this.laptop = laptop;
        this.affiliateUrl = affiliateUrl;
        this.price = price;
        this.capturedAt = capturedAt;
    }

    public Long getId() {
        return id;
    }

    public Laptop getLaptop() {
        return laptop;
    }

    public String getAffiliateUrl() {
        return affiliateUrl;
    }

    public int getPrice() {
        return price;
    }

    public Instant getCapturedAt() {
        return capturedAt;
    }
}
