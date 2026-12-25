package going9.laptopgg.persistence.model.web

import going9.laptopgg.persistence.model.laptop.Laptop
import jakarta.persistence.*
import java.time.Instant

@Entity
@Table(name = "laptop_offer_price_history")
class LaptopOfferPriceHistory(
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "laptop_id", nullable = false)
    val laptop: Laptop,

    @Column(nullable = false, length = 2048)
    val affiliateUrl: String,

    @Column(nullable = false)
    val price: Int,

    @Column(nullable = false)
    val capturedAt: Instant,

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,
)
