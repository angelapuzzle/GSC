package com.gsc.gsc.service;

import com.gsc.gsc.dto.AsignacionPcDto;
import com.gsc.gsc.model.AppUser;
import com.gsc.gsc.model.Computador;
import com.gsc.gsc.model.ComputadorId;
import com.gsc.gsc.model.ReservaComputador;
import com.gsc.gsc.model.Sala;
import com.gsc.gsc.model.Usuario;
import com.gsc.gsc.model.enums.DisponibilidadComputador;
import com.gsc.gsc.repository.ComputadorRepository;
import com.gsc.gsc.repository.ReservaComputadorRepository;
import com.gsc.gsc.repository.SalaRepository;
import com.gsc.gsc.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;


@Service
public class RoomStatusManager {

    private final ComputadorRepository computadorRepository;

    private final UsuarioRepository usuarioRepository;

    private final ReservaComputadorRepository reservaComputadorRepository;

    private final SalaRepository salaRepository;

    RoomStatusManager(ComputadorRepository computadorRepository, UsuarioRepository usuarioRepository, ReservaComputadorRepository reservaComputadorRepository, SalaRepository salaRepository) {
        this.computadorRepository = computadorRepository;
        this.usuarioRepository = usuarioRepository;
        this.reservaComputadorRepository = reservaComputadorRepository;
        this.salaRepository = salaRepository;
    }

    public List<Sala> obtenerTodasLasSalas() {
        return salaRepository.findAll();
    }

    public List<Computador> obtenerEquiposPorSala(String idSala) {
        return computadorRepository.findBySalaIdSalaOrderByNumComputadorAsc(idSala);
    }

    public List<Computador> obtenerEquiposDeSalaActualPorEstado(AppUser user, DisponibilidadComputador estado) {
        String idSala = salaRepository.findByResponsable(user)
                .map(Sala::getIdSala)
                .orElse("");

        if (idSala.isEmpty()) {
            return computadorRepository.findByDisponibilidadOrderBySalaIdSalaAscNumComputadorAsc(estado);
        }
        return computadorRepository.findBySalaIdSalaAndDisponibilidadOrderByNumComputadorAsc(idSala, estado);
    }
    
    @Transactional
    public void cambiarEstadoComputador(String idSala, Integer numComputador, DisponibilidadComputador nuevoEstado) {
        Optional<Computador> pcOpt = computadorRepository.findById(new ComputadorId(idSala, numComputador));
        if (pcOpt.isPresent()) {
            Computador pc = pcOpt.get();
            if (pc.getDisponibilidad() == DisponibilidadComputador.OCUPADO) {
                Optional<ReservaComputador> reservaOpt = reservaComputadorRepository.findByComputadorAndHoraFinIsNull(pc);
                if (reservaOpt.isPresent()) {
                    ReservaComputador reserva = reservaOpt.get();
                    reserva.setHoraFin(LocalTime.now());
                    reservaComputadorRepository.save(reserva);
                }
            }
            pc.setDisponibilidad(nuevoEstado);
            computadorRepository.save(pc);
        }
    }

    public List<Computador> obtenerEquiposSinMantenimiento() {
        return computadorRepository.findByDisponibilidadNotOrderBySalaIdSalaAscNumComputadorAsc(
                DisponibilidadComputador.MANTENIMIENTO
        );
    }

    public long contarPorEstado(List<Computador> lista, DisponibilidadComputador estado) {
        return lista.stream()
                .filter(pc -> pc.getDisponibilidad() == estado)
                .count();
    }

    @Transactional
    public String procesarIngresoOSalida(AsignacionPcDto dto) {
        boolean esSalida = "SALIDA".equals(dto.getTipoAccion());

        if (dto.getEquipoSeleccionado() == null || !dto.getEquipoSeleccionado().contains("::SEP::")) {
            return esSalida ? "salida_no_registrada" : "no_admitido";
        }

        int guionIndex = dto.getEquipoSeleccionado().indexOf("::SEP::");
        String idSala = dto.getEquipoSeleccionado().substring(0, guionIndex);
        Integer numComputador = Integer.parseInt(dto.getEquipoSeleccionado().substring(guionIndex + 7));
        String documento = "";
        if (dto.getDocumento() != null) {
            documento = dto.getDocumento().replaceAll("\\s+", "").toUpperCase();
        }
        Optional<Usuario> usuarioOpt = usuarioRepository.findById(documento);

        Optional<Computador> pcOpt = computadorRepository.findById(new ComputadorId(idSala, numComputador));

        if (usuarioOpt.isEmpty() || pcOpt.isEmpty()) {
            return esSalida ? "salida_no_registrada" : "no_admitido";
        }

        Usuario usuario = usuarioOpt.get();
        Computador pc = pcOpt.get();

        if ("INGRESO".equals(dto.getTipoAccion())) {
            if (pc.getDisponibilidad() != DisponibilidadComputador.DISPONIBLE 
                || reservaComputadorRepository.existsByUsuarioAndHoraFinIsNull(usuario)) {
                return "no_admitido";
            }

            pc.setDisponibilidad(DisponibilidadComputador.OCUPADO);
            computadorRepository.save(pc);

            ReservaComputador reserva = new ReservaComputador();
            reserva.setFecha(LocalDate.now());
            reserva.setHoraInicio(LocalTime.now());
            reserva.setHoraFin(null);
            reserva.setUsuario(usuario);
            reserva.setComputador(pc);
            reservaComputadorRepository.save(reserva);

            return "bienvenido";
        } 
        else if (esSalida) {
            Optional<ReservaComputador> reservaActivaOpt = 
                reservaComputadorRepository.findByUsuarioAndComputadorAndHoraFinIsNull(usuario, pc);

            if (reservaActivaOpt.isEmpty()) {
                return "salida_no_registrada";
            }

            ReservaComputador reserva = reservaActivaOpt.get();
            reserva.setHoraFin(LocalTime.now());
            reservaComputadorRepository.save(reserva);

            pc.setDisponibilidad(DisponibilidadComputador.DISPONIBLE);
            computadorRepository.save(pc);

            return "salida_registrada";
        }

        return "no_admitido";
    }
}
