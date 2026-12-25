package going9.laptopgg.web;

import going9.laptopgg.catalog.InstagramCollections;
import going9.laptopgg.catalog.InstagramPost;
import going9.laptopgg.catalog.PublicCatalog;
import going9.laptopgg.catalog.PublicCatalogCard;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@PageController
public class InstagramCollectionController {
    private final InstagramCollections collections;
    private final PublicCatalog catalog;

    public InstagramCollectionController(InstagramCollections collections, PublicCatalog catalog) {
        this.collections = collections;
        this.catalog = catalog;
    }

    @GetMapping("/instagram")
    public String index(Model model) {
        List<InstagramPost> posts = collections.all();
        Set<Long> ids = new LinkedHashSet<>();
        for (InstagramPost post : posts) {
            ids.addAll(post.post().productIds());
        }
        Map<Long, PublicCatalogCard> cards = new HashMap<>();
        for (PublicCatalogCard card : catalog.publishedByIds(ids)) {
            cards.put(card.id(), card);
        }
        List<InstagramSection> sections = new ArrayList<>();
        for (InstagramPost post : posts) {
            List<PublicCatalogCard> sectionCards = post.post().productIds().stream()
                    .map(cards::get)
                    .toList();
            sections.add(new InstagramSection(
                    post.slug(),
                    post.post().title(),
                    post.post().postedOn(),
                    "https://www.instagram.com/it.mung/p/" + post.post().postCode() + "/",
                    sectionCards));
        }
        model.addAttribute("sections", sections);
        model.addAttribute("seo", new CatalogSeo(
                "인스타에서 본 노트북 | LaptopGG",
                "잇뭉 인스타그램에 소개한 노트북을 게시물 순서대로 찾아보세요.",
                CatalogSeo.SITE_ORIGIN + "/instagram"));
        return "instagram";
    }
}
