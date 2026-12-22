package going9.laptopgg.infrastructure.jpa.repository.web

import going9.laptopgg.persistence.model.web.InstagramCollection
import org.springframework.data.jpa.repository.JpaRepository

interface InstagramCollectionRepository : JpaRepository<InstagramCollection, String> {
    fun findAllByOrderByPostedOnDescSlugAsc(): List<InstagramCollection>
}
