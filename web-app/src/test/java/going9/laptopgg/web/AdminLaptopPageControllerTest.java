package going9.laptopgg.web;

import going9.laptopgg.catalog.CatalogInput;
import going9.laptopgg.catalog.CatalogLaptop;
import going9.laptopgg.catalog.CatalogService;
import going9.laptopgg.catalog.DisplayColor;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.servlet.view.InternalResourceViewResolver;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

class AdminLaptopPageControllerTest {
    private final CatalogService catalog = mock(CatalogService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new AdminLaptopPageController(catalog))
            .setViewResolvers(new InternalResourceViewResolver("/WEB-INF/views/", ".html"))
            .build();
    private final String link = "https://link.coupang.com/a/example";
    private final CatalogInput input = new CatalogInput("테스트", link, 950000);

    @Test
    void newAndExistingLaptopFormsSubmitToCorrespondingServiceOperation() throws Exception {
        CatalogLaptop saved = new CatalogLaptop(17L, "테스트", link, 950000, null, null, null, null,
                null, null, null, true, null, null, new DisplayColor(), null);
        when(catalog.create(input)).thenReturn(saved);
        when(catalog.update(17L, input)).thenReturn(saved);
        for (String path : new String[]{"/admin/laptops", "/admin/laptops/17"}) {
            mvc.perform(post(path)
                            .param("name", " 테스트 ")
                            .param("affiliateUrl", link)
                            .param("price", "950000")
                            .param("cpu", " "))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrl("/admin/laptops/17/edit"));
        }
        verify(catalog).create(input);
        verify(catalog).update(17L, input);
    }

    @Test
    void registeredProductOpensReadOnlyDetails() throws Exception {
        CatalogLaptop row = new CatalogLaptop(17L, "테스트", link, 950000, "https://example.com/a.jpg",
                "Core Ultra", 16, 512, 1.2, "Intel Graphics", null, true, 14, "윈도우 11",
                new DisplayColor(), null);
        when(catalog.get(17L)).thenReturn(row);
        mvc.perform(get("/admin/laptops/17"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/laptop-detail"))
                .andExpect(model().attribute("row", row));
    }

    @Test
    void malformedPricePreservesEditableFormAndDoesNotPublish() throws Exception {
        mvc.perform(post("/admin/laptops")
                        .param("name", "테스트")
                        .param("affiliateUrl", link)
                        .param("price", "bad"))
                .andExpect(status().isBadRequest())
                .andExpect(view().name("admin/laptop-edit"))
                .andExpect(model().attributeHasFieldErrors("form", "price"));
        verifyNoInteractions(catalog);
    }

    @Test
    void searchReturnsResultsAndDisableIsPostOnly() throws Exception {
        mvc.perform(get("/admin/laptops").param("q", "그램"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/laptops"));
        verify(catalog).searchActive("그램");
        mvc.perform(get("/admin/laptops").param("q", "그램").param("scope", "all"))
                .andExpect(status().isOk());
        verify(catalog).search("그램");
        mvc.perform(get("/admin/laptops/17/disable"))
                .andExpect(status().isMethodNotAllowed());
        mvc.perform(post("/admin/laptops/17/disable"))
                .andExpect(redirectedUrl("/admin/laptops"));
        verify(catalog).disable(17L);
    }
}
