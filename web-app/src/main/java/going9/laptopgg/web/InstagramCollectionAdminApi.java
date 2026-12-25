package going9.laptopgg.web;

import going9.laptopgg.catalog.InstagramCollections;
import going9.laptopgg.catalog.InstagramPost;
import going9.laptopgg.catalog.InstagramPostInput;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Under the existing bearer-only catalog administration boundary.
@RestController
@RequestMapping("/api/admin/laptops/collections/instagram")
public class InstagramCollectionAdminApi {
    private final InstagramCollections collections;

    public InstagramCollectionAdminApi(InstagramCollections collections) {
        this.collections = collections;
    }

    @GetMapping
    public List<InstagramPost> list() {
        return collections.all();
    }

    @PutMapping("/{slug}")
    public InstagramPost save(@PathVariable String slug, @RequestBody InstagramPostInput post) {
        return collections.save(slug, post);
    }

    @DeleteMapping("/{slug}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@PathVariable String slug) {
        collections.remove(slug);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> invalid(IllegalArgumentException ex) {
        Map<String, String> body = new LinkedHashMap<>();
        body.put("message", ex.getMessage());
        return body;
    }
}
