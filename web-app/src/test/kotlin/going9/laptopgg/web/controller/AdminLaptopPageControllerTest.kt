package going9.laptopgg.web.controller

import going9.laptopgg.application.catalog.AdminLaptopCatalog
import going9.laptopgg.application.catalog.CatalogInput
import going9.laptopgg.application.catalog.CatalogLaptop
import org.junit.jupiter.api.Test
import org.mockito.Mockito.*
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.*
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.servlet.view.InternalResourceViewResolver

class AdminLaptopPageControllerTest {
    private val catalog = mock(AdminLaptopCatalog::class.java)
    private val mvc = MockMvcBuilders.standaloneSetup(AdminLaptopPageController(catalog))
        .setViewResolvers(InternalResourceViewResolver("/WEB-INF/views/", ".html")).build()
    private val link = "https://link.coupang.com/a/example"
    private val input = CatalogInput(name = "테스트", affiliateUrl = link, price = 950000)

    @Test
    fun `new and existing laptop forms submit to the corresponding service operation`() {
        val saved = mock(CatalogLaptop::class.java)
        `when`(saved.id).thenReturn(17L)
        `when`(catalog.create(input)).thenReturn(saved)
        `when`(catalog.update(17L, input)).thenReturn(saved)
        for (path in listOf("/admin/laptops", "/admin/laptops/17")) {
            mvc.perform(post(path).param("name", " 테스트 ").param("affiliateUrl", link)
                .param("price", "950000").param("cpu", " "))
                .andExpect(status().is3xxRedirection)
                .andExpect(redirectedUrl("/admin/laptops/17/edit"))
        }
        verify(catalog).create(input)
        verify(catalog).update(17L, input)
    }

    @Test
    fun `registered product opens read only details`() {
        val row = mock(CatalogLaptop::class.java)
        `when`(catalog.get(17L)).thenReturn(row)
        mvc.perform(get("/admin/laptops/17")).andExpect(status().isOk)
            .andExpect(view().name("admin/laptop-detail")).andExpect(model().attribute("row", row))
    }

    @Test
    fun `malformed price preserves editable form and does not publish`() {
        mvc.perform(post("/admin/laptops").param("name", "테스트").param("affiliateUrl", link)
            .param("price", "bad"))
            .andExpect(status().isBadRequest)
            .andExpect(view().name("admin/laptop-edit"))
            .andExpect(model().attributeHasFieldErrors("form", "price"))
        verifyNoInteractions(catalog)
    }

    @Test
    fun `search returns results and disable is post only`() {
        mvc.perform(get("/admin/laptops").param("q", "그램")).andExpect(status().isOk)
            .andExpect(view().name("admin/laptops"))
        verify(catalog).searchActive("그램")
        mvc.perform(get("/admin/laptops").param("q", "그램").param("scope", "all")).andExpect(status().isOk)
        verify(catalog).search("그램")
        mvc.perform(get("/admin/laptops/17/disable")).andExpect(status().isMethodNotAllowed)
        mvc.perform(post("/admin/laptops/17/disable"))
            .andExpect(redirectedUrl("/admin/laptops"))
        verify(catalog).disable(17L)
    }
}
