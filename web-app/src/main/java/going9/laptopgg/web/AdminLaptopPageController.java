package going9.laptopgg.web;

import going9.laptopgg.catalog.CatalogConflictException;
import going9.laptopgg.catalog.CatalogInput;
import going9.laptopgg.catalog.CatalogLaptop;
import going9.laptopgg.catalog.CatalogService;
import going9.laptopgg.catalog.DisplayColor;
import going9.laptopgg.catalog.InputText;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.NoSuchElementException;

@PageController
@RequestMapping("/admin/laptops")
public class AdminLaptopPageController {
    private final CatalogService catalog;

    public AdminLaptopPageController(CatalogService catalog) {
        this.catalog = catalog;
    }

    @ModelAttribute("adminSection")
    public String adminSection() {
        return "laptops";
    }

    @ModelAttribute("noindex")
    public boolean noindex() {
        return true;
    }

    @GetMapping
    public String list(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "active") String scope,
            Model model) {
        String query = InputText.sanitize(q, 255);
        model.addAttribute("q", query);
        model.addAttribute("scope", scope);
        model.addAttribute("rows", "all".equals(scope) ? catalog.search(query) : catalog.searchActive(query));
        return "admin/laptops";
    }

    @GetMapping("/new")
    public String newLaptop(Model model) {
        model.addAttribute("form", new AdminLaptopForm());
        return editor(null, model);
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, Model model) {
        model.addAttribute("row", catalog.get(id));
        return "admin/laptop-detail";
    }

    @GetMapping("/{id}/edit")
    public String edit(@PathVariable Long id, Model model) {
        model.addAttribute("form", AdminLaptopForm.from(catalog.get(id)));
        return editor(id, model);
    }

    @PostMapping({"", "/{id}"})
    public String save(
            @PathVariable(value = "id", required = false) Long id,
            @ModelAttribute("form") AdminLaptopForm form,
            BindingResult errors,
            Model model,
            HttpServletResponse response,
            RedirectAttributes flash) {
        int failureStatus = HttpServletResponse.SC_BAD_REQUEST;
        if (!errors.hasErrors()) {
            try {
                CatalogInput input = form.input();
                CatalogLaptop saved = id == null ? catalog.create(input) : catalog.update(id, input);
                flash.addFlashAttribute("notice", "상품을 저장했습니다.");
                return "redirect:/admin/laptops/" + saved.id() + "/edit";
            } catch (CatalogConflictException ex) {
                failureStatus = HttpServletResponse.SC_CONFLICT;
                errors.reject("conflictProduct", "이미 등록된 상품인지 확인해 주세요.");
            } catch (IllegalArgumentException ex) {
                errors.reject("invalidProduct", ex.getMessage() != null ? ex.getMessage() : "입력값을 확인해 주세요.");
            }
        }
        response.setStatus(failureStatus);
        return editor(id, model);
    }

    @GetMapping("/{id}/display-color")
    public String editColor(@PathVariable Long id, Model model) {
        CatalogLaptop row = catalog.get(id);
        model.addAttribute("row", row);
        model.addAttribute("color", row.displayColor());
        return "admin/display-color";
    }

    @PostMapping("/{id}/display-color")
    public String saveColor(
            @PathVariable Long id,
            @ModelAttribute("color") DisplayColor color,
            BindingResult errors,
            Model model,
            HttpServletResponse response,
            RedirectAttributes flash) {
        if (!errors.hasErrors()) {
            try {
                catalog.setDisplayColor(id, color);
                flash.addFlashAttribute("notice", "화면 색 사양을 저장했습니다.");
                return "redirect:/admin/laptops/" + id;
            } catch (IllegalArgumentException ex) {
                errors.reject("invalidColor", ex.getMessage() != null ? ex.getMessage() : "입력값을 확인해 주세요.");
            }
        }
        response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        model.addAttribute("row", catalog.get(id));
        return "admin/display-color";
    }

    @PostMapping("/{id}/disable")
    public String disable(@PathVariable Long id, RedirectAttributes flash) {
        catalog.disable(id);
        flash.addFlashAttribute("notice", "추천 노출을 중단했습니다.");
        return "redirect:/admin/laptops";
    }

    @ExceptionHandler(NoSuchElementException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public String notFound(Model model) {
        model.addAttribute("statusCode", 404);
        model.addAttribute("errorTitle", "상품을 찾을 수 없어요.");
        model.addAttribute("errorMessage", "목록에서 상품을 다시 선택해 주세요.");
        return "error/application-error";
    }

    private String editor(Long id, Model model) {
        model.addAttribute("laptopId", id);
        model.addAttribute("submitPath", id == null ? "/admin/laptops" : "/admin/laptops/" + id);
        return "admin/laptop-edit";
    }
}
