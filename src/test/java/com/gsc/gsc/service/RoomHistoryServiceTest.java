package com.gsc.gsc.service;

import com.gsc.gsc.dto.RoomHistoryEntryDto;
import com.gsc.gsc.model.AppUser;
import com.gsc.gsc.model.Computador;
import com.gsc.gsc.model.ReservaSala;
import com.gsc.gsc.model.Sala;
import com.gsc.gsc.model.Usuario;
import com.gsc.gsc.model.enums.CargoUsuario;
import com.gsc.gsc.model.enums.DisponibilidadComputador;
import com.gsc.gsc.model.enums.DisponibilidadSala;
import com.gsc.gsc.model.enums.EstadoReservaSala;
import com.gsc.gsc.repository.ComputadorRepository;
import com.gsc.gsc.repository.ReservaSalaRepository;
import com.gsc.gsc.repository.SalaRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DataJpaTest
@Import({RoomHistoryService.class, RoomStatusManager.class})
class RoomHistoryServiceTest {

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private RoomHistoryService roomHistoryService;

    @Test
    void ocultaDocumentoAMonitoresYLoIncluyeParaAdministradores() {
        crearReserva("1000000001", "Ana", "García", "Comentario inicial");

        List<RoomHistoryEntryDto> monitorEntries = roomHistoryService.buscar(null, null, null, null, false);
        List<RoomHistoryEntryDto> monitorDocumentSearch = roomHistoryService.buscar(
                null, "1000000001", null, null, false);
        List<RoomHistoryEntryDto> adminEntries = roomHistoryService.buscar(null, "1000000001", null, null, true);

        assertThat(monitorEntries).hasSize(1);
        assertThat(monitorEntries.get(0).getDocumento()).isNull();
        assertThat(monitorDocumentSearch).isEmpty();
        assertThat(adminEntries).hasSize(1);
        assertThat(adminEntries.get(0).getDocumento()).isEqualTo("1000000001");
    }

