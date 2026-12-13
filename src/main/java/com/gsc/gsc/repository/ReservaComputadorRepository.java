package com.gsc.gsc.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.gsc.gsc.model.Computador;
import com.gsc.gsc.model.ReservaComputador;
import com.gsc.gsc.model.Usuario;

public interface ReservaComputadorRepository extends JpaRepository<ReservaComputador, Long> {

    Optional<ReservaComputador> findByUsuarioAndComputadorAndHoraFinIsNull(Usuario usuario, Computador computador);

    boolean existsByUsuarioAndHoraFinIsNull(Usuario usuario);

    @Query("""
            SELECT r FROM ReservaComputador r
            JOIN r.usuario u
            JOIN r.computador c
            JOIN c.sala s
            WHERE (:documento IS NULL OR :documento = '' OR
                   LOWER(u.serialIdentidad) LIKE LOWER(CONCAT('%', :documento, '%')) OR
                   LOWER(CONCAT(u.nombre, ' ', u.apellido)) LIKE LOWER(CONCAT('%', :documento, '%')))
              AND (r.fecha = COALESCE(:fecha, r.fecha))
              AND (:sala IS NULL OR :sala = '' OR LOWER(s.idSala) LIKE LOWER(CONCAT('%', :sala, '%')))
              AND (:puesto IS NULL OR c.numComputador = :puesto)
              AND (:estado IS NULL OR :estado = '' OR
                   CASE WHEN r.horaFin IS NULL THEN 'En curso' ELSE 'Finalizada' END = :estado)
            ORDER BY r.fecha DESC, r.horaInicio DESC
            """)
    List<ReservaComputador> filtrarHistorial(
            @Param("documento") String documento,
            @Param("fecha") LocalDate fecha,
            @Param("sala") String sala,
            @Param("puesto") Integer puesto,
            @Param("estado") String estado);

    Optional<ReservaComputador> findByComputadorAndHoraFinIsNull(Computador computador);

}
