package com.gsc.gsc.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;

import com.gsc.gsc.model.ReservaComputador;
import com.gsc.gsc.repository.ReservaComputadorRepository;

@Service
public class HistoryRegistryService {

    private final ReservaComputadorRepository reservaComputadorRepository;

    HistoryRegistryService(ReservaComputadorRepository reservaComputadorRepository) {
        this.reservaComputadorRepository = reservaComputadorRepository;
    }

    public List<ReservaComputador> obtenerHistorial(LocalDate fecha) {
        return reservaComputadorRepository.filtrarHistorial(null, fecha, null, null, null);
    }

    public List<ReservaComputador> obtenerHistorialFiltrado(
            String documento,
            LocalDate fecha,
            String sala,
            Integer puesto,
            String estado) {
        String docLimpio = (documento != null && !documento.isBlank()) ? documento.trim() : null;
        String salaLimpia = (sala != null && !sala.isBlank()) ? sala.trim() : null;
        return reservaComputadorRepository.filtrarHistorial(docLimpio, fecha, salaLimpia, puesto, estado);
    }

    public Optional<ReservaComputador> obtenerPorId(Long idReserva) {
        return reservaComputadorRepository.findById(idReserva);
    }

    public Optional<ReservaComputador> agregarComentario(Long idReserva, String comentario) {
        return reservaComputadorRepository.findById(idReserva).map(reserva -> {
            reserva.setComentarios(comentario);
            return reservaComputadorRepository.save(reserva);
        });
    }
}