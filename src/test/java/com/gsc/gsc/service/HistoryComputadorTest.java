package com.gsc.gsc.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ui.ConcurrentModel;
import org.springframework.ui.Model;

import com.gsc.gsc.controller.HistoryController;
import com.gsc.gsc.model.Computador;
import com.gsc.gsc.model.ReservaComputador;
import com.gsc.gsc.model.Sala;
import com.gsc.gsc.model.Usuario;
import com.gsc.gsc.model.enums.CargoUsuario;
import com.gsc.gsc.model.enums.DisponibilidadComputador;
import com.gsc.gsc.model.enums.DisponibilidadSala;
import com.gsc.gsc.repository.ReservaComputadorRepository;

@ExtendWith(MockitoExtension.class)
class HistoryComputadorTest {

    private static final DateTimeFormatter FORMATO_HORA = DateTimeFormatter.ofPattern("HH:mm:ss");

    @Mock
    private ReservaComputadorRepository reservaComputadorRepository;

    @InjectMocks
    private HistoryRegistryService historyRegistryService;

    private HistoryController historyController;

    private ReservaComputador reservaActiva;
    private ReservaComputador reservaFinalizada;

    @BeforeEach
    void setUp() throws Exception {
        var constructor = HistoryController.class.getDeclaredConstructor(HistoryRegistryService.class);
        constructor.setAccessible(true);
        historyController = constructor.newInstance(historyRegistryService);

        Sala sala1 = new Sala();
        sala1.setIdSala("SALA-1");
        sala1.setDisponibilidad(DisponibilidadSala.DISPONIBLE);

        Sala sala2 = new Sala();
        sala2.setIdSala("SALA-2");
        sala2.setDisponibilidad(DisponibilidadSala.DISPONIBLE);

        Computador pc4 = new Computador();
        pc4.setNumComputador(4);
        pc4.setSala(sala1);
        pc4.setDisponibilidad(DisponibilidadComputador.OCUPADO);

        Computador pc7 = new Computador();
        pc7.setNumComputador(7);
        pc7.setSala(sala2);
        pc7.setDisponibilidad(DisponibilidadComputador.DISPONIBLE);

        Usuario estudiante = new Usuario();
        estudiante.setSerialIdentidad("1020304050");
        estudiante.setNombre("Juan");
        estudiante.setApellido("Perez");
        estudiante.setCargo(CargoUsuario.ESTUDIANTE);
        estudiante.setActivo(true);

        reservaActiva = new ReservaComputador();
        reservaActiva.setIdReserva(1L);
        reservaActiva.setFecha(LocalDate.of(2026, 12, 12));
        reservaActiva.setHoraInicio(LocalTime.of(8, 15, 42, 987654321));
        reservaActiva.setHoraFin(null);
        reservaActiva.setUsuario(estudiante);
        reservaActiva.setComputador(pc4);

        Usuario docente = new Usuario();
        docente.setSerialIdentidad("9876543210");
        docente.setNombre("Maria");
        docente.setApellido("Gomez");
        docente.setCargo(CargoUsuario.DOCENTE);
        docente.setActivo(true);

        reservaFinalizada = new ReservaComputador();
        reservaFinalizada.setIdReserva(2L);
        reservaFinalizada.setFecha(LocalDate.of(2026, 12, 13));
        reservaFinalizada.setHoraInicio(LocalTime.of(9, 5, 10));
        reservaFinalizada.setHoraFin(LocalTime.of(11, 30, 55));
        reservaFinalizada.setComentarios("Equipo entregado en buen estado");
        reservaFinalizada.setUsuario(docente);
        reservaFinalizada.setComputador(pc7);
    }

    @Test
    @DisplayName("Modelo: horaInicio y horaFin se truncan y formatean en HH:mm:ss sin nanosegundos")
    void testFormatoHoraMinutoSegundo() {
        assertEquals(LocalTime.of(8, 15, 42), reservaActiva.getHoraInicio());
        assertEquals("08:15:42", reservaActiva.getHoraInicio().format(FORMATO_HORA));
        assertEquals("11:30:55", reservaFinalizada.getHoraFin().format(FORMATO_HORA));
    }

