package going9.laptopgg.web;

import going9.laptopgg.catalog.CatalogConflictException;
import going9.laptopgg.catalog.CatalogImage;
import going9.laptopgg.catalog.CatalogInput;
import going9.laptopgg.catalog.CatalogLaptop;
import going9.laptopgg.catalog.CatalogOffer;
import going9.laptopgg.catalog.CatalogService;
import going9.laptopgg.catalog.CatalogSource;
import going9.laptopgg.catalog.DisplayColor;
import going9.laptopgg.catalog.InputText;
import going9.laptopgg.catalog.LaptopQualityReport;
import going9.laptopgg.catalog.LaptopQualityService;
import going9.laptopgg.catalog.LaptopSpecService;
import going9.laptopgg.catalog.LaptopSpecsView;
import going9.laptopgg.recommendation.OfferStatus;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/api/admin/laptops")
public class AdminLaptopApiController {
    private final CatalogService catalog;
    private final LaptopSpecService specs;
    private final LaptopQualityService quality;

    public AdminLaptopApiController(CatalogService catalog, LaptopSpecService specs,
                                    LaptopQualityService quality) {
        this.catalog = catalog;
        this.specs = specs;
        this.quality = quality;
    }

    @GetMapping
    public List<CatalogLaptop> list(@RequestParam(defaultValue = "") String q) {
        InputText.requireNoControl(q, "검색어");
        return catalog.search(q);
    }

    @GetMapping("/quality")
    public LaptopQualityReport quality() {
        return quality.report();
    }

    @GetMapping("/{id}")
    public CatalogLaptop get(@PathVariable Long id) {
        return catalog.get(id);
    }

    @GetMapping("/{id}/specs")
    public LaptopSpecsView getSpecs(@PathVariable Long id) {
        return specs.get(id);
    }

    @PutMapping("/{id}/specs")
    public LaptopSpecsView updateSpecs(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return specs.update(id, body);
    }

    @PutMapping("/{id}/offer-status")
    public CatalogLaptop updateOfferStatus(@PathVariable Long id,
                                           @RequestBody OfferStatusRequest request) {
        if (request == null || request.status() == null || request.status().isBlank()) {
            throw new IllegalArgumentException("판매 상태를 입력해 주세요.");
        }
        OfferStatus status;
        try {
            status = OfferStatus.valueOf(request.status().trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("판매 상태는 AVAILABLE, SOLD_OUT, MISMATCH, HELD 중 하나여야 해요.");
        }
        return catalog.updateOfferStatus(id, status, request.note());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CatalogLaptop create(@RequestBody CatalogInput input) {
        return catalog.create(input);
    }

    @PutMapping("/{id}")
    public CatalogLaptop update(@PathVariable Long id, @RequestBody CatalogInput input) {
        return catalog.update(id, input);
    }

    @PatchMapping("/{id}/offer")
    public CatalogLaptop attachOffer(@PathVariable Long id, @RequestBody CatalogOffer offer) {
        return catalog.attachOffer(id, offer);
    }

    @PutMapping("/{id}/source")
    public CatalogLaptop setSource(@PathVariable Long id, @RequestBody CatalogSource source) {
        return catalog.setSource(id, source);
    }

    @PatchMapping("/{id}/image")
    public CatalogLaptop setImage(@PathVariable Long id, @RequestBody CatalogImage image) {
        return catalog.setImage(id, image == null ? null : image.imageUrl());
    }

    @PutMapping("/{id}/display-color")
    public CatalogLaptop displayColor(@PathVariable Long id, @RequestBody DisplayColor input) {
        return catalog.setDisplayColor(id, input);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void disable(@PathVariable Long id) {
        catalog.disable(id);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> invalid(IllegalArgumentException ex) {
        return message(ex.getMessage());
    }

    @ExceptionHandler(NoSuchElementException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Map<String, String> missing(NoSuchElementException ex) {
        return message(ex.getMessage());
    }

    @ExceptionHandler(CatalogConflictException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public Map<String, String> conflict() {
        return message("등록 정보가 다른 변경과 충돌했습니다.");
    }

    private static Map<String, String> message(String value) {
        Map<String, String> body = new LinkedHashMap<>();
        body.put("message", value);
        return body;
    }

    public record OfferStatusRequest(String status, String note) {
    }
}
