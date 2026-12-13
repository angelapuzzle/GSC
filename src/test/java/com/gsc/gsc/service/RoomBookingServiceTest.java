package com.gsc.gsc.service;

import com.gsc.gsc.dto.RoomBookingDto;
import com.gsc.gsc.exception.InvalidUserStateException;
import com.gsc.gsc.exception.ResourceNotFoundException;
import com.gsc.gsc.model.ReservaSala;
import com.gsc.gsc.model.Sala;
import com.gsc.gsc.model.Usuario;
import com.gsc.gsc.model.enums.CargoUsuario;
import com.gsc.gsc.model.enums.EstadoReservaSala;
import com.gsc.gsc.repository.ReservaSalaRepository;
import com.gsc.gsc.repository.SalaRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RoomBookingServiceTest {

    @Mock
    private ReservaSalaRepository roomBookingRepository;

    @Mock
    private SalaRepository salaRepository;

    @Mock
    private UsuarioService usuarioService;

    @Mock
    private EntityManager entityManager;

    @InjectMocks
    private RoomBookingService service;

    private RoomBookingDto dtoValido;
    private Usuario docenteActivo;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(service, "entityManager", entityManager);

        dtoValido = new RoomBookingDto();
        dtoValido.setIdSala("SALA-101");
        dtoValido.setSerialIdentidad("12345");
        dtoValido.setFecha(LocalDate.of(2026, 12, 15));
        dtoValido.setHoraInicio(LocalTime.of(9, 0));
        dtoValido.setHoraFin(LocalTime.of(11, 0));
        dtoValido.setSerialesInvitados(" 201 , , 202 ");
        dtoValido.setComentarios("Clase práctica");

        docenteActivo = new Usuario();
        docenteActivo.setSerialIdentidad("12345");
        docenteActivo.setActivo(true);
        docenteActivo.setCargo(CargoUsuario.DOCENTE);
    }

    private void configurarFlujoValido() {
        when(salaRepository.existsById("SALA-101")).thenReturn(true);
        when(usuarioService.obtenerUsuario("12345")).thenReturn(docenteActivo);
        when(roomBookingRepository.findBySala_IdSalaAndFecha("SALA-101", dtoValido.getFecha()))
                .thenReturn(List.of());
        when(entityManager.getReference(Sala.class, "SALA-101")).thenReturn(new Sala());
        when(entityManager.getReference(Usuario.class, "12345")).thenReturn(docenteActivo);
    }

    // =========================================================================
    // REGISTRAR RESERVA (CREATE)
    // =========================================================================

    @Test
    void registrarReserva_exitoso_guardaYNormalizaInvitados() {
        configurarFlujoValido();
        when(roomBookingRepository.save(any(ReservaSala.class))).thenAnswer(inv -> {
            ReservaSala r = inv.getArgument(0);
            r.setIdReserva(1L);
            return r;
        });

        ReservaSala resultado = service.registrarReserva(dtoValido);

        assertNotNull(resultado);
        assertEquals(1L, resultado.getIdReserva());
        assertEquals(Set.of("201", "202"), resultado.getSerialesInvitados());
        verify(roomBookingRepository).save(any(ReservaSala.class));
    }

    @Test
    void registrarReserva_cuandoIdYaExiste_lanzaIllegalStateException() {
        dtoValido.setIdReserva(10L);
        when(roomBookingRepository.existsById(10L)).thenReturn(true);

        assertThrows(IllegalStateException.class, () -> service.registrarReserva(dtoValido));
        verify(roomBookingRepository, never()).save(any());
    }

    // =========================================================================
    // BUSCAR RESERVA (READ)
    // =========================================================================

    @Test
    void buscarReserva_existente_retornaDtoConInvitadosConcatenados() {
        Sala sala = new Sala();
        sala.setIdSala("SALA-101");

        ReservaSala entidad = new ReservaSala();
        entidad.setIdReserva(5L);
        entidad.setSala(sala);
        entidad.setUsuario(docenteActivo);
        entidad.setFecha(LocalDate.of(2026, 12, 15));
        entidad.setHoraInicio(LocalTime.of(9, 0));
        entidad.setHoraFin(LocalTime.of(10, 0));
        entidad.setComentarios("Reunión");
        entidad.setSerialesInvitados(Set.of("201", "202"));

        RoomBookingDto consulta = new RoomBookingDto();
        consulta.setIdReserva(5L);

        when(roomBookingRepository.existsById(5L)).thenReturn(true);
        when(roomBookingRepository.findById(5L)).thenReturn(Optional.of(entidad));

        RoomBookingDto resultado = service.buscarReserva(consulta);

        assertEquals(5L, resultado.getIdReserva());
        assertEquals("SALA-101", resultado.getIdSala());
        assertEquals("12345", resultado.getSerialIdentidad());
        assertNotNull(resultado.getSerialesInvitados());
        assertTrue(resultado.getSerialesInvitados().contains("201"));
        assertTrue(resultado.getSerialesInvitados().contains("202"));
    }

    @Test
    void buscarReserva_dtoNuloOInexistente_lanzaIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () -> service.buscarReserva(null));

        RoomBookingDto inexistente = new RoomBookingDto();
        inexistente.setIdReserva(99L);
        when(roomBookingRepository.existsById(99L)).thenReturn(false);

        assertThrows(IllegalArgumentException.class, () -> service.buscarReserva(inexistente));
    }

    // =========================================================================
    // ACTUALIZAR RESERVA (UPDATE)
    // =========================================================================

    @Test
    void actualizarReserva_enEstadoReservada_conservaEstadoYActualiza() {
        dtoValido.setIdReserva(3L);
        ReservaSala existente = new ReservaSala();
        existente.setIdReserva(3L);
        existente.setEstado(EstadoReservaSala.RESERVADA);

        when(roomBookingRepository.findById(3L)).thenReturn(Optional.of(existente));
        configurarFlujoValido();
        when(roomBookingRepository.save(any(ReservaSala.class))).thenAnswer(inv -> inv.getArgument(0));

        ReservaSala actualizada = service.actualizarReserva(dtoValido);

        assertEquals(EstadoReservaSala.RESERVADA, actualizada.getEstado());
        verify(roomBookingRepository).save(any(ReservaSala.class));
    }

    @Test
    void actualizarReserva_sinId_lanzaIllegalArgumentException() {
        dtoValido.setIdReserva(null);
        assertThrows(IllegalArgumentException.class, () -> service.actualizarReserva(dtoValido));
    }

    @Test
    void actualizarReserva_canceladaOFinalizada_lanzaIllegalStateException() {
        dtoValido.setIdReserva(4L);
        ReservaSala cancelada = new ReservaSala();
        cancelada.setIdReserva(4L);
        cancelada.setEstado(EstadoReservaSala.CANCELADA);

        when(roomBookingRepository.findById(4L)).thenReturn(Optional.of(cancelada));

        assertThrows(IllegalStateException.class, () -> service.actualizarReserva(dtoValido));
        verify(roomBookingRepository, never()).save(any());
    }

    // =========================================================================
    // CANCELAR RESERVA
    // =========================================================================

    @Test
    void cancelarReserva_activa_cambiaEstadoACancelada() {
        ReservaSala reserva = new ReservaSala();
        reserva.setIdReserva(7L);
        reserva.setEstado(EstadoReservaSala.RESERVADA);

        when(roomBookingRepository.findById(7L)).thenReturn(Optional.of(reserva));
        when(roomBookingRepository.save(any(ReservaSala.class))).thenAnswer(inv -> inv.getArgument(0));

        service.cancelarReserva(7L);

        assertEquals(EstadoReservaSala.CANCELADA, reserva.getEstado());
        verify(roomBookingRepository).save(reserva);
    }

    @Test
    void cancelarReserva_idNuloYaCanceladaOFinalizada_lanzaExcepcion() {
        assertThrows(IllegalArgumentException.class, () -> service.cancelarReserva(null));

        ReservaSala yaCancelada = new ReservaSala();
        yaCancelada.setIdReserva(8L);
        yaCancelada.setEstado(EstadoReservaSala.CANCELADA);
        when(roomBookingRepository.findById(8L)).thenReturn(Optional.of(yaCancelada));
        assertThrows(IllegalStateException.class, () -> service.cancelarReserva(8L));

        ReservaSala finalizada = new ReservaSala();
        finalizada.setIdReserva(9L);
        finalizada.setEstado(EstadoReservaSala.FINALIZADA);
        when(roomBookingRepository.findById(9L)).thenReturn(Optional.of(finalizada));
        assertThrows(IllegalStateException.class, () -> service.cancelarReserva(9L));
    }

    // =========================================================================
    // REGLAS DE VALIDACIÓN, USUARIO, HORARIO Y SOLAPAMIENTO
    // =========================================================================

    @Test
    void validarReservaEntrante_salaNoExiste_lanzaResourceNotFoundException() {
        when(salaRepository.existsById("SALA-101")).thenReturn(false);

        assertThrows(ResourceNotFoundException.class, () -> service.validarReservaEntrante(dtoValido));
    }

    @Test
    void validarReservaEntrante_usuarioNoExiste_lanzaResourceNotFoundException() {
        when(salaRepository.existsById("SALA-101")).thenReturn(true);
        when(usuarioService.obtenerUsuario("12345")).thenThrow(new ResourceNotFoundException("No encontrado"));

        assertThrows(ResourceNotFoundException.class, () -> service.validarReservaEntrante(dtoValido));
    }

    @Test
    void esUsuarioValidoParaReserva_cubreCasosActivoCargoYNulo() {
        when(usuarioService.obtenerUsuario("12345")).thenReturn(docenteActivo);
        assertTrue(service.esUsuarioValidoParaReserva("12345"));

        Usuario administrativo = new Usuario();
        administrativo.setActivo(true);
        administrativo.setCargo(CargoUsuario.ADMINISTRATIVO);
        when(usuarioService.obtenerUsuario("12345")).thenReturn(administrativo);
        assertTrue(service.esUsuarioValidoParaReserva("12345"));

        Usuario inactivo = new Usuario();
        inactivo.setActivo(false);
        inactivo.setCargo(CargoUsuario.DOCENTE);
        when(usuarioService.obtenerUsuario("12345")).thenReturn(inactivo);
        assertFalse(service.esUsuarioValidoParaReserva("12345"));

        Usuario otroCargo = new Usuario();
        otroCargo.setActivo(true);
        otroCargo.setCargo(CargoUsuario.ESTUDIANTE);
        when(usuarioService.obtenerUsuario("12345")).thenReturn(otroCargo);
        assertFalse(service.esUsuarioValidoParaReserva("12345"));

        when(usuarioService.obtenerUsuario("12345")).thenReturn(null);
        assertFalse(service.esUsuarioValidoParaReserva("12345"));
    }

    @Test
    void validarReservaEntrante_usuarioNoValido_lanzaInvalidUserStateException() {
        when(salaRepository.existsById("SALA-101")).thenReturn(true);
        Usuario inactivo = new Usuario();
        inactivo.setActivo(false);
        inactivo.setCargo(CargoUsuario.DOCENTE);
        when(usuarioService.obtenerUsuario("12345")).thenReturn(inactivo);

        assertThrows(InvalidUserStateException.class, () -> service.validarReservaEntrante(dtoValido));
    }

    @Test
    void validarReservaEntrante_rangoHorarioInvalidoOFueraDeHorario_lanzaIllegalArgumentException() {
        when(salaRepository.existsById("SALA-101")).thenReturn(true);
        when(usuarioService.obtenerUsuario("12345")).thenReturn(docenteActivo);

        dtoValido.setHoraInicio(LocalTime.of(11, 0));
        dtoValido.setHoraFin(LocalTime.of(10, 0));
        assertThrows(IllegalArgumentException.class, () -> service.validarReservaEntrante(dtoValido));

        dtoValido.setHoraInicio(LocalTime.of(6, 30));
        dtoValido.setHoraFin(LocalTime.of(8, 0));
        assertThrows(IllegalArgumentException.class, () -> service.validarReservaEntrante(dtoValido));

        dtoValido.setHoraInicio(LocalTime.of(19, 0));
        dtoValido.setHoraFin(LocalTime.of(20, 30));
        assertThrows(IllegalArgumentException.class, () -> service.validarReservaEntrante(dtoValido));
    }

    // =========================================================================
    // VALIDACIÓN DE SOBRELAPAMIENTO (haySobrelapamiento)
    // =========================================================================

    @Test
    void haySobrelapamiento_conReservaActivaEnMismaFranja_retornaTrue() {
        LocalDate fecha = LocalDate.now().plusDays(1);

        ReservaSala activa = new ReservaSala();
        activa.setIdReserva(1L);
        activa.setFecha(fecha);
        activa.setHoraInicio(LocalTime.of(10, 0));
        activa.setHoraFin(LocalTime.of(12, 0));
        activa.setEstado(EstadoReservaSala.RESERVADA);

        when(roomBookingRepository.findBySala_IdSalaAndFecha("SALA-1", fecha))
                .thenReturn(List.of(activa));

        boolean resultado = service.haySobrelapamiento(
                "SALA-1", fecha, LocalTime.of(11, 0), LocalTime.of(13, 0), null
        );

        assertTrue(resultado);
    }

    @Test
    void haySobrelapamiento_ignoraReservasCanceladasYPermiteReutilizarEspacio() {
        LocalDate fecha = LocalDate.now().plusDays(1);

        ReservaSala cancelada = new ReservaSala();
        cancelada.setIdReserva(1L);
        cancelada.setFecha(fecha);
        cancelada.setHoraInicio(LocalTime.of(10, 0));
        cancelada.setHoraFin(LocalTime.of(12, 0));
        cancelada.setEstado(EstadoReservaSala.CANCELADA);

        when(roomBookingRepository.findBySala_IdSalaAndFecha("SALA-1", fecha))
                .thenReturn(List.of(cancelada));

        boolean resultado = service.haySobrelapamiento(
                "SALA-1", fecha, LocalTime.of(10, 0), LocalTime.of(12, 0), null
        );

        assertFalse(resultado);
    }

    @Test
    void haySobrelapamiento_alActualizarExcluyeLaMismaReserva_retornaFalse() {
        LocalDate fecha = LocalDate.now().plusDays(1);

        ReservaSala mismaReserva = new ReservaSala();
        mismaReserva.setIdReserva(5L);
        mismaReserva.setFecha(fecha);
        mismaReserva.setHoraInicio(LocalTime.of(10, 0));
        mismaReserva.setHoraFin(LocalTime.of(12, 0));
        mismaReserva.setEstado(EstadoReservaSala.RESERVADA);

        when(roomBookingRepository.findBySala_IdSalaAndFecha("SALA-1", fecha))
                .thenReturn(List.of(mismaReserva));

        boolean resultado = service.haySobrelapamiento(
                "SALA-1", fecha, LocalTime.of(10, 30), LocalTime.of(12, 30), 5L
        );

        assertFalse(resultado);
    }

    @Test
    void haySobrelapamiento_conHorariosContiguos_retornaFalse() {
        LocalDate fecha = LocalDate.now().plusDays(1);

        ReservaSala previa = new ReservaSala();
        previa.setIdReserva(1L);
        previa.setFecha(fecha);
        previa.setHoraInicio(LocalTime.of(8, 0));
        previa.setHoraFin(LocalTime.of(10, 0));
        previa.setEstado(EstadoReservaSala.EN_CURSO);

        when(roomBookingRepository.findBySala_IdSalaAndFecha("SALA-1", fecha))
                .thenReturn(List.of(previa));

        boolean resultado = service.haySobrelapamiento(
                "SALA-1", fecha, LocalTime.of(10, 0), LocalTime.of(12, 0), null
        );

        assertFalse(resultado);
    }

    @Test
    void existeSala_cubreNuloBlancoYRepositorio() {
        assertFalse(service.existeSala(null));
        assertFalse(service.existeSala("   "));

        when(salaRepository.existsById("SALA-101")).thenReturn(true);
        assertTrue(service.existeSala(" SALA-101 "));
    }

    // =========================================================================
    // LISTAR RESERVAS ACTIVAS (NO CANCELADAS)
    // =========================================================================

    @Test
    void listarReservasActivas_excluyeCanceladasYRetornaDtos() {
        Sala sala = new Sala();
        sala.setIdSala("SALA-101");

        ReservaSala activa = new ReservaSala();
        activa.setIdReserva(11L);
        activa.setSala(sala);
        activa.setUsuario(docenteActivo);
        activa.setFecha(LocalDate.of(2026, 12, 16));
        activa.setHoraInicio(LocalTime.of(8, 0));
        activa.setHoraFin(LocalTime.of(10, 0));
        activa.setEstado(EstadoReservaSala.RESERVADA);
        activa.setSerialesInvitados(Set.of("201"));

        ReservaSala cancelada = new ReservaSala();
        cancelada.setIdReserva(12L);
        cancelada.setSala(sala);
        cancelada.setUsuario(docenteActivo);
        cancelada.setFecha(LocalDate.of(2026, 12, 16));
        cancelada.setHoraInicio(LocalTime.of(10, 0));
        cancelada.setHoraFin(LocalTime.of(12, 0));
        cancelada.setEstado(EstadoReservaSala.CANCELADA);

        when(roomBookingRepository.findAll()).thenReturn(List.of(activa, cancelada));

        List<RoomBookingDto> resultado = service.listarReservasActivas();

        assertEquals(1, resultado.size());
        assertEquals(11L, resultado.get(0).getIdReserva());
        assertEquals("SALA-101", resultado.get(0).getIdSala());
        verify(roomBookingRepository).findAll();
    }

    // =========================================================================
    // VERIFICACIÓN DE RESERVA CANCELADA (estaCancelada)
    // =========================================================================

    @Test
    void estaCancelada_cubreNuloNoExisteReservadaYCancelada() {
        assertFalse(service.estaCancelada(null));

        when(roomBookingRepository.findById(999L)).thenReturn(Optional.empty());
        assertFalse(service.estaCancelada(999L));

        ReservaSala reservada = new ReservaSala();
        reservada.setIdReserva(20L);
        reservada.setEstado(EstadoReservaSala.RESERVADA);
        when(roomBookingRepository.findById(20L)).thenReturn(Optional.of(reservada));
        assertFalse(service.estaCancelada(20L));

        ReservaSala cancelada = new ReservaSala();
        cancelada.setIdReserva(21L);
        cancelada.setEstado(EstadoReservaSala.CANCELADA);
        when(roomBookingRepository.findById(21L)).thenReturn(Optional.of(cancelada));
        assertTrue(service.estaCancelada(21L));
    }

    // =========================================================================
    // LISTAR IDS DE SALAS (listarIdsSalas)
    // =========================================================================

    @Test
    void listarIdsSalas_retornaIdsOrdenadosAlfabeticamente() {
        Sala sala2 = new Sala();
        sala2.setIdSala("SALA-2");
        Sala sala1 = new Sala();
        sala1.setIdSala("SALA-1");
        Sala sala3 = new Sala();
        sala3.setIdSala("SALA-3");

        when(salaRepository.findAll()).thenReturn(List.of(sala2, sala3, sala1));

        List<String> resultado = service.listarIdsSalas();

        assertEquals(List.of("SALA-1", "SALA-2", "SALA-3"), resultado);
        verify(salaRepository).findAll();
    }

    @Test
    void listarIdsSalas_cuandoNoHaySalas_retornaListaVacia() {
        when(salaRepository.findAll()).thenReturn(List.of());

        List<String> resultado = service.listarIdsSalas();

        assertTrue(resultado.isEmpty());
        verify(salaRepository).findAll();
    }

    // =========================================================================
    // LISTAR RESERVAS ACTIVAS POR SALA (listarReservasActivasPorSala)
    // =========================================================================

    @Test
    void listarReservasActivasPorSala_conIdSalaNuloOBlanco_retornaTodasLasActivas() {
        Sala sala1 = new Sala();
        sala1.setIdSala("SALA-1");
        Sala sala2 = new Sala();
        sala2.setIdSala("SALA-2");

        ReservaSala r1 = new ReservaSala();
        r1.setIdReserva(1L);
        r1.setSala(sala1);
        r1.setUsuario(docenteActivo);
        r1.setEstado(EstadoReservaSala.RESERVADA);

        ReservaSala r2 = new ReservaSala();
        r2.setIdReserva(2L);
        r2.setSala(sala2);
        r2.setUsuario(docenteActivo);
        r2.setEstado(EstadoReservaSala.EN_CURSO);

        ReservaSala rCancelada = new ReservaSala();
        rCancelada.setIdReserva(3L);
        rCancelada.setSala(sala1);
        rCancelada.setUsuario(docenteActivo);
        rCancelada.setEstado(EstadoReservaSala.CANCELADA);

        when(roomBookingRepository.findAll()).thenReturn(List.of(r1, r2, rCancelada));

        List<RoomBookingDto> conNulo = service.listarReservasActivasPorSala(null);
        List<RoomBookingDto> conBlanco = service.listarReservasActivasPorSala("   ");

        assertEquals(2, conNulo.size());
        assertEquals(2, conBlanco.size());
    }

    @Test
    void listarReservasActivasPorSala_filtraPorSalaIgnorandoMayusculasEspaciosYCanceladas() {
        Sala sala1 = new Sala();
        sala1.setIdSala("SALA-1");
        Sala sala2 = new Sala();
        sala2.setIdSala("SALA-2");

        ReservaSala activaSala1 = new ReservaSala();
        activaSala1.setIdReserva(10L);
        activaSala1.setSala(sala1);
        activaSala1.setUsuario(docenteActivo);
        activaSala1.setEstado(EstadoReservaSala.RESERVADA);

        ReservaSala canceladaSala1 = new ReservaSala();
        canceladaSala1.setIdReserva(11L);
        canceladaSala1.setSala(sala1);
        canceladaSala1.setUsuario(docenteActivo);
        canceladaSala1.setEstado(EstadoReservaSala.CANCELADA);

        ReservaSala activaSala2 = new ReservaSala();
        activaSala2.setIdReserva(12L);
        activaSala2.setSala(sala2);
        activaSala2.setUsuario(docenteActivo);
        activaSala2.setEstado(EstadoReservaSala.RESERVADA);

        when(roomBookingRepository.findAll()).thenReturn(List.of(activaSala1, canceladaSala1, activaSala2));

        List<RoomBookingDto> resultado = service.listarReservasActivasPorSala("  sala-1  ");

        assertEquals(1, resultado.size());
        assertEquals(10L, resultado.get(0).getIdReserva());
        assertEquals("SALA-1", resultado.get(0).getIdSala());
    }

    @Test
    void listarReservasActivasPorSala_cuandoSalaNoTieneReservas_retornaListaVacia() {
        Sala sala1 = new Sala();
        sala1.setIdSala("SALA-1");

        ReservaSala activaSala1 = new ReservaSala();
        activaSala1.setIdReserva(10L);
        activaSala1.setSala(sala1);
        activaSala1.setUsuario(docenteActivo);
        activaSala1.setEstado(EstadoReservaSala.RESERVADA);

        when(roomBookingRepository.findAll()).thenReturn(List.of(activaSala1));

        List<RoomBookingDto> resultado = service.listarReservasActivasPorSala("SALA-99");

        assertTrue(resultado.isEmpty());
    }
}