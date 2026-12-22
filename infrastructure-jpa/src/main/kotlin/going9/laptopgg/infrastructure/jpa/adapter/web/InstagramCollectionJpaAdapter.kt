package going9.laptopgg.infrastructure.jpa.adapter.web

import going9.laptopgg.application.catalog.*
import going9.laptopgg.infrastructure.jpa.repository.web.InstagramCollectionRepository
import going9.laptopgg.persistence.model.web.InstagramCollection
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

@Component
@Transactional
internal class InstagramCollectionJpaAdapter(private val repository: InstagramCollectionRepository, private val catalog: PublicCatalog) : InstagramCollections {
    private fun InstagramCollection.post() = InstagramPost(slug, InstagramPostInput(title, postCode, postedOn, productIds.split(",").map(String::toLong)))
    @Transactional(readOnly = true)
    override fun all() = repository.findAllByOrderByPostedOnDescSlugAsc().map { it.post() }

    override fun save(slug: String, post: InstagramPostInput): InstagramPost {
        post.check(slug)
        require(catalog.publishedByIds(post.productIds).size == post.productIds.size) { "공개 중인 노트북만 등록할 수 있습니다." }
        return repository.save(InstagramCollection(slug, post.title.trim(), post.postCode, post.postedOn, post.productIds.joinToString(","))).post()
    }

    override fun remove(slug: String) = repository.deleteById(slug)
}
