package com.gsc.gsc.repository;

import com.gsc.gsc.dto.RoomHistoryEntryDto;
import com.gsc.gsc.model.ReservaSala;
import com.gsc.gsc.model.enums.EstadoReservaSala;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.time.LocalTime;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;


public interface ReservaSalaRepository extends JpaRepository<ReservaSala, Long> {

    List<ReservaSala> findBySala_IdSalaAndFecha(String idSala, LocalDate fecha);

    Optional<ReservaSala> findBySala_IdSalaAndFechaAndHoraInicioLessThanEqualAndHoraFinGreaterThanAndEstadoIn(
        String idSala,
        LocalDate fecha,
        LocalTime horaInicio,
        LocalTime horaFin,
        List<EstadoReservaSala> estados
    );

    List<ReservaSala> findByFechaAndHoraFinLessThanEqualAndEstadoIn(
        LocalDate fecha,
        LocalTime horaFin,
        List<EstadoReservaSala> estados
    );
    
        List<ReservaSala> findByFechaAndHoraInicioLessThanEqualAndHoraFinGreaterThanAndEstado(
        LocalDate fecha,
        LocalTime horaInicioLimite,
        LocalTime horaActual,
        EstadoReservaSala estado
    );
    @Query("""
            select new com.gsc.gsc.dto.RoomHistoryEntryDto(
                r.idReserva, s.idSala, concat(u.nombre, concat(' ', u.apellido)), u.serialIdentidad,
                r.fecha, r.horaInicio, r.horaFin, r.estado, r.comentarios)
            from ReservaSala r join r.sala s join r.usuario u
            where (:sala = '' or lower(s.idSala) like lower(concat('%', :sala, '%')))
                and r.fecha = coalesce(:fecha, r.fecha)
                and r.estado = coalesce(:estado, r.estado)
                and (:responsable = '' or lower(concat(u.nombre, concat(' ', u.apellido)))
                    like lower(concat('%', :responsable, '%'))
                    or lower(u.serialIdentidad) like lower(concat('%', :responsable, '%')))
            order by r.fecha desc, r.horaInicio desc
            """)
    List<RoomHistoryEntryDto> buscarHistorialAdministrador(
            @Param("sala") String sala,
            @Param("responsable") String responsable,
            @Param("fecha") LocalDate fecha,
            @Param("estado") EstadoReservaSala estado);

    @Query("""
            select new com.gsc.gsc.dto.RoomHistoryEntryDto(
                r.idReserva, s.idSala, concat(u.nombre, concat(' ', u.apellido)),
                r.fecha, r.horaInicio, r.horaFin, r.estado, r.comentarios)
            from ReservaSala r join r.sala s join r.usuario u
            where (:sala = '' or lower(s.idSala) like lower(concat('%', :sala, '%')))
                and r.fecha = coalesce(:fecha, r.fecha)
                and r.estado = coalesce(:estado, r.estado)
                and (:responsable = '' or lower(concat(u.nombre, concat(' ', u.apellido)))
                    like lower(concat('%', :responsable, '%')))
            order by r.fecha desc, r.horaInicio desc
            """)
    List<RoomHistoryEntryDto> buscarHistorialMonitor(
            @Param("sala") String sala,
            @Param("responsable") String responsable,
            @Param("fecha") LocalDate fecha,
            @Param("estado") EstadoReservaSala estado);

    @Query("select r.estado from ReservaSala r where r.idReserva = :id")
    Optional<EstadoReservaSala> findEstadoByIdReserva(@Param("id") Long id);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update ReservaSala r set r.estado = :nuevoEstado, r.comentarios = :comentarios"
            + " where r.idReserva = :id and r.estado = :estadoActual")
    int actualizarEstadoYComentarios(@Param("id") Long id,
                                     @Param("estadoActual") EstadoReservaSala estadoActual,
                                     @Param("nuevoEstado") EstadoReservaSala nuevoEstado,
                                     @Param("comentarios") String comentarios);

}