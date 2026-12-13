package com.gsc.gsc.controller;

import com.gsc.gsc.dto.RoomHistoryEntryDto;
import com.gsc.gsc.model.enums.EstadoReservaSala;
import com.gsc.gsc.security.JwtAuthenticationFilter;
import com.gsc.gsc.security.JwtService;
import com.gsc.gsc.security.SecurityConfig;
import com.gsc.gsc.service.RoomHistoryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@WebMvcTest(RoomHistoryController.class)
@Import(SecurityConfig.class)
class RoomHistoryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private RoomHistoryService roomHistoryService;

    @MockBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @MockBean
    private JwtService jwtService;

    @MockBean
    private UserDetailsService userDetailsService;

    @BeforeEach
    void configurarMocks() throws Exception {
        lenient().when(roomHistoryService.buscar(
                nullable(String.class), nullable(String.class), nullable(LocalDate.class),
                nullable(EstadoReservaSala.class), anyBoolean())).thenReturn(List.of());
        lenient().when(roomHistoryService.obtenerSalas()).thenReturn(List.of());

        doAnswer(invocation -> {
            HttpServletRequest request = invocation.getArgument(0);
            HttpServletResponse response = invocation.getArgument(1);
            FilterChain filterChain = invocation.getArgument(2);
            filterChain.doFilter(request, response);
            return null;
        }).when(jwtAuthenticationFilter).doFilter(
                any(HttpServletRequest.class), any(HttpServletResponse.class), any(FilterChain.class));
    }

    @Test
    @WithMockUser(roles = "MONITOR")
    void historialDebeMostrarVistaYAplicarPermisosDeMonitor() throws Exception {
        mockMvc.perform(get("/historial/sala"))
                .andExpect(status().isOk())
                .andExpect(view().name("views/RoomHistoryGUI"))
                .andExpect(model().attribute("esAdministrador", false));

        verify(roomHistoryService).buscar(null, null, null, null, false);
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void historialDebeConvertirFiltrosYAplicarPermisosDeAdministrador() throws Exception {
        LocalDate fecha = LocalDate.of(2026, 12, 4);

        mockMvc.perform(get("/historial/sala")
                        .param("sala", "SALA-2")
                        .param("responsable", "Ana")
                        .param("fecha", "2026-12-04")
                        .param("estado", "RESERVADA"))
                .andExpect(status().isOk())
                .andExpect(view().name("views/RoomHistoryGUI"))
                .andExpect(model().attribute("esAdministrador", true))
                .andExpect(model().attribute("filtroFecha", "2026-12-04"));

        verify(roomHistoryService).buscar(
                "SALA-2", "Ana", fecha, EstadoReservaSala.RESERVADA, true);
    }

    @Test
    @WithMockUser(roles = "MONITOR")
    void reservaPendienteSoloMuestraAccionDeCancelar() throws Exception {
        when(roomHistoryService.buscar(null, null, null, null, false)).thenReturn(List.of(
                crearRegistro(EstadoReservaSala.RESERVADA)));

        mockMvc.perform(get("/historial/sala"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Cancelar reserva")))
                .andExpect(content().string(not(containsString("Finalizar reserva"))))
                .andExpect(content().string(not(containsString("Sin acciones"))));
    }

    @Test
    @WithMockUser(roles = "MONITOR")
    void reservaEnCursoSoloMuestraAccionDeFinalizar() throws Exception {
        when(roomHistoryService.buscar(null, null, null, null, false)).thenReturn(List.of(
                crearRegistro(EstadoReservaSala.EN_CURSO)));

        mockMvc.perform(get("/historial/sala"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Finalizar reserva")))
                .andExpect(content().string(not(containsString("Cancelar reserva"))))
                .andExpect(content().string(not(containsString("Sin acciones"))));
    }

    @Test
    @WithMockUser(roles = "MONITOR")
    void reservasProcesadasMuestranTextoSinAcciones() throws Exception {
        when(roomHistoryService.buscar(null, null, null, null, false)).thenReturn(List.of(
                crearRegistro(EstadoReservaSala.CANCELADA), crearRegistro(EstadoReservaSala.FINALIZADA)));

        mockMvc.perform(get("/historial/sala"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Sin acciones")))
                .andExpect(content().string(not(containsString("Cancelar reserva"))))
                .andExpect(content().string(not(containsString("Finalizar reserva"))));
    }

    @Test
    @WithMockUser(roles = "USER")
    void usuarioSinRolPermitidoDebeRecibir403() throws Exception {
        mockMvc.perform(get("/historial/sala"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithAnonymousUser
    void usuarioAnonimoDebeSerRedirigidoAlLogin() throws Exception {
        mockMvc.perform(get("/historial/sala"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("http://localhost/login"));
    }

    @Test
    @WithMockUser(roles = "MONITOR")
    void actualizarDebeInvocarServicioYRedirigirConMensaje() throws Exception {
        mockMvc.perform(post("/historial/sala/23/actualizar")
                        .param("estado", "CANCELADA")
                        .param("comentario", "Cancelada por el responsable")
                        .param("salaFiltro", "SALA-2")
                        .param("responsableFiltro", "Ana")
                        .param("fechaFiltro", "2026-12-04")
                        .param("estadoFiltro", "RESERVADA"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(
                        "/historial/sala?sala=SALA-2&responsable=Ana&fecha=2026-12-04&estado=RESERVADA"))
                .andExpect(flash().attribute("mensajeExito", "Registro actualizado correctamente."));

        verify(roomHistoryService).actualizar(
                23L, EstadoReservaSala.CANCELADA, "Cancelada por el responsable");
    }

    private RoomHistoryEntryDto crearRegistro(EstadoReservaSala estado) {
        return new RoomHistoryEntryDto(23L, "SALA-2", "Ana Pérez", LocalDate.of(2026, 12, 4),
                java.time.LocalTime.of(8, 0), java.time.LocalTime.of(9, 0), estado, null);
    }
}