package com.gsc.gsc.repository;

import com.gsc.gsc.model.ReservaSala;
import org.springframework.data.jpa.repository.JpaRepository;
import com.gsc.gsc.model.enums.EstadoReservaSala;

import java.time.LocalDate;
import java.util.List;
import java.time.LocalTime;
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

}