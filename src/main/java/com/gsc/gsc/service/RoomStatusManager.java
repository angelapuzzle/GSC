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
import com.gsc.gsc.model.ReservaSala;
import com.gsc.gsc.model.enums.DisponibilidadSala;
import com.gsc.gsc.model.enums.EstadoReservaSala;
import com.gsc.gsc.repository.ReservaSalaRepository;
import org.springframework.scheduling.annotation.Scheduled;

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

    private final ReservaSalaRepository reservaSalaRepository;

    private final java.util.Map<String, String> ocupacionInvitados = new java.util.concurrent.ConcurrentHashMap<>();

    RoomStatusManager(ComputadorRepository computadorRepository, UsuarioRepository usuarioRepository, ReservaComputadorRepository reservaComputadorRepository, SalaRepository salaRepository, ReservaSalaRepository reservaSalaRepository) {
        this.computadorRepository = computadorRepository;
        this.usuarioRepository = usuarioRepository;
        this.reservaComputadorRepository = reservaComputadorRepository;
        this.salaRepository = salaRepository;
        this.reservaSalaRepository = reservaSalaRepository;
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
            if (pc.getSala().getDisponibilidad() == DisponibilidadSala.MANTENIMIENTO) {
                return;
            }
            if (pc.getDisponibilidad() == DisponibilidadComputador.OCUPADO) {
                Optional<ReservaComputador> reservaOpt = reservaComputadorRepository.findByComputadorAndHoraFinIsNull(pc);
                if (reservaOpt.isPresent()) {
                    ReservaComputador reserva = reservaOpt.get();
                    reserva.setHoraFin(LocalTime.now());
                    reservaComputadorRepository.save(reserva);
                }
            }
            ocupacionInvitados.remove(idSala + "::SEP::" + numComputador);
            pc.setDisponibilidad(nuevoEstado);
            computadorRepository.save(pc);
        }
    }
    @Transactional
    public void cambiarEstadoSala(String idSala, DisponibilidadSala nuevoEstado) {
        Optional<Sala> salaOpt = salaRepository.findById(idSala);
        if (salaOpt.isPresent()) {
            Sala sala = salaOpt.get();
            List<Computador> equipos = computadorRepository.findBySalaIdSalaOrderByNumComputadorAsc(idSala);

            if (nuevoEstado == DisponibilidadSala.MANTENIMIENTO) {
                for (Computador pc : equipos) {
                    if (pc.getDisponibilidad() == DisponibilidadComputador.OCUPADO) {
                        Optional<ReservaComputador> reservaOpt = reservaComputadorRepository.findByComputadorAndHoraFinIsNull(pc);
                        if (reservaOpt.isPresent()) {
                            ReservaComputador reserva = reservaOpt.get();
                            reserva.setHoraFin(LocalTime.now());
                            reservaComputadorRepository.save(reserva);
                        }
                    }
                    ocupacionInvitados.remove(idSala + "::SEP::" + pc.getNumComputador());
                    pc.setDisponibilidad(DisponibilidadComputador.MANTENIMIENTO);
                    computadorRepository.save(pc);
                }
            } else if (nuevoEstado == DisponibilidadSala.DISPONIBLE) {
                for (Computador pc : equipos) {
                    if (pc.getDisponibilidad() == DisponibilidadComputador.MANTENIMIENTO) {
                        pc.setDisponibilidad(DisponibilidadComputador.DISPONIBLE);
                        computadorRepository.save(pc);
                    }
                }
            }

            sala.setDisponibilidad(nuevoEstado);
            salaRepository.save(sala);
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
        String documento = normalizarTexto(dto.getDocumento());

        Optional<Computador> pcOpt = computadorRepository.findById(new ComputadorId(idSala, numComputador));

        if (pcOpt.isEmpty()) {
            return esSalida ? "salida_no_registrada" : "no_admitido";
        }

        Computador pc = pcOpt.get();

        LocalDate hoy = LocalDate.now();
        LocalTime ahora = LocalTime.now();

        Optional<ReservaSala> reservaSalaOpt = reservaSalaRepository
                .findBySala_IdSalaAndFechaAndHoraInicioLessThanEqualAndHoraFinGreaterThanAndEstadoIn(
                        idSala, hoy, ahora.plusMinutes(5), ahora,
                        List.of(EstadoReservaSala.RESERVADA, EstadoReservaSala.EN_CURSO)
                );

        if ("INGRESO".equals(dto.getTipoAccion())) {
            if (pc.getDisponibilidad() != DisponibilidadComputador.DISPONIBLE) {
                return "no_admitido";
            }

            Optional<Usuario> usuarioOpt = usuarioRepository.findById(documento);
            if (usuarioOpt.isPresent() && reservaComputadorRepository.existsByUsuarioAndHoraFinIsNull(usuarioOpt.get())) {
                return "no_admitido";
            }
            if (usuarioOpt.isEmpty() && ocupacionInvitados.containsValue(documento)) {
                return "no_admitido";
            }

            if (reservaSalaOpt.isPresent()) {
                ReservaSala reservaSala = reservaSalaOpt.get();
                String serialResponsable = normalizarTexto(reservaSala.getUsuario().getSerialIdentidad());                
                boolean esElResponsable = serialResponsable.equals(documento);
                if (reservaSala.getEstado() == EstadoReservaSala.RESERVADA) {
                    if (ahora.isBefore(reservaSala.getHoraInicio()) || !esElResponsable) {
                        return "esperando_responsable";
                    }
                    reservaSala.setEstado(EstadoReservaSala.EN_CURSO);
                    reservaSalaRepository.save(reservaSala);

                    Sala sala = reservaSala.getSala();
                    if (sala.getDisponibilidad() != DisponibilidadSala.MANTENIMIENTO) {
                        sala.setDisponibilidad(DisponibilidadSala.OCUPADA);
                        salaRepository.save(sala);
                    }
                } else if (reservaSala.getEstado() == EstadoReservaSala.EN_CURSO) {
                    boolean estaEnLista = false;
                    for (String serial : reservaSala.getSerialesInvitados()) {
                        if (normalizarTexto(serial).equals(documento)) {
                            estaEnLista = true;
                            break;
                        }
                    }
                    if (!esElResponsable && !estaEnLista) {
                        return "no_invitado";
                    }
                }
                pc.setDisponibilidad(DisponibilidadComputador.OCUPADO);
                computadorRepository.save(pc);
                if (usuarioOpt.isPresent() && !reservaComputadorRepository.existsByUsuarioAndHoraFinIsNull(usuarioOpt.get())) {
                    ReservaComputador reserva = new ReservaComputador();
                    reserva.setFecha(hoy);
                    reserva.setHoraInicio(ahora);
                    reserva.setHoraFin(null);
                    reserva.setUsuario(usuarioOpt.get());
                    reserva.setComputador(pc);
                    reservaComputadorRepository.save(reserva);
                }else if (usuarioOpt.isEmpty()) {
                    ocupacionInvitados.put(idSala + "::SEP::" + numComputador, documento);
                }

                return "bienvenido";
            }

            if (usuarioOpt.isEmpty()) {
                return "no_admitido";
            }

            Usuario usuario = usuarioOpt.get();
            
            if (!Boolean.TRUE.equals(usuario.getActivo())) {
                return "no_admitido";
            }

            pc.setDisponibilidad(DisponibilidadComputador.OCUPADO);
            computadorRepository.save(pc);

            ReservaComputador reserva = new ReservaComputador();
            reserva.setFecha(hoy);
            reserva.setHoraInicio(ahora);
            reserva.setHoraFin(null);
            reserva.setUsuario(usuario);
            reserva.setComputador(pc);
            reservaComputadorRepository.save(reserva);

            return "bienvenido";
        } 
        else if (esSalida) {

            Optional<Usuario> usuarioOpt = usuarioRepository.findById(documento);
            if (usuarioOpt.isEmpty()) {
                String clavePc = idSala + "::SEP::" + numComputador;
                String invitadoAsignado = ocupacionInvitados.get(clavePc);
                if (pc.getDisponibilidad() == DisponibilidadComputador.OCUPADO && documento.equals(invitadoAsignado)) {
                    ocupacionInvitados.remove(clavePc);
                    pc.setDisponibilidad(DisponibilidadComputador.DISPONIBLE);
                    computadorRepository.save(pc);
                    return "salida_registrada";
                }
                return "salida_no_registrada";
            }


            Usuario usuario = usuarioOpt.get();

            Optional<ReservaComputador> reservaActivaOpt = 
                reservaComputadorRepository.findByUsuarioAndComputadorAndHoraFinIsNull(usuario, pc);

            if (reservaActivaOpt.isEmpty()) {
                return "salida_no_registrada";
            }

            ReservaComputador reserva = reservaActivaOpt.get();
            reserva.setHoraFin(ahora);
            reservaComputadorRepository.save(reserva);

            pc.setDisponibilidad(DisponibilidadComputador.DISPONIBLE);
            computadorRepository.save(pc);

            if (reservaSalaOpt.isPresent()) {
                ReservaSala reservaSala = reservaSalaOpt.get();
                String serialResponsable = normalizarTexto(reservaSala.getUsuario().getSerialIdentidad());
                if (serialResponsable.equals(documento)) {
                    reservaSala.setEstado(EstadoReservaSala.FINALIZADA);
                    reservaSalaRepository.save(reservaSala);

                    Sala sala = reservaSala.getSala();
                    if (sala.getDisponibilidad() == DisponibilidadSala.OCUPADA) {
                        sala.setDisponibilidad(DisponibilidadSala.DISPONIBLE);
                        salaRepository.save(sala);
                    }

                    liberarComputadoresOcupadosDeSala(sala.getIdSala(), LocalTime.now());
                }
            }
            

            return "salida_registrada";
        }

        return "no_admitido";
    }
    @Scheduled(fixedRate = 60000)
    @Transactional
    public void actualizarEstadoReservasPorTiempo() {
        LocalDate hoy = LocalDate.now();
        LocalTime ahora = LocalTime.now();

        List<ReservaSala> proximasAIniciar = reservaSalaRepository
                .findByFechaAndHoraInicioLessThanEqualAndHoraFinGreaterThanAndEstado(
                        hoy,
                        ahora.plusMinutes(5),
                        ahora,
                        EstadoReservaSala.RESERVADA
                );

        for (ReservaSala r : proximasAIniciar) {
            Sala sala = r.getSala();
            if (sala.getDisponibilidad() != DisponibilidadSala.MANTENIMIENTO && sala.getDisponibilidad() != DisponibilidadSala.OCUPADA) {
                sala.setDisponibilidad(DisponibilidadSala.OCUPADA);
                salaRepository.save(sala);
            }
            liberarComputadoresOcupadosDeSala(sala.getIdSala(), ahora); 
        }

        List<ReservaSala> terminadas = reservaSalaRepository
                .findByFechaAndHoraFinLessThanEqualAndEstadoIn(
                        hoy,
                        ahora,
                        List.of(EstadoReservaSala.RESERVADA, EstadoReservaSala.EN_CURSO)
                );

        for (ReservaSala r : terminadas) {
            r.setEstado(EstadoReservaSala.FINALIZADA);
            reservaSalaRepository.save(r);

            Sala sala = r.getSala();
            if (sala.getDisponibilidad() == DisponibilidadSala.OCUPADA) {
                sala.setDisponibilidad(DisponibilidadSala.DISPONIBLE);
                salaRepository.save(sala);
            }
            liberarComputadoresOcupadosDeSala(sala.getIdSala(), ahora);
        }
    }
    @Transactional
    public void liberarComputadoresOcupadosDeSala(String idSala, LocalTime ahora) {
        List<Computador> equiposOcupados = computadorRepository
                .findBySalaIdSalaAndDisponibilidadOrderByNumComputadorAsc(
                        idSala,
                        DisponibilidadComputador.OCUPADO
                );

        for (Computador pc : equiposOcupados) {
            Optional<ReservaComputador> reservaPcOpt = reservaComputadorRepository.findByComputadorAndHoraFinIsNull(pc);
            if (reservaPcOpt.isPresent()) {
                ReservaComputador reservaPc = reservaPcOpt.get();
                reservaPc.setHoraFin(ahora);
                reservaComputadorRepository.save(reservaPc);
            }
            ocupacionInvitados.remove(idSala + "::SEP::" + pc.getNumComputador());
            pc.setDisponibilidad(DisponibilidadComputador.DISPONIBLE);
            computadorRepository.save(pc);
        }
    }
    private String normalizarTexto(String texto) {
        return texto == null ? "" : texto.replaceAll("\\s+", "").toUpperCase();
    }
}