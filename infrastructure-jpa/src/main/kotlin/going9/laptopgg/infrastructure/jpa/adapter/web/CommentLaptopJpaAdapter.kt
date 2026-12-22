package going9.laptopgg.infrastructure.jpa.adapter.web

import going9.laptopgg.application.comment.port.CommentLaptopPort
import going9.laptopgg.infrastructure.jpa.repository.web.WebLaptopRepository
import org.springframework.stereotype.Component
import org.springframework.beans.factory.annotation.Value

@Component
internal class CommentLaptopJpaAdapter(
    private val laptopRepository: WebLaptopRepository,
    @Value("\${LAPTOPGG_AFFILIATE_ONLY:true}") private val affiliateOnly: Boolean = false,
) : CommentLaptopPort {
    override fun existsById(laptopId: Long): Boolean {
        return if (affiliateOnly) laptopRepository.existsByIdAndAffiliateActiveTrueAndAffiliateUrlIsNotNull(laptopId)
        else laptopRepository.existsById(laptopId)
    }
}
