package going9.laptopgg.web;

import going9.laptopgg.catalog.LaptopDetail;
import going9.laptopgg.catalog.LaptopDetailService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/laptops")
public class LaptopController {
    private final LaptopDetailService detailService;

    public LaptopController(LaptopDetailService detailService) {
        this.detailService = detailService;
    }

    @GetMapping
    public LaptopDetail getLaptopDetail(@RequestParam Long id) {
        return detailService.get(id);
    }
}
