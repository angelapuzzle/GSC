package com.gsc.gsc.service;

import com.gsc.gsc.dto.AsignacionPcDto;
import com.gsc.gsc.model.AppUser;
import com.gsc.gsc.model.Computador;
import com.gsc.gsc.model.ComputadorId;
import com.gsc.gsc.model.ReservaComputador;
import com.gsc.gsc.model.ReservaSala;
import com.gsc.gsc.model.Sala;
import com.gsc.gsc.model.Usuario;
import com.gsc.gsc.model.enums.DisponibilidadComputador;
import com.gsc.gsc.model.enums.DisponibilidadSala;
import com.gsc.gsc.model.enums.EstadoReservaSala;
import com.gsc.gsc.repository.ComputadorRepository;
import com.gsc.gsc.repository.ReservaComputadorRepository;
import com.gsc.gsc.repository.ReservaSalaRepository;
import com.gsc.gsc.repository.SalaRepository;
import com.gsc.gsc.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RoomStatusManagerTest {

    @Mock private ComputadorRepository computadorRepository;
    @Mock private UsuarioRepository usuarioRepository;
    @Mock private ReservaComputadorRepository reservaComputadorRepository;
    @Mock private SalaRepository salaRepository;
    @Mock private ReservaSalaRepository reservaSalaRepository;

    @InjectMocks
    private RoomStatusManager roomStatusManager;

    private Sala sala;
    private Computador pc;
    private Usuario docente;

    @BeforeEach
    void setUp() {
        sala = new Sala();
        sala.setIdSala("SALA-201");
        sala.setDisponibilidad(DisponibilidadSala.DISPONIBLE);

        pc = new Computador();
        pc.setSala(sala);
        pc.setNumComputador(4);
        pc.setDisponibilidad(DisponibilidadComputador.DISPONIBLE);

        docente = crearUsuario("79845120", true);
    }

    private Usuario crearUsuario(String serial, boolean activo) {
        Usuario u = new Usuario();
        u.setSerialIdentidad(serial);
        u.setActivo(activo);
        return u;
    }

    private ReservaSala crearReservaSala(EstadoReservaSala estado, LocalTime horaInicio, Set<String> invitados) {
        ReservaSala reserva = new ReservaSala();
        reserva.setSala(sala);
        reserva.setUsuario(docente);
        reserva.setEstado(estado);
        reserva.setHoraInicio(horaInicio);
        reserva.setSerialesInvitados(invitados);
        return reserva;
    }

    private AsignacionPcDto crearSolicitud(String accion, String documento) {
        AsignacionPcDto dto = new AsignacionPcDto();
        dto.setTipoAccion(accion);
        dto.setDocumento(documento);
        dto.setEquipoSeleccionado("SALA-201::SEP::4");
        return dto;
    }

    private void configurarContextoSala(Optional<ReservaSala> reservaSalaOpt) {
        when(computadorRepository.findById(any(ComputadorId.class))).thenReturn(Optional.of(pc));
        when(reservaSalaRepository.findBySala_IdSalaAndFechaAndHoraInicioLessThanEqualAndHoraFinGreaterThanAndEstadoIn(
                eq("SALA-201"), any(LocalDate.class), any(LocalTime.class), any(LocalTime.class), any()))
                .thenReturn(reservaSalaOpt);
    }

    @Test
    void noPermiteIngresarInvitadoSiAunNoLlegaDocente() {
        ReservaSala reserva = crearReservaSala(EstadoReservaSala.RESERVADA, LocalTime.now().minusMinutes(5), Set.of("20231045"));
        configurarContextoSala(Optional.of(reserva));

        assertEquals("esperando_responsable", roomStatusManager.procesarIngresoOSalida(crearSolicitud("INGRESO", "20231045")));
        assertEquals(DisponibilidadComputador.DISPONIBLE, pc.getDisponibilidad());
    }

    @Test
    void noHabilitaSalaAntesDeLaHoraProgramada() {
        ReservaSala reserva = crearReservaSala(EstadoReservaSala.RESERVADA, LocalTime.MAX, Set.of());
        configurarContextoSala(Optional.of(reserva));

        assertEquals("esperando_responsable", roomStatusManager.procesarIngresoOSalida(crearSolicitud("INGRESO", "79845120")));
        assertEquals(EstadoReservaSala.RESERVADA, reserva.getEstado());
    }

    @Test
    void habilitaReservaYOcupaSalaCuandoLlegaElDocente() {
        ReservaSala reserva = crearReservaSala(EstadoReservaSala.RESERVADA, LocalTime.MIN, Set.of());
        configurarContextoSala(Optional.of(reserva));
        when(usuarioRepository.findById("79845120")).thenReturn(Optional.of(docente));

        assertEquals("bienvenido", roomStatusManager.procesarIngresoOSalida(crearSolicitud("INGRESO", "79845120")));
        assertEquals(EstadoReservaSala.EN_CURSO, reserva.getEstado());
        assertEquals(DisponibilidadSala.OCUPADA, sala.getDisponibilidad());
        assertEquals(DisponibilidadComputador.OCUPADO, pc.getDisponibilidad());
    }

    @Test
    void permiteIngresoDeInvitadoExternoSinRegistrarloEnUsuarios() {
        ReservaSala reserva = crearReservaSala(EstadoReservaSala.EN_CURSO, LocalTime.now().minusMinutes(15), Set.of("1018492310"));
        configurarContextoSala(Optional.of(reserva));
        when(usuarioRepository.findById("1018492310")).thenReturn(Optional.empty());

        assertEquals("bienvenido", roomStatusManager.procesarIngresoOSalida(crearSolicitud("INGRESO", "1018492310")));
        assertEquals(DisponibilidadComputador.OCUPADO, pc.getDisponibilidad());
        verify(usuarioRepository, never()).save(any());
        Computador otroPc = new Computador();
        otroPc.setSala(sala);
        otroPc.setNumComputador(5);
        otroPc.setDisponibilidad(DisponibilidadComputador.DISPONIBLE);
        when(computadorRepository.findById(new ComputadorId("SALA-201", 5))).thenReturn(Optional.of(otroPc));

        AsignacionPcDto segundoIngreso = new AsignacionPcDto();
        segundoIngreso.setTipoAccion("INGRESO");
        segundoIngreso.setDocumento("1018492310");
        segundoIngreso.setEquipoSeleccionado("SALA-201::SEP::5");

        assertEquals("no_admitido", roomStatusManager.procesarIngresoOSalida(segundoIngreso));
        assertEquals(DisponibilidadComputador.DISPONIBLE, otroPc.getDisponibilidad());

    }
    @Test
    void rechazaPersonaQueNoEstaEnLaListaDeInvitados() {
        ReservaSala reserva = crearReservaSala(EstadoReservaSala.EN_CURSO, LocalTime.now().minusMinutes(10), Set.of("20231045"));
        configurarContextoSala(Optional.of(reserva));

        assertEquals("no_invitado", roomStatusManager.procesarIngresoOSalida(crearSolicitud("INGRESO", "1032456789")));
        assertEquals(DisponibilidadComputador.DISPONIBLE, pc.getDisponibilidad());
    }

    @Test
    void asignaEquipoEnSalaLibreAEstudianteActivo() {
        Usuario estudiante = crearUsuario("20241088", true);
        configurarContextoSala(Optional.empty());
        when(usuarioRepository.findById("20241088")).thenReturn(Optional.of(estudiante));
        when(reservaComputadorRepository.existsByUsuarioAndHoraFinIsNull(estudiante)).thenReturn(false);

        assertEquals("bienvenido", roomStatusManager.procesarIngresoOSalida(crearSolicitud("INGRESO", "20241088")));
        assertEquals(DisponibilidadComputador.OCUPADO, pc.getDisponibilidad());
        verify(reservaComputadorRepository).save(any(ReservaComputador.class));
    }

    @Test
    void rechazaIngresoDeUsuarioInactivoONoRegistradoEnSalaLibre() {
        Usuario inactivo = crearUsuario("20201012", false);
        configurarContextoSala(Optional.empty());
        when(usuarioRepository.findById("20201012")).thenReturn(Optional.of(inactivo));
        assertEquals("no_admitido", roomStatusManager.procesarIngresoOSalida(crearSolicitud("INGRESO", "20201012")));

        when(usuarioRepository.findById("99999999")).thenReturn(Optional.empty());
        assertEquals("no_admitido", roomStatusManager.procesarIngresoOSalida(crearSolicitud("INGRESO", "99999999")));
    }

    @Test
    void rechazaIngresoSiUsuarioYaTieneOtroEquipoEnUso() {
        Usuario estudiante = crearUsuario("20241090", true);
        when(computadorRepository.findById(any(ComputadorId.class))).thenReturn(Optional.of(pc));
        when(usuarioRepository.findById("20241090")).thenReturn(Optional.of(estudiante));
        when(reservaComputadorRepository.existsByUsuarioAndHoraFinIsNull(estudiante)).thenReturn(true);

        assertEquals("no_admitido", roomStatusManager.procesarIngresoOSalida(crearSolicitud("INGRESO", "20241090")));
    }

    @Test
    void rechazaIngresoCuandoElEquipoSeleccionadoEstaOcupado() {
        pc.setDisponibilidad(DisponibilidadComputador.OCUPADO);
        configurarContextoSala(Optional.empty());

        assertEquals("no_admitido", roomStatusManager.procesarIngresoOSalida(crearSolicitud("INGRESO", "20241088")));
    }

    @Test
    void registraSalidaIndividualYLiberaComputador() {
        pc.setDisponibilidad(DisponibilidadComputador.OCUPADO);
        Usuario estudiante = crearUsuario("20241088", true);
        ReservaComputador reservaPc = new ReservaComputador();
        reservaPc.setComputador(pc);
        reservaPc.setUsuario(estudiante);

        configurarContextoSala(Optional.empty());
        when(usuarioRepository.findById("20241088")).thenReturn(Optional.of(estudiante));
        when(reservaComputadorRepository.findByUsuarioAndComputadorAndHoraFinIsNull(estudiante, pc))
                .thenReturn(Optional.of(reservaPc));

        assertEquals("salida_registrada", roomStatusManager.procesarIngresoOSalida(crearSolicitud("SALIDA", "20241088")));
        assertEquals(DisponibilidadComputador.DISPONIBLE, pc.getDisponibilidad());
        assertNotNull(reservaPc.getHoraFin());
    }

    @Test
    void salidaDeInvitadoNoFinalizaLaReservaDeLaSala() {
        pc.setDisponibilidad(DisponibilidadComputador.OCUPADO);
        Usuario invitado = crearUsuario("20231045", true);
        ReservaComputador reservaInvitado = new ReservaComputador();
        reservaInvitado.setComputador(pc);
        reservaInvitado.setUsuario(invitado);

        ReservaSala reservaSala = crearReservaSala(EstadoReservaSala.EN_CURSO, LocalTime.now().minusMinutes(25), Set.of("20231045"));
        configurarContextoSala(Optional.of(reservaSala));
        when(usuarioRepository.findById("20231045")).thenReturn(Optional.of(invitado));
        when(reservaComputadorRepository.findByUsuarioAndComputadorAndHoraFinIsNull(invitado, pc))
                .thenReturn(Optional.of(reservaInvitado));

        assertEquals("salida_registrada", roomStatusManager.procesarIngresoOSalida(crearSolicitud("SALIDA", "20231045")));
        assertEquals(EstadoReservaSala.EN_CURSO, reservaSala.getEstado());
    }

    @Test
    void salidaDelDocenteFinalizaReservaYLiberarTodosLosEquiposDeLaSala() {
        sala.setDisponibilidad(DisponibilidadSala.OCUPADA);
        pc.setDisponibilidad(DisponibilidadComputador.OCUPADO);

        ReservaSala reservaSala = crearReservaSala(EstadoReservaSala.EN_CURSO, LocalTime.now().minusMinutes(40), Set.of());
        ReservaComputador reservaDocente = new ReservaComputador();
        reservaDocente.setComputador(pc);
        reservaDocente.setUsuario(docente);

        Computador equipoEstudiante = new Computador();
        equipoEstudiante.setSala(sala);
        equipoEstudiante.setNumComputador(7);
        equipoEstudiante.setDisponibilidad(DisponibilidadComputador.OCUPADO);

        configurarContextoSala(Optional.of(reservaSala));
        when(usuarioRepository.findById("79845120")).thenReturn(Optional.of(docente));
        when(reservaComputadorRepository.findByUsuarioAndComputadorAndHoraFinIsNull(docente, pc))
                .thenReturn(Optional.of(reservaDocente));
        when(computadorRepository.findBySalaIdSalaAndDisponibilidadOrderByNumComputadorAsc(
                "SALA-201", DisponibilidadComputador.OCUPADO)).thenReturn(List.of(equipoEstudiante));

        assertEquals("salida_registrada", roomStatusManager.procesarIngresoOSalida(crearSolicitud("SALIDA", "79845120")));
        assertEquals(EstadoReservaSala.FINALIZADA, reservaSala.getEstado());
        assertEquals(DisponibilidadSala.DISPONIBLE, sala.getDisponibilidad());
        assertEquals(DisponibilidadComputador.DISPONIBLE, equipoEstudiante.getDisponibilidad());
    }

    @Test
    void noRegistraSalidaSiUsuarioNoTieneSesionActivaONoExiste() {
        Usuario estudiante = crearUsuario("20241088", true);
        configurarContextoSala(Optional.empty());
        when(usuarioRepository.findById("20241088")).thenReturn(Optional.of(estudiante));
        when(reservaComputadorRepository.findByUsuarioAndComputadorAndHoraFinIsNull(estudiante, pc))
                .thenReturn(Optional.empty());
        assertEquals("salida_no_registrada", roomStatusManager.procesarIngresoOSalida(crearSolicitud("SALIDA", "20241088")));

        when(usuarioRepository.findById("")).thenReturn(Optional.empty());
        assertEquals("salida_no_registrada", roomStatusManager.procesarIngresoOSalida(crearSolicitud("SALIDA", null)));
    }

    @Test
    void validaFormatoDeEquipoYTipoDeAccion() {
        AsignacionPcDto formatoInvalidoIngreso = new AsignacionPcDto();
        formatoInvalidoIngreso.setTipoAccion("INGRESO");
        formatoInvalidoIngreso.setEquipoSeleccionado("SALA-201-4");
        assertEquals("no_admitido", roomStatusManager.procesarIngresoOSalida(formatoInvalidoIngreso));

        AsignacionPcDto equipoNuloSalida = new AsignacionPcDto();
        equipoNuloSalida.setTipoAccion("SALIDA");
        equipoNuloSalida.setEquipoSeleccionado(null);
        assertEquals("salida_no_registrada", roomStatusManager.procesarIngresoOSalida(equipoNuloSalida));

        when(computadorRepository.findById(any(ComputadorId.class))).thenReturn(Optional.empty());
        assertEquals("no_admitido", roomStatusManager.procesarIngresoOSalida(crearSolicitud("INGRESO", "20241088")));
        assertEquals("salida_no_registrada", roomStatusManager.procesarIngresoOSalida(crearSolicitud("SALIDA", "20241088")));

        when(computadorRepository.findById(any(ComputadorId.class))).thenReturn(Optional.of(pc));
        assertEquals("no_admitido", roomStatusManager.procesarIngresoOSalida(crearSolicitud("CONSULTA", "20241088")));
    }

    @Test
    void cambiarEstadoComputadorCierraReservaActivaSiEstabaOcupado() {
        pc.setDisponibilidad(DisponibilidadComputador.OCUPADO);
        ReservaComputador reservaActiva = new ReservaComputador();
        reservaActiva.setComputador(pc);

        when(computadorRepository.findById(new ComputadorId("SALA-201", 4))).thenReturn(Optional.of(pc));
        when(reservaComputadorRepository.findByComputadorAndHoraFinIsNull(pc)).thenReturn(Optional.of(reservaActiva));

        roomStatusManager.cambiarEstadoComputador("SALA-201", 4, DisponibilidadComputador.MANTENIMIENTO);

        assertEquals(DisponibilidadComputador.MANTENIMIENTO, pc.getDisponibilidad());
        assertNotNull(reservaActiva.getHoraFin());
    }



    @Test
    void tareaProgramadaBloqueaSalasProximasYLiberaReservasVencidas() {
        ReservaSala proxima = crearReservaSala(EstadoReservaSala.RESERVADA, LocalTime.now().plusMinutes(3), Set.of());
        pc.setDisponibilidad(DisponibilidadComputador.OCUPADO);
        ReservaComputador reservaPc = new ReservaComputador();

        Sala salaVencida = new Sala();
        salaVencida.setIdSala("SALA-305");
        salaVencida.setDisponibilidad(DisponibilidadSala.OCUPADA);
        ReservaSala terminada = new ReservaSala();
        terminada.setSala(salaVencida);
        terminada.setEstado(EstadoReservaSala.EN_CURSO);

        when(reservaSalaRepository.findByFechaAndHoraInicioLessThanEqualAndHoraFinGreaterThanAndEstado(
                any(LocalDate.class), any(LocalTime.class), any(LocalTime.class), eq(EstadoReservaSala.RESERVADA)))
                .thenReturn(List.of(proxima));
        when(reservaSalaRepository.findByFechaAndHoraFinLessThanEqualAndEstadoIn(
                any(LocalDate.class), any(LocalTime.class), any()))
                .thenReturn(List.of(terminada));
        when(computadorRepository.findBySalaIdSalaAndDisponibilidadOrderByNumComputadorAsc(
                "SALA-201", DisponibilidadComputador.OCUPADO)).thenReturn(List.of(pc));
        when(reservaComputadorRepository.findByComputadorAndHoraFinIsNull(pc)).thenReturn(Optional.of(reservaPc));

        roomStatusManager.actualizarEstadoReservasPorTiempo();

        assertEquals(DisponibilidadSala.OCUPADA, sala.getDisponibilidad());
        assertEquals(EstadoReservaSala.FINALIZADA, terminada.getEstado());
        assertEquals(DisponibilidadSala.DISPONIBLE, salaVencida.getDisponibilidad());
        assertNotNull(reservaPc.getHoraFin());
    }

    @Test
    void consultasDeSalasYConteoDeEquiposPorEstado() {
        when(salaRepository.findAll()).thenReturn(List.of(sala));
        assertEquals(1, roomStatusManager.obtenerTodasLasSalas().size());

        when(computadorRepository.findBySalaIdSalaOrderByNumComputadorAsc("SALA-201")).thenReturn(List.of(pc));
        assertEquals(1, roomStatusManager.obtenerEquiposPorSala("SALA-201").size());

        when(computadorRepository.findByDisponibilidadNotOrderBySalaIdSalaAscNumComputadorAsc(
                DisponibilidadComputador.MANTENIMIENTO)).thenReturn(List.of(pc));
        assertEquals(1, roomStatusManager.obtenerEquiposSinMantenimiento().size());

        AppUser coordinador = new AppUser();
        when(salaRepository.findByResponsable(coordinador)).thenReturn(Optional.of(sala));
        when(computadorRepository.findBySalaIdSalaAndDisponibilidadOrderByNumComputadorAsc(
                "SALA-201", DisponibilidadComputador.DISPONIBLE)).thenReturn(List.of(pc));

        List<Computador> disponibles = roomStatusManager.obtenerEquiposDeSalaActualPorEstado(
                coordinador, DisponibilidadComputador.DISPONIBLE);
        assertEquals(1L, roomStatusManager.contarPorEstado(disponibles, DisponibilidadComputador.DISPONIBLE));
        assertEquals(0L, roomStatusManager.contarPorEstado(disponibles, DisponibilidadComputador.OCUPADO));

        AppUser auxAdmin = new AppUser();
        when(salaRepository.findByResponsable(auxAdmin)).thenReturn(Optional.empty());
        when(computadorRepository.findByDisponibilidadOrderBySalaIdSalaAscNumComputadorAsc(
                DisponibilidadComputador.DISPONIBLE)).thenReturn(List.of(pc));
        assertEquals(1, roomStatusManager.obtenerEquiposDeSalaActualPorEstado(
                auxAdmin, DisponibilidadComputador.DISPONIBLE).size());
    }
    @Test
    void salidaDeInvitadoExternoSoloLiberaElEquipoQueOcupo() {
        ReservaSala reservaSala = crearReservaSala(
                EstadoReservaSala.EN_CURSO,
                LocalTime.now().minusMinutes(15),
                Set.of("1018492310", "20231045")
        );
        configurarContextoSala(Optional.of(reservaSala));
        when(usuarioRepository.findById("1018492310")).thenReturn(Optional.empty());
        when(usuarioRepository.findById("20231045")).thenReturn(Optional.empty());

        assertEquals("bienvenido", roomStatusManager.procesarIngresoOSalida(crearSolicitud("INGRESO", "1018492310")));
        assertEquals(DisponibilidadComputador.OCUPADO, pc.getDisponibilidad());

        assertEquals("salida_no_registrada", roomStatusManager.procesarIngresoOSalida(crearSolicitud("SALIDA", "20231045")));
        assertEquals(DisponibilidadComputador.OCUPADO, pc.getDisponibilidad());

        assertEquals("salida_registrada", roomStatusManager.procesarIngresoOSalida(crearSolicitud("SALIDA", "1018492310")));
        assertEquals(DisponibilidadComputador.DISPONIBLE, pc.getDisponibilidad());
    }

    @Test
    void noCambiaEstadoDeComputadorSiLaSalaEstaEnMantenimiento() {
        sala.setDisponibilidad(DisponibilidadSala.MANTENIMIENTO);
        when(computadorRepository.findById(new ComputadorId("SALA-201", 4))).thenReturn(Optional.of(pc));

        roomStatusManager.cambiarEstadoComputador("SALA-201", 4, DisponibilidadComputador.OCUPADO);

        assertEquals(DisponibilidadComputador.DISPONIBLE, pc.getDisponibilidad());
        verify(computadorRepository, never()).save(any());
    }

    @Test
    void ponerSalaEnMantenimientoCierraSesionesYPermiteReingresoDeInvitadoAlHabilitar() {
        ReservaSala reservaSala = crearReservaSala(EstadoReservaSala.EN_CURSO, LocalTime.now().minusMinutes(10), Set.of("1018492310"));
        configurarContextoSala(Optional.of(reservaSala));
        when(usuarioRepository.findById("1018492310")).thenReturn(Optional.empty());
        assertEquals("bienvenido", roomStatusManager.procesarIngresoOSalida(crearSolicitud("INGRESO", "1018492310")));

        ReservaComputador reservaActiva = new ReservaComputador();
        reservaActiva.setComputador(pc);

        Computador pcLibre = new Computador();
        pcLibre.setSala(sala);
        pcLibre.setNumComputador(5);
        pcLibre.setDisponibilidad(DisponibilidadComputador.DISPONIBLE);

        when(salaRepository.findById("SALA-201")).thenReturn(Optional.of(sala));
        when(computadorRepository.findBySalaIdSalaOrderByNumComputadorAsc("SALA-201"))
                .thenReturn(List.of(pc, pcLibre));
        when(reservaComputadorRepository.findByComputadorAndHoraFinIsNull(pc))
                .thenReturn(Optional.of(reservaActiva));

        roomStatusManager.cambiarEstadoSala("SALA-201", DisponibilidadSala.MANTENIMIENTO);

        assertEquals(DisponibilidadSala.MANTENIMIENTO, sala.getDisponibilidad());
        assertEquals(DisponibilidadComputador.MANTENIMIENTO, pc.getDisponibilidad());
        assertEquals(DisponibilidadComputador.MANTENIMIENTO, pcLibre.getDisponibilidad());
        assertNotNull(reservaActiva.getHoraFin());

        roomStatusManager.cambiarEstadoSala("SALA-201", DisponibilidadSala.DISPONIBLE);
        assertEquals("bienvenido", roomStatusManager.procesarIngresoOSalida(crearSolicitud("INGRESO", "1018492310")));
    }

    @Test
    void habilitarSalaDisponibleReactivaEquiposQueEstabanEnMantenimiento() {
        sala.setDisponibilidad(DisponibilidadSala.MANTENIMIENTO);
        pc.setDisponibilidad(DisponibilidadComputador.MANTENIMIENTO);

        Computador pcOcupado = new Computador();
        pcOcupado.setSala(sala);
        pcOcupado.setNumComputador(5);
        pcOcupado.setDisponibilidad(DisponibilidadComputador.OCUPADO);

        when(salaRepository.findById("SALA-201")).thenReturn(Optional.of(sala));
        when(computadorRepository.findBySalaIdSalaOrderByNumComputadorAsc("SALA-201"))
                .thenReturn(List.of(pc, pcOcupado));

        roomStatusManager.cambiarEstadoSala("SALA-201", DisponibilidadSala.DISPONIBLE);

        assertEquals(DisponibilidadSala.DISPONIBLE, sala.getDisponibilidad());
        assertEquals(DisponibilidadComputador.DISPONIBLE, pc.getDisponibilidad());
        assertEquals(DisponibilidadComputador.OCUPADO, pcOcupado.getDisponibilidad());
    }

    @Test
    void rechazaSalidaDePersonaNoInvitadaEnReservaDeSala() {
        pc.setDisponibilidad(DisponibilidadComputador.OCUPADO);
        ReservaSala reservaSala = crearReservaSala(
                EstadoReservaSala.EN_CURSO,
                LocalTime.now().minusMinutes(15),
                Set.of("1018492310")
        );
        configurarContextoSala(Optional.of(reservaSala));
        when(usuarioRepository.findById("99999999")).thenReturn(Optional.empty());

        String respuesta = roomStatusManager.procesarIngresoOSalida(crearSolicitud("SALIDA", "99999999"));

        assertEquals("salida_no_registrada", respuesta);
        assertEquals(DisponibilidadComputador.OCUPADO, pc.getDisponibilidad());
    }


}
