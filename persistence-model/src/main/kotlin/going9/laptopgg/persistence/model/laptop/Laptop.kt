package going9.laptopgg.persistence.model.laptop

import jakarta.persistence.*
import java.time.LocalDateTime
import java.time.Instant

@Entity
class Laptop(
    var name: String,
    var imageUrl: String,
    var detailPage: String,
    var productCode: String? = null,
    var price: Int?,
    var cpuManufacturer: String?,
    var cpu: String?,
    var os: String?,
    var screenSize: Int?,  // 화면 크기 (인치)
    var resolution: String?, // 해상도
    var brightness: Int?,    // 밝기 (니트)
    var refreshRate: Int?,   // 주사율 (Hz)
    var ramSize: Int?,        // 램 용량 (GB)
    var ramType: String?,     // 램 타입 (예: DDR4)
    var isRamReplaceable: Boolean?,    // 램 교체 가능 여부
    var graphicsType: String?,       // 그래픽 칩셋
    var tgp: Int?,                  // TGP (W) (외장 그래픽에만 적용)
    var thunderboltCount: Int?,     // 썬더볼트 포트 개수
    var usbCCount: Int?,            // USB-C 포트 개수
    var usbACount: Int?,            // USB-A 포트 개수
    var sdCard: String?,
    var isSupportsPdCharging: Boolean?, // USB PD 충전 지원 여부
    var batteryCapacity: Double?,      // 배터리 용량 (Wh)
    var storageCapacity: Int?,       // 저장 장치 용량 (GB)
    var storageSlotCount: Int?,     // 저장 장치 슬롯 수
    var weight: Double?,             // 무게 (kg)
    var lastDetailedCrawledAt: LocalDateTime? = null,
    @Column(nullable = false)
    var priceCheckedAt: Instant = Instant.now(),

    @OneToMany(mappedBy = "laptop", cascade = [CascadeType.ALL], orphanRemoval = true)
    var laptopUsage: MutableList<LaptopUsage> = mutableListOf(),

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,
    @Column(length = 2048)
    var affiliateUrl: String? = null,
    @Column(nullable = false)
    var affiliateActive: Boolean = false,
    @Column(length = 1000)
    var recommendationReason: String? = null,
    // Only the dedicated display metadata update writes these columns.
    @Column(length = 255, insertable = false, updatable = false)
    val colorGamut: String? = null,
    @Column(length = 2048, insertable = false, updatable = false)
    val gamutSourceUrl: String? = null,
    @Column(name = "delta_e", precision = 7, scale = 4, insertable = false, updatable = false)
    val deltaE: java.math.BigDecimal? = null,
    @Column(name = "delta_e_qualifier", length = 2, insertable = false, updatable = false)
    val deltaEQualifier: String? = null,
    @Column(name = "delta_e_method", length = 255, insertable = false, updatable = false)
    val deltaEMethod: String? = null,
    @Column(length = 2048, insertable = false, updatable = false)
    val accuracySourceUrl: String? = null,
    @Column(length = 1000, insertable = false, updatable = false)
    val colorEvidenceNote: String? = null,
    @Column(length = 2048)
    var sourceProductUrl: String? = null,
)
