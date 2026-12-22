package going9.laptopgg.persistence.model.web

import jakarta.persistence.*
import java.time.LocalDate

@Entity
@Table(name = "instagram_collection")
class InstagramCollection(@Id @Column(length = 64) val slug: String,
    @Column(nullable = false, length = 120) var title: String,
    @Column(nullable = false, length = 64) var postCode: String,
    @Column(nullable = false) var postedOn: LocalDate,
    @Column(nullable = false) var productIds: String)
