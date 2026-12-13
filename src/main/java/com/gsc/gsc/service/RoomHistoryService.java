package com.gsc.gsc.service;

import com.gsc.gsc.dto.RoomHistoryEntryDto;
import com.gsc.gsc.model.Computador;
import com.gsc.gsc.model.ReservaSala;
import com.gsc.gsc.model.Sala;
import com.gsc.gsc.model.enums.DisponibilidadComputador;
import com.gsc.gsc.model.enums.DisponibilidadSala;
import com.gsc.gsc.model.enums.EstadoReservaSala;
import com.gsc.gsc.repository.ComputadorRepository;
import com.gsc.gsc.repository.ReservaSalaRepository;
import com.gsc.gsc.repository.SalaRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class RoomHistoryService {

    private final ReservaSalaRepository reservaSalaRepository;
    private final SalaRepository salaRepository;
    private final ComputadorRepository computadorRepository;

    public RoomHistoryService(ReservaSalaRepository reservaSalaRepository, SalaRepository salaRepository,
                              ComputadorRepository computadorRepository) {
        this.reservaSalaRepository = reservaSalaRepository;
        this.salaRepository = salaRepository;
        this.computadorRepository = computadorRepository;
    }

    @Transactional(readOnly = true)
    public List<RoomHistoryEntryDto> buscar(String sala, String responsable, LocalDate fecha,
                                            EstadoReservaSala estado, boolean administrador) {
        String salaNormalizada = normalizar(sala);
        String responsableNormalizado = normalizar(responsable);
        return administrador
                ? reservaSalaRepository.buscarHistorialAdministrador(
                        salaNormalizada, responsableNormalizado, fecha, estado)
                : reservaSalaRepository.buscarHistorialMonitor(
                        salaNormalizada, responsableNormalizado, fecha, estado);
    }

    @Transactional(readOnly = true)
    public List<String> obtenerSalas() {
        return salaRepository.findAll(Sort.by(Sort.Direction.ASC, "idSala")).stream()
                .map(Sala::getIdSala)
                .toList();
    }

    @Transactional
    public void actualizar(Long id, EstadoReservaSala estado, String comentario) {
        if (estado != EstadoReservaSala.CANCELADA && estado != EstadoReservaSala.FINALIZADA) {
            throw new IllegalArgumentException("La reserva solo puede cancelarse o finalizarse.");
        }

        ReservaSala reserva = reservaSalaRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException(
                        "No existe un registro de historial con el ID " + id + "."));
        String idSala = reserva.getSala() == null ? null : reserva.getSala().getIdSala();
        Sala sala = idSala == null ? null : salaRepository.findById(idSala).orElse(null);
        if (sala == null) {
            throw new IllegalArgumentException(idSala == null
                    ? "No existe la sala asociada a la reserva."
                    : "No existe la sala con ID: " + idSala + ".");
        }

        EstadoReservaSala estadoActual = reservaSalaRepository.findEstadoByIdReserva(id)
                .orElseThrow(() -> new IllegalArgumentException(
                        "No existe un registro de historial con el ID " + id + "."));

        boolean estadoTerminal = estadoActual == EstadoReservaSala.CANCELADA
                || estadoActual == EstadoReservaSala.FINALIZADA;
        if (estadoTerminal && estado != estadoActual) {
            throw new IllegalArgumentException("Una reserva cancelada o finalizada no puede cambiar de estado.");
        }
        if (!estadoTerminal && estado == EstadoReservaSala.CANCELADA
                && estadoActual != EstadoReservaSala.RESERVADA) {
            throw new IllegalArgumentException("Solo se puede cancelar una reserva en estado RESERVADA.");
        }
        if (!estadoTerminal && estado == EstadoReservaSala.FINALIZADA
                && estadoActual != EstadoReservaSala.EN_CURSO) {
            throw new IllegalArgumentException("Solo se puede finalizar una reserva en estado EN CURSO.");
        }

        String comentarioNuevo = comentario == null ? "" : comentario.strip();
        String comentarios = reserva.getComentarios();
        if (!comentarioNuevo.isEmpty()) {
            comentarios = comentarios == null || comentarios.isBlank()
                    ? comentarioNuevo
                    : comentarios + "\n" + comentarioNuevo;
        }

        int actualizadas = reservaSalaRepository.actualizarEstadoYComentarios(
                id, estadoActual, estado, comentarios);
        if (actualizadas != 1) {
            throw new IllegalArgumentException("El estado de la reserva cambió. Actualice el historial e intente de nuevo.");
        }

        if (sala.getDisponibilidad() != DisponibilidadSala.MANTENIMIENTO
                && (estado == EstadoReservaSala.FINALIZADA || reservaEstaActivaAhora(reserva))) {
            sala.setDisponibilidad(DisponibilidadSala.DISPONIBLE);
            salaRepository.save(sala);
        }

        if (estado == EstadoReservaSala.FINALIZADA) {
            List<Computador> computadores = computadorRepository.findBySalaIdSalaOrderByNumComputadorAsc(idSala);
            computadores.stream()
                    .filter(computador -> computador.getDisponibilidad() != DisponibilidadComputador.MANTENIMIENTO)
                    .forEach(computador -> computador.setDisponibilidad(DisponibilidadComputador.DISPONIBLE));
            computadorRepository.saveAll(computadores);
        }
    }

    private boolean reservaEstaActivaAhora(ReservaSala reserva) {
        LocalDateTime ahora = LocalDateTime.now();
        LocalDateTime inicio = reserva.getFecha().atTime(reserva.getHoraInicio());
        LocalDateTime fin = reserva.getFecha().atTime(reserva.getHoraFin());
        return !ahora.isBefore(inicio) && ahora.isBefore(fin);
    }

    private String normalizar(String valor) {
        return valor == null ? "" : valor.strip();
    }
}