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

    @Test
    void haySobrelapamiento_detectaCruceEIgnoraMismaReserva() {
        ReservaSala choque = new ReservaSala();
        choque.setIdReserva(50L);
        choque.setHoraInicio(LocalTime.of(10, 0));
        choque.setHoraFin(LocalTime.of(12, 0));

        when(roomBookingRepository.findBySala_IdSalaAndFecha("SALA-101", dtoValido.getFecha()))
                .thenReturn(List.of(choque));

        assertTrue(service.haySobrelapamiento(
                "SALA-101", dtoValido.getFecha(),
                LocalTime.of(9, 0), LocalTime.of(11, 0), null));

        assertFalse(service.haySobrelapamiento(
                "SALA-101", dtoValido.getFecha(),
                LocalTime.of(9, 0), LocalTime.of(11, 0), 50L));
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
}