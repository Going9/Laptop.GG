package going9.laptopgg.catalog;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InstagramCollectionRepository extends JpaRepository<InstagramCollection, String> {
    List<InstagramCollection> findAllByOrderByPostedOnDescSlugAsc();
}
