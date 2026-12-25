package going9.laptopgg.infrastructure.jpa.adapter.web

import going9.laptopgg.application.catalog.*
import going9.laptopgg.infrastructure.jpa.repository.web.LaptopOfferPriceHistoryRepository
import going9.laptopgg.infrastructure.jpa.repository.web.WebLaptopRepository
import going9.laptopgg.persistence.model.laptop.Laptop
import going9.laptopgg.persistence.model.web.LaptopOfferPriceHistory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant

@Service
@Transactional
internal class AdminLaptopCatalogJpaAdapter(
    private val laptops: WebLaptopRepository,
    private val projection: CatalogProjection,
    private val offerPrices: LaptopOfferPriceHistoryRepository,
) : AdminLaptopCatalog {
    @Transactional(readOnly = true)
    override fun search(query: String): List<CatalogLaptop> =
        laptops.findTop50ByNameContainingIgnoreCaseOrderByIdDesc(query.trim().take(255)).map { it.view() }

    @Transactional(readOnly = true)
    override fun searchActive(query: String): List<CatalogLaptop> =
        laptops.findTop50ByAffiliateActiveTrueAndAffiliateUrlIsNotNullAndNameContainingIgnoreCaseOrderByIdDesc(query.trim().take(255)).map { it.view() }

    @Transactional(readOnly = true)
    override fun get(id: Long): CatalogLaptop = existing(id).view()

    override fun create(input: CatalogInput): CatalogLaptop {
        val data = input.validated()
        val laptop = Laptop(name = data.name, imageUrl = PLACEHOLDER, detailPage = "/#affiliate-${java.util.UUID.randomUUID()}",
            price = null, cpuManufacturer = null, cpu = null, os = null, screenSize = null,
            resolution = null, brightness = null, refreshRate = null, ramSize = null, ramType = null,
            isRamReplaceable = null, graphicsType = null, tgp = null, thunderboltCount = null,
            usbCCount = null, usbACount = null, sdCard = null, isSupportsPdCharging = null,
            batteryCapacity = null, storageCapacity = null, storageSlotCount = null, weight = null)
        return persist(laptop, data)
    }

    override fun update(id: Long, input: CatalogInput): CatalogLaptop = persist(locked(id), input.validated())

    override fun attachOffer(id: Long, offer: CatalogOffer): CatalogLaptop {
        val laptop = locked(id)
        val data = CatalogInput(laptop.name, offer.affiliateUrl, offer.price,
            recommendationReason = offer.recommendationReason,
            sourceProductUrl = offer.sourceProductUrl ?: laptop.sourceProductUrl.takeIf { laptop.affiliateUrl == offer.affiliateUrl.trim() }).validated()
        return saveOffer(laptop, data)
    }

    override fun setSource(id: Long, source: CatalogSource): CatalogLaptop {
        val canonical = requireNotNull(canonicalSourceProductUrl(source.sourceProductUrl)) { "쿠팡 원본 상품 주소를 입력해 주세요." }
        return locked(id).apply { sourceProductUrl = canonical }.view()
    }

    override fun setImage(id: Long, imageUrl: String): CatalogLaptop {
        val clean = validatedCatalogImage(imageUrl)
        return locked(id).apply { this.imageUrl = clean }.view()
    }

    override fun setDisplayColor(id: Long, color: DisplayColor): CatalogLaptop {
        if (laptops.updateDisplayColor(id, color.validated()) != 1) throw NoSuchElementException("상품을 찾을 수 없습니다.")
        return existing(id).view()
    }

    override fun disable(id: Long) {
        val laptop = locked(id)
        require(laptop.affiliateUrl != null) { "제휴 링크가 연결된 상품만 노출을 중단할 수 있습니다." }
        laptop.affiliateActive = false
    }

    private fun persist(laptop: Laptop, data: CatalogInput): CatalogLaptop {
        with(laptop) {
            name = data.name
            imageUrl = data.imageUrl ?: PLACEHOLDER
            screenSize = data.screenSize
            os = data.os
            cpu = data.cpu
            ramSize = data.ramSize
            storageCapacity = data.storageCapacity
            weight = data.weight
            graphicsType = data.graphicsType
        }
        return saveOffer(laptop, data, priceConfirmed = false)
    }

    private fun saveOffer(laptop: Laptop, data: CatalogInput, priceConfirmed: Boolean = true): CatalogLaptop {
        val other = laptops.findFirstByAffiliateUrl(data.affiliateUrl)
        if (other != null && other.id != laptop.id) throw CatalogConflictException()
        val offerChanged = laptop.price != data.price || laptop.affiliateUrl != data.affiliateUrl
        laptop.price = data.price
        if (priceConfirmed || offerChanged) laptop.priceCheckedAt = Instant.now()
        laptop.sourceProductUrl = data.sourceProductUrl
        laptop.affiliateUrl = data.affiliateUrl
        laptop.affiliateActive = true
        laptop.recommendationReason = data.recommendationReason
        val saved = try {
            laptops.saveAndFlush(laptop)
        } catch (ex: org.springframework.dao.DataIntegrityViolationException) {
            if (generateSequence<Throwable>(ex) { it.cause }.any {
                it is org.hibernate.exception.ConstraintViolationException && it.constraintName == "uq_laptop_affiliate_url"
            }) throw CatalogConflictException()
            throw ex
        }
        if (laptop.detailPage.startsWith("/#affiliate-")) saved.detailPage = "/laptops/${saved.id}"
        if (offerChanged) offerPrices.save(LaptopOfferPriceHistory(saved, data.affiliateUrl, data.price, saved.priceCheckedAt))
        projection.refresh(checkNotNull(saved.id))
        return saved.view()
    }

    private fun locked(id: Long): Laptop = laptops.findForCatalogUpdate(id) ?: throw NoSuchElementException("상품을 찾을 수 없습니다.")
    private fun existing(id: Long): Laptop = laptops.findById(id).orElseThrow { NoSuchElementException("상품을 찾을 수 없습니다.") }
    private fun Laptop.view() = CatalogLaptop(checkNotNull(id), name, affiliateUrl, price, imageUrl.takeUnless { it == PLACEHOLDER },
        cpu, ramSize, storageCapacity, weight, graphicsType, recommendationReason, affiliateActive, screenSize, os, displayColor(), sourceProductUrl)

    companion object { private const val PLACEHOLDER = "/image-placeholder.svg" }
}

internal fun Laptop.displayColor() = DisplayColor(colorGamut, gamutSourceUrl, deltaE, deltaEQualifier, deltaEMethod, accuracySourceUrl, colorEvidenceNote)
