package com.gsc.gsc.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = SecurityConfigTest.DummyController.class)
@Import(SecurityConfig.class)
class SecurityConfigTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @MockBean
    private JwtService jwtService;

    @MockBean
    private UserDetailsService userDetailsService;

    @RestController
    static class DummyController {
        @GetMapping("/")
        String home() { return "home"; }

        @GetMapping("/sala/registro")
        String registro() { return "ok"; }

        @GetMapping("/sala/seleccionar")
        String seleccionar() { return "ok"; }

        @GetMapping("/historial/resumen")
        String historial() { return "ok"; }

        @GetMapping("/admin/panel")
        String adminPanel() { return "ok"; }

    }

    @Test
    @WithAnonymousUser
    void publicHomeShouldReturn200ForAnonymous() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk());
    }

    @Test
    void apiAuthLoginShouldNotBe401Or403() throws Exception {
        mockMvc.perform(post("/api/auth/login"))
                .andExpect(result -> {
                    int s = result.getResponse().getStatus();
                    if (s == 401 || s == 403) {
                        throw new AssertionError("No esperaba 401/403 en /api/auth/login, pero fue " + s);
                    }
                });
    }

    @Test
    @WithAnonymousUser
    void salaSeleccionarShouldRedirectToLoginForAnonymous() throws Exception {
        mockMvc.perform(get("/sala/seleccionar"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    @WithMockUser(roles = "USER")
    void salaRegistroShouldReturn200ForUser() throws Exception {
        mockMvc.perform(get("/sala/registro"))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "USER")
    void salaSeleccionarShouldReturn403ForUser() throws Exception {
        mockMvc.perform(get("/sala/seleccionar"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "MONITOR")
    void salaSeleccionarShouldReturn200ForMonitor() throws Exception {
        mockMvc.perform(get("/sala/seleccionar"))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "MONITOR")
    void historialShouldReturn200ForMonitor() throws Exception {
        mockMvc.perform(get("/historial/resumen"))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void salaSeleccionarShouldReturn200ForAdmin() throws Exception {
        mockMvc.perform(get("/sala/seleccionar"))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "MONITOR")
    void adminOnlyRouteShouldReturn403ForMonitor() throws Exception {
        mockMvc.perform(get("/admin/panel"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminOnlyRouteShouldReturn200ForAdmin() throws Exception {
        mockMvc.perform(get("/admin/panel"))
                .andExpect(status().isOk());
    }
}