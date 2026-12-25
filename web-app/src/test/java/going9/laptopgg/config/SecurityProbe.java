package going9.laptopgg.config;

import org.springframework.boot.test.context.TestComponent;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@TestComponent
@RestController
class SecurityProbe {
    @GetMapping({
            "/admin/laptops/security-probe",
            "/admin/quality-security-probe",
            "/admin/demand-security-probe",
            "/admin/ai-usage-security-probe"
    })
    String getForm() {
        return "ok";
    }

    @PostMapping({"/admin/laptops/security-probe", "/admin/quality-security-probe",
            "/api/admin/laptops/security-probe", "/public-security-probe"})
    String write() {
        return "ok";
    }
}
