package com.gsc.gsc.service;

import com.gsc.gsc.dto.RoomHistoryEntryDto;
import com.gsc.gsc.model.AppUser;
import com.gsc.gsc.model.ReservaSala;
import com.gsc.gsc.model.Sala;
import com.gsc.gsc.model.Usuario;
import com.gsc.gsc.model.enums.CargoUsuario;
import com.gsc.gsc.model.enums.DisponibilidadSala;
import com.gsc.gsc.model.enums.EstadoReservaSala;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import(RoomHistoryService.class)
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
    void actualizaEstadoYAgregaComentarioSinEliminarElAnterior() {
        Long id = crearReserva("1000000002", "Luis", "Pérez", "Comentario inicial");

        roomHistoryService.actualizar(id, EstadoReservaSala.EN_CURSO, "Seguimiento realizado");

        EstadoReservaSala estado = entityManager.createQuery(
                        "select r.estado from ReservaSala r where r.idReserva = :id", EstadoReservaSala.class)
                .setParameter("id", id)
                .getSingleResult();
        String comentarios = entityManager.createQuery(
                        "select r.comentarios from ReservaSala r where r.idReserva = :id", String.class)
                .setParameter("id", id)
                .getSingleResult();

        assertThat(estado).isEqualTo(EstadoReservaSala.EN_CURSO);
        assertThat(comentarios).isEqualTo("Comentario inicial\nSeguimiento realizado");
    }

    private Long crearReserva(String documento, String nombre, String apellido, String comentario) {
        AppUser appUser = new AppUser();
        appUser.setUsername("responsable-" + documento);
        appUser.setPassword("password");
        appUser.setRole("USER");
        entityManager.persist(appUser);

        Sala sala = new Sala();
        sala.setIdSala("SALA-1");
        sala.setDisponibilidad(DisponibilidadSala.DISPONIBLE);
        sala.setResponsable(appUser);
        entityManager.persist(sala);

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
        reserva.setFecha(LocalDate.of(2026, 12, 4));
        reserva.setHoraInicio(LocalTime.of(8, 0));
        reserva.setHoraFin(LocalTime.of(9, 0));
        reserva.setComentarios(comentario);
        entityManager.persist(reserva);
        entityManager.flush();
        return reserva.getIdReserva();
    }
}