    @Test
    void rechazaEstadosNoPermitidosYTransicionesInvalidas() {
        Long id = crearReserva("1000000002", "Luis", "Pérez", "Comentario inicial");

        assertThatThrownBy(() -> roomHistoryService.actualizar(id, EstadoReservaSala.EN_CURSO, "Seguimiento"))
                .isInstanceOf(IllegalArgumentException.class);

        establecerEstado(id, EstadoReservaSala.EN_CURSO);
        assertThatThrownBy(() -> roomHistoryService.actualizar(id, EstadoReservaSala.CANCELADA, "Cancelación"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void cancelaReservaActivaYDejaLaSalaDisponible() {
        Long id = crearReserva("1000000003", "Sofía", "López", "Comentario inicial",
                LocalDate.now(), LocalTime.MIN, LocalTime.of(23, 59, 59));
        establecerDisponibilidadSala("SALA-1", DisponibilidadSala.OCUPADA);

        roomHistoryService.actualizar(id, EstadoReservaSala.CANCELADA, "Cancelada por el responsable");

        EstadoReservaSala estado = entityManager.createQuery(
                        "select r.estado from ReservaSala r where r.idReserva = :id", EstadoReservaSala.class)
                .setParameter("id", id)
                .getSingleResult();
        String comentarios = entityManager.createQuery(
                        "select r.comentarios from ReservaSala r where r.idReserva = :id", String.class)
                .setParameter("id", id)
                .getSingleResult();
        DisponibilidadSala disponibilidad = entityManager.createQuery(
                        "select s.disponibilidad from Sala s where s.idSala = 'SALA-1'", DisponibilidadSala.class)
                .getSingleResult();

        assertThat(estado).isEqualTo(EstadoReservaSala.CANCELADA);
        assertThat(comentarios).isEqualTo("Comentario inicial\nCancelada por el responsable");
        assertThat(disponibilidad).isEqualTo(DisponibilidadSala.DISPONIBLE);
    }

    @Test
    void cancelarReservaFuturaNoLiberaUnaSalaOcupada() {
        Long id = crearReserva("1000000008", "Nora", "Vega", null,
                LocalDate.now().plusDays(1), LocalTime.of(8, 0), LocalTime.of(9, 0));
        establecerDisponibilidadSala("SALA-1", DisponibilidadSala.OCUPADA);

        roomHistoryService.actualizar(id, EstadoReservaSala.CANCELADA, null);

        assertThat(obtenerDisponibilidadSala("SALA-1")).isEqualTo(DisponibilidadSala.OCUPADA);
    }

    @Test
    void cancelarReservaNoLiberaUnaSalaEnMantenimiento() {
        Long id = crearReserva("1000000009", "Iris", "Rojas", null,
                LocalDate.now(), LocalTime.MIN, LocalTime.of(23, 59, 59));
        establecerDisponibilidadSala("SALA-1", DisponibilidadSala.MANTENIMIENTO);

        roomHistoryService.actualizar(id, EstadoReservaSala.CANCELADA, null);

        assertThat(obtenerDisponibilidadSala("SALA-1")).isEqualTo(DisponibilidadSala.MANTENIMIENTO);
    }

    @Test
    void finalizaReservaEnCursoYDejaLaSalaDisponible() {
        Long id = crearReserva("1000000004", "Mateo", "Ruiz", null);
        establecerEstado(id, EstadoReservaSala.EN_CURSO);
        establecerDisponibilidadSala("SALA-1", DisponibilidadSala.OCUPADA);

        roomHistoryService.actualizar(id, EstadoReservaSala.FINALIZADA, null);

        EstadoReservaSala estado = entityManager.createQuery(
                        "select r.estado from ReservaSala r where r.idReserva = :id", EstadoReservaSala.class)
                .setParameter("id", id)
                .getSingleResult();
        DisponibilidadSala disponibilidad = entityManager.createQuery(
                        "select s.disponibilidad from Sala s where s.idSala = 'SALA-1'", DisponibilidadSala.class)
                .getSingleResult();

        assertThat(estado).isEqualTo(EstadoReservaSala.FINALIZADA);
        assertThat(disponibilidad).isEqualTo(DisponibilidadSala.DISPONIBLE);
    }

    @Test
    void alFinalizarProtegeSalaYComputadoresEnMantenimientoYLiberaLosDemas() {
        Long id = crearReserva("1000000010", "Pablo", "León", null);
        establecerEstado(id, EstadoReservaSala.EN_CURSO);
        establecerDisponibilidadSala("SALA-1", DisponibilidadSala.MANTENIMIENTO);
        crearComputador("SALA-1", 1, DisponibilidadComputador.OCUPADO);
        crearComputador("SALA-1", 2, DisponibilidadComputador.MANTENIMIENTO);

        roomHistoryService.actualizar(id, EstadoReservaSala.FINALIZADA, null);

        assertThat(obtenerDisponibilidadSala("SALA-1")).isEqualTo(DisponibilidadSala.MANTENIMIENTO);
        assertThat(obtenerDisponibilidadComputador("SALA-1", 1)).isEqualTo(DisponibilidadComputador.DISPONIBLE);
        assertThat(obtenerDisponibilidadComputador("SALA-1", 2)).isEqualTo(DisponibilidadComputador.MANTENIMIENTO);
    }

    @Test
    void noPermiteCambiarUnaReservaYaProcesada() {
        Long id = crearReserva("1000000005", "Valentina", "Díaz", null);
        establecerEstado(id, EstadoReservaSala.CANCELADA);

        assertThatThrownBy(() -> roomHistoryService.actualizar(id, EstadoReservaSala.FINALIZADA, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void filtraReservasPorFechaExacta() {
        crearReserva("1000000006", "Carlos", "Mora", null);
        crearReserva("1000000007", "Laura", "Ríos", null, LocalDate.of(2026, 12, 5));

        LocalDate fecha = LocalDate.of(2026, 12, 4);
        List<RoomHistoryEntryDto> resultadoMonitor = roomHistoryService.buscar(
                null, null, fecha, null, false);
        List<RoomHistoryEntryDto> resultadoAdministrador = roomHistoryService.buscar(
                null, null, fecha, null, true);

        assertThat(resultadoMonitor).hasSize(1);
        assertThat(resultadoMonitor.get(0).getFecha()).isEqualTo(fecha);
        assertThat(resultadoAdministrador).hasSize(1);
        assertThat(resultadoAdministrador.get(0).getFecha()).isEqualTo(fecha);
    }

    @Test
    void informaCuandoLaSalaAsociadaNoExiste() {
        ReservaSalaRepository reservaSalaRepository = mock(ReservaSalaRepository.class);
        SalaRepository salaRepository = mock(SalaRepository.class);
        ReservaSala reserva = new ReservaSala();
        Sala sala = new Sala();
        sala.setIdSala("SALA-INEXISTENTE");
        reserva.setSala(sala);
        when(reservaSalaRepository.findById(1L)).thenReturn(Optional.of(reserva));
        when(salaRepository.findById("SALA-INEXISTENTE")).thenReturn(Optional.empty());

        RoomHistoryService service = new RoomHistoryService(
                reservaSalaRepository, salaRepository, mock(ComputadorRepository.class), mock(RoomStatusManager.class));

        assertThatThrownBy(() -> service.actualizar(1L, EstadoReservaSala.CANCELADA, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("No existe la sala");
    }

    private Long crearReserva(String documento, String nombre, String apellido, String comentario) {
        return crearReserva(documento, nombre, apellido, comentario, LocalDate.of(2026, 12, 4));
    }

    private Long crearReserva(String documento, String nombre, String apellido, String comentario, LocalDate fecha) {
        return crearReserva(documento, nombre, apellido, comentario, fecha,
                LocalTime.of(8, 0), LocalTime.of(9, 0));
    }

    private Long crearReserva(String documento, String nombre, String apellido, String comentario,
                              LocalDate fecha, LocalTime horaInicio, LocalTime horaFin) {
        AppUser appUser = new AppUser();
        appUser.setUsername("responsable-" + documento);
        appUser.setPassword("password");
        appUser.setRole("USER");
        entityManager.persist(appUser);

        Sala sala = entityManager.find(Sala.class, "SALA-1");
        if (sala == null) {
            sala = new Sala();
            sala.setIdSala("SALA-1");
            sala.setDisponibilidad(DisponibilidadSala.DISPONIBLE);
            sala.setResponsable(appUser);
            entityManager.persist(sala);
        }

        Usuario usuario = new Usuario();
        usuario.setSerialIdentidad(documento);
        usuario.setNombre(nombre);
        usuario.setApellido(apellido);
        usuario.setActivo(true);
        usuario.setCargo(CargoUsuario.values()[0]);
        entityManager.persist(usuario);

        ReservaSala reserva = new ReservaSala();
        reserva.setSala(sala);
        reserva.setUsuario(usuario);
        reserva.setFecha(fecha);
        reserva.setHoraInicio(horaInicio);
        reserva.setHoraFin(horaFin);
        reserva.setComentarios(comentario);
        entityManager.persist(reserva);
        entityManager.flush();
        return reserva.getIdReserva();
    }

    private void establecerEstado(Long id, EstadoReservaSala estado) {
        entityManager.createNativeQuery("update reserva_sala set estado_reserva = :estado where id_reserva = :id")
                .setParameter("estado", estado.name())
                .setParameter("id", id)
                .executeUpdate();
        entityManager.flush();
        entityManager.clear();
    }

    private void establecerDisponibilidadSala(String idSala, DisponibilidadSala disponibilidad) {
        entityManager.createQuery("update Sala s set s.disponibilidad = :disponibilidad where s.idSala = :idSala")
                .setParameter("disponibilidad", disponibilidad)
                .setParameter("idSala", idSala)
                .executeUpdate();
        entityManager.flush();
        entityManager.clear();
    }

    private DisponibilidadSala obtenerDisponibilidadSala(String idSala) {
        return entityManager.createQuery(
                        "select s.disponibilidad from Sala s where s.idSala = :idSala", DisponibilidadSala.class)
                .setParameter("idSala", idSala)
                .getSingleResult();
    }

    private void crearComputador(String idSala, int numero, DisponibilidadComputador disponibilidad) {
        Computador computador = new Computador();
        computador.setNumComputador(numero);
        computador.setSala(entityManager.find(Sala.class, idSala));
        computador.setDisponibilidad(disponibilidad);
        entityManager.persist(computador);
        entityManager.flush();
    }

    private DisponibilidadComputador obtenerDisponibilidadComputador(String idSala, int numero) {
        return entityManager.createQuery(
                        "select c.disponibilidad from Computador c "
                                + "where c.sala.idSala = :idSala and c.numComputador = :numero",
                        DisponibilidadComputador.class)
                .setParameter("idSala", idSala)
                .setParameter("numero", numero)
                .getSingleResult();
    }
    @Test
    void obtieneSalasOrdenadasYLiberaSalaSiSeCancelaDentroDeLosCincoMinutosPrevios() {
        Long id = crearReserva("1000000011", "Elena", "Castro", null,
                LocalDate.now(), LocalTime.now().plusMinutes(3), LocalTime.now().plusHours(1));
        establecerDisponibilidadSala("SALA-1", DisponibilidadSala.OCUPADA);

        assertThat(roomHistoryService.obtenerSalas()).containsExactly("SALA-1");

        roomHistoryService.actualizar(id, EstadoReservaSala.CANCELADA, "Cancelada 3 min antes");

        assertThat(obtenerDisponibilidadSala("SALA-1")).isEqualTo(DisponibilidadSala.DISPONIBLE);
    }

}