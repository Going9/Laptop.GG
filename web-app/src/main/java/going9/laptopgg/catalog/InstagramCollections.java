package going9.laptopgg.catalog;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@Service
@Transactional
public class InstagramCollections {
    private final InstagramCollectionRepository repository;
    private final PublicCatalog catalog;

    public InstagramCollections(InstagramCollectionRepository repository, PublicCatalog catalog) {
        this.repository = repository;
        this.catalog = catalog;
    }

    @Transactional(readOnly = true)
    public List<InstagramPost> all() {
        return repository.findAllByOrderByPostedOnDescSlugAsc().stream().map(InstagramCollections::toPost).toList();
    }

    public InstagramPost save(String slug, InstagramPostInput post) {
        post.check(slug);
        if (catalog.publishedByIds(post.productIds()).size() != post.productIds().size()) {
            throw new IllegalArgumentException("공개 중인 노트북만 등록할 수 있습니다.");
        }
        InstagramCollection saved = repository.save(new InstagramCollection(
                slug,
                post.title().trim(),
                post.postCode(),
                post.postedOn(),
                String.join(",", post.productIds().stream().map(String::valueOf).toList())));
        return toPost(saved);
    }

    public void remove(String slug) {
        repository.deleteById(slug);
    }

    private static InstagramPost toPost(InstagramCollection entity) {
        List<Long> productIds = new ArrayList<>();
        if (entity.getProductIds() != null && !entity.getProductIds().isEmpty()) {
            Arrays.stream(entity.getProductIds().split(","))
                    .map(Long::parseLong)
                    .forEach(productIds::add);
        }
        return new InstagramPost(entity.getSlug(), new InstagramPostInput(
                entity.getTitle(),
                entity.getPostCode(),
                entity.getPostedOn(),
                productIds));
    }
}
