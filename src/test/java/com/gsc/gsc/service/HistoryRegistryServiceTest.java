package com.gsc.gsc.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.gsc.gsc.model.ReservaComputador;
import com.gsc.gsc.repository.ReservaComputadorRepository;

@ExtendWith(MockitoExtension.class)
class HistoryRegistryServiceTest {

    @Mock
    private ReservaComputadorRepository reservaComputadorRepository;

    @InjectMocks
    private HistoryRegistryService historyRegistryService;

    @Test
    @DisplayName("obtenerHistorial delega filtro por fecha al repositorio")
    void testObtenerHistorialPorFecha() {
        LocalDate fecha = LocalDate.of(2026, 12, 13);
        ReservaComputador reserva = new ReservaComputador();
        reserva.setIdReserva(10L);
        when(reservaComputadorRepository.filtrarHistorial(null, fecha, null, null, null))
                .thenReturn(List.of(reserva));

        List<ReservaComputador> resultado = historyRegistryService.obtenerHistorial(fecha);

        assertEquals(1, resultado.size());
        assertEquals(10L, resultado.get(0).getIdReserva());
        verify(reservaComputadorRepository).filtrarHistorial(null, fecha, null, null, null);
    }

    @Test
    @DisplayName("obtenerHistorialFiltrado limpia espacios y convierte vacios o nulos en null")
    void testObtenerHistorialFiltrado() {
        LocalDate fecha = LocalDate.of(2026, 12, 13);
        when(reservaComputadorRepository.filtrarHistorial("1020", fecha, "SALA-A", 3, "FINALIZADO"))
                .thenReturn(List.of(new ReservaComputador()));

        List<ReservaComputador> res = historyRegistryService.obtenerHistorialFiltrado(
                " 1020 ", fecha, " SALA-A ", 3, "FINALIZADO");

        assertEquals(1, res.size());
        verify(reservaComputadorRepository).filtrarHistorial("1020", fecha, "SALA-A", 3, "FINALIZADO");

        when(reservaComputadorRepository.filtrarHistorial(null, null, null, null, null))
                .thenReturn(List.of());
        List<ReservaComputador> resNulos = historyRegistryService.obtenerHistorialFiltrado(
                null, null, "   ", null, null);

        assertTrue(resNulos.isEmpty());
        verify(reservaComputadorRepository).filtrarHistorial(null, null, null, null, null);
    }

    @Test
    @DisplayName("obtenerPorId retorna Optional con reserva existente o vacio si no existe")
    void testObtenerPorId() {
        ReservaComputador reserva = new ReservaComputador();
        reserva.setIdReserva(5L);
        when(reservaComputadorRepository.findById(5L)).thenReturn(Optional.of(reserva));
        when(reservaComputadorRepository.findById(99L)).thenReturn(Optional.empty());

        assertTrue(historyRegistryService.obtenerPorId(5L).isPresent());
        assertTrue(historyRegistryService.obtenerPorId(99L).isEmpty());
    }

    @Test
    @DisplayName("agregarComentario actualiza reserva existente y retorna empty si no existe")
    void testAgregarComentario() {
        ReservaComputador reserva = new ReservaComputador();
        reserva.setIdReserva(1L);
        when(reservaComputadorRepository.findById(1L)).thenReturn(Optional.of(reserva));
        when(reservaComputadorRepository.save(any(ReservaComputador.class))).thenAnswer(i -> i.getArgument(0));
        when(reservaComputadorRepository.findById(404L)).thenReturn(Optional.empty());

        Optional<ReservaComputador> ok = historyRegistryService.agregarComentario(1L, "Monitor funcional");
        assertTrue(ok.isPresent());
        assertEquals("Monitor funcional", ok.get().getComentarios());

        Optional<ReservaComputador> noExiste = historyRegistryService.agregarComentario(404L, "Sin efecto");
        assertTrue(noExiste.isEmpty());
        verify(reservaComputadorRepository, times(1)).save(any(ReservaComputador.class));
    }
}