    @Test
    @DisplayName("Servicio: obtenerHistorial delega consulta por fecha al repositorio")
    void testObtenerHistorialPorFecha() {
        LocalDate fecha = LocalDate.of(2026, 12, 12);
        when(reservaComputadorRepository.filtrarHistorial(null, fecha, null, null, null))
                .thenReturn(List.of(reservaActiva));

        List<ReservaComputador> resultado = historyRegistryService.obtenerHistorial(fecha);

        assertEquals(1, resultado.size());
        assertEquals(1L, resultado.get(0).getIdReserva());
        verify(reservaComputadorRepository, times(1)).filtrarHistorial(null, fecha, null, null, null);
    }

    @Test
    @DisplayName("Servicio: obtenerHistorialFiltrado normaliza espacios y delega filtros al repositorio")
    void testObtenerHistorialFiltradoDelegacionRepositorio() {
        LocalDate fecha = LocalDate.of(2026, 12, 12);
        when(reservaComputadorRepository.filtrarHistorial("102030", fecha, "SALA-1", 4, "ACTIVO"))
                .thenReturn(List.of(reservaActiva));

        List<ReservaComputador> resultado = historyRegistryService.obtenerHistorialFiltrado(
                "  102030  ", fecha, "  SALA-1 ", 4, "ACTIVO");

        assertEquals(1, resultado.size());
        assertEquals("Juan Perez", resultado.get(0).getUsuario().getNombreCompleto());
        verify(reservaComputadorRepository, times(1))
                .filtrarHistorial("102030", fecha, "SALA-1", 4, "ACTIVO");
    }

    @Test
    @DisplayName("Servicio: obtenerHistorialFiltrado convierte documento y sala vacios en null para el repositorio")
    void testObtenerHistorialFiltradoCadenasVacias() {
        when(reservaComputadorRepository.filtrarHistorial(null, null, null, null, "  "))
                .thenReturn(List.of(reservaActiva, reservaFinalizada));

        List<ReservaComputador> resultado = historyRegistryService.obtenerHistorialFiltrado(
                "   ", null, "", null, "  ");

        assertEquals(2, resultado.size());
        verify(reservaComputadorRepository, times(1))
                .filtrarHistorial(null, null, null, null, "  ");
    }

    @Test
    @DisplayName("Servicio: obtenerPorId consulta la reserva en el repositorio")
    void testObtenerPorId() {
        when(reservaComputadorRepository.findById(1L)).thenReturn(Optional.of(reservaActiva));
        when(reservaComputadorRepository.findById(99L)).thenReturn(Optional.empty());

        assertTrue(historyRegistryService.obtenerPorId(1L).isPresent());
        assertTrue(historyRegistryService.obtenerPorId(99L).isEmpty());
    }

    @Test
    @DisplayName("Servicio: agregarComentario guarda la observacion en la reserva existente")
    void testAgregarComentario() {
        when(reservaComputadorRepository.findById(1L)).thenReturn(Optional.of(reservaActiva));
        when(reservaComputadorRepository.save(any(ReservaComputador.class))).thenAnswer(inv -> inv.getArgument(0));

        Optional<ReservaComputador> actualizada = historyRegistryService.agregarComentario(1L, "Teclado revisado");

        assertTrue(actualizada.isPresent());
        assertEquals("Teclado revisado", actualizada.get().getComentarios());
        verify(reservaComputadorRepository, times(1)).save(reservaActiva);
    }

    @Test
    @DisplayName("Controlador: verHistorial invoca el servicio con los filtros recibidos y carga el modelo")
    void testVerHistorialControlador() {
        LocalDate fecha = LocalDate.of(2026, 12, 13);
        when(reservaComputadorRepository.filtrarHistorial(null, fecha, "SALA-2", 7, null))
                .thenReturn(List.of(reservaFinalizada));

        Model model = new ConcurrentModel();
        String vista = historyController.verHistorial("Maria", fecha, "SALA-2", 7, null, null, model);

        assertEquals("views/HistoryViewerGUI", vista);
        @SuppressWarnings("unchecked")
        List<ReservaComputador> historial = (List<ReservaComputador>) model.getAttribute("historial");
        assertNotNull(historial);
        assertEquals(1, historial.size());
        assertEquals(2L, historial.get(0).getIdReserva());
        assertEquals("09:05:10", historial.get(0).getHoraInicio().format(FORMATO_HORA));
    }
}
