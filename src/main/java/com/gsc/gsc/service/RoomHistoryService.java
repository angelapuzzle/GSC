package com.gsc.gsc.service;

import com.gsc.gsc.dto.RoomHistoryEntryDto;
import com.gsc.gsc.model.ReservaSala;
import com.gsc.gsc.model.enums.EstadoReservaSala;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
public class RoomHistoryService {

    @PersistenceContext
    private EntityManager entityManager;

    @Transactional(readOnly = true)
    public List<RoomHistoryEntryDto> buscar(String sala, String responsable, LocalDate fecha,
                                            EstadoReservaSala estado, boolean administrador) {
        String selection = administrador
                ? "new com.gsc.gsc.dto.RoomHistoryEntryDto(r.idReserva, s.idSala, "
                    + "concat(u.nombre, concat(' ', u.apellido)), u.serialIdentidad, "
                    + "r.fecha, r.horaInicio, r.horaFin, r.estado, r.comentarios)"
                : "new com.gsc.gsc.dto.RoomHistoryEntryDto(r.idReserva, s.idSala, "
                    + "concat(u.nombre, concat(' ', u.apellido)), r.fecha, r.horaInicio, "
                    + "r.horaFin, r.estado, r.comentarios)";

        String jpql = "select " + selection
                + " from ReservaSala r join r.sala s join r.usuario u"
                + " where (:sala = '' or lower(s.idSala) like lower(concat('%', :sala, '%')))"
                + " and (:fecha is null or r.fecha = :fecha)"
                + " and (:estado is null or r.estado = :estado)"
                + " and (:responsable = '' or lower(concat(u.nombre, concat(' ', u.apellido)))"
                + " like lower(concat('%', :responsable, '%'))"
                + (administrador
                    ? " or lower(u.serialIdentidad) like lower(concat('%', :responsable, '%'))"
                    : "")
                + ") order by r.fecha desc, r.horaInicio desc";

        TypedQuery<RoomHistoryEntryDto> query = entityManager.createQuery(jpql, RoomHistoryEntryDto.class);
        query.setParameter("sala", normalizar(sala));
        query.setParameter("responsable", normalizar(responsable));
        query.setParameter("fecha", fecha);
        query.setParameter("estado", estado);
        return query.getResultList();
    }

    @Transactional(readOnly = true)
    public List<String> obtenerSalas() {
        return entityManager.createQuery("select s.idSala from Sala s order by s.idSala", String.class)
                .getResultList();
    }

    @Transactional
    public void actualizar(Long id, EstadoReservaSala estado, String comentario) {
        ReservaSala reserva = entityManager.find(ReservaSala.class, id);
        if (reserva == null) {
            throw new IllegalArgumentException("No existe un registro de historial con el ID " + id + ".");
        }

        String comentarioNuevo = comentario == null ? "" : comentario.strip();
        String comentarios = reserva.getComentarios();
        if (!comentarioNuevo.isEmpty()) {
            comentarios = comentarios == null || comentarios.isBlank()
                    ? comentarioNuevo
                    : comentarios + "\n" + comentarioNuevo;
        }

        entityManager.createQuery("update ReservaSala r set r.estado = :estado, r.comentarios = :comentarios"
                        + " where r.idReserva = :id")
                .setParameter("estado", estado)
                .setParameter("comentarios", comentarios)
                .setParameter("id", id)
                .executeUpdate();
    }

    private String normalizar(String valor) {
        return valor == null ? "" : valor.strip();
    }
}