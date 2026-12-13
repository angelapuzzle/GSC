package com.gsc.gsc.service;

import com.gsc.gsc.dto.RoomBookingDto;
import com.gsc.gsc.exception.InvalidUserStateException;
import com.gsc.gsc.exception.ResourceNotFoundException;
import com.gsc.gsc.model.ReservaSala;
import com.gsc.gsc.model.Sala;
import com.gsc.gsc.model.Usuario;
import com.gsc.gsc.model.enums.CargoUsuario;
import com.gsc.gsc.model.enums.EstadoReservaSala;
import com.gsc.gsc.repository.ReservaSalaRepository;
import com.gsc.gsc.repository.SalaRepository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class RoomBookingService {

    private final ReservaSalaRepository roomBookingRepository;
    private final SalaRepository salaRepository;
    private final UsuarioService usuarioService;


    @PersistenceContext
    private EntityManager entityManager;

    private static final LocalTime HORA_APERTURA = LocalTime.of(7, 0);  // 7:00 AM
    private static final LocalTime HORA_CIERRE = LocalTime.of(20, 0);   // 8:00 PM

    public RoomBookingService(ReservaSalaRepository roomBookingRepository, SalaRepository salaRepository, UsuarioService usuarioService) {
        this.roomBookingRepository = roomBookingRepository;
        this.salaRepository = salaRepository;
        this.usuarioService = usuarioService;
    }

    // =========================================================================
    // CREATE: SOLO FUNCIONA SI NO EXISTE LA RESERVA
    // =========================================================================

    @Transactional
    public ReservaSala registrarReserva(RoomBookingDto dto) {
        if (existeReserva(dto.getIdReserva())) {
            throw new IllegalStateException("Ya existe una reserva registrada con el ID: " + dto.getIdReserva());
        }

        validarReservaEntrante(dto);
        ReservaSala nuevaReserva = convertirDtoAEntidad(dto);
        return roomBookingRepository.save(nuevaReserva);
        
    }

    // =========================================================================
    // READ: BUSCAR RESERVA POR ID (RECIBE DTO CON ID -> DEVUELVE DTO COMPLETO)
    // =========================================================================

    @Transactional(readOnly = true)
    public RoomBookingDto buscarReserva(RoomBookingDto dto) {
        if (dto == null || !existeReserva(dto.getIdReserva())) {
            Long idBuscado = (dto != null) ? dto.getIdReserva() : null;
            throw new IllegalArgumentException("No existe ninguna reserva registrada con el ID: " + idBuscado);
        }

        ReservaSala reservaEncontrada = roomBookingRepository.findById(dto.getIdReserva())
                .orElseThrow(() -> new IllegalArgumentException("No existe ninguna reserva registrada con el ID: " + dto.getIdReserva()));

        return convertirEntidadADto(reservaEncontrada);
    }

    // =========================================================================
    // UPDATE: SOLO FUNCIONA SI EXISTE LA RESERVA
    // =========================================================================

    @Transactional
    public ReservaSala actualizarReserva(RoomBookingDto dto) {
        if (dto == null || dto.getIdReserva() == null) {
            throw new IllegalArgumentException("Debe indicar el ID de la reserva a actualizar.");
        }

        ReservaSala existente = roomBookingRepository.findById(dto.getIdReserva())
                .orElseThrow(() -> new IllegalArgumentException("No existe ninguna reserva registrada con el ID: " + dto.getIdReserva()));

        if (existente.getEstado() == EstadoReservaSala.CANCELADA || existente.getEstado() == EstadoReservaSala.FINALIZADA) {
            throw new IllegalStateException("No se puede actualizar una reserva en estado " + existente.getEstado() + ".");
        }

        validarReservaEntrante(dto);

        ReservaSala reservaActualizada = convertirDtoAEntidad(dto);
        reservaActualizada.setEstado(existente.getEstado()); // conserva RESERVADA o EN_CURSO
        return roomBookingRepository.save(reservaActualizada);
    }

    // =========================================================================
    // DELETE: SOLO REVISA QUE EL ID EXISTA Y LO ELIMINA
    // =========================================================================
/* 
    @Transactional
    public void eliminarReserva(Long idReserva) {
        if (!existeReserva(idReserva)) {
            throw new IllegalArgumentException("No existe ninguna reserva registrada con el ID: " + idReserva);
        }

        roomBookingRepository.deleteById(idReserva);
    }
*/
    // =========================================================================
    // CANCELAR: SOLO REVISA QUE EL ID EXISTA Y REVISA QU ESTE ACTIVA PARA CANCELAR de momento remplaza a delete
    // =========================================================================

    @Transactional
    public void cancelarReserva(Long idReserva) {
        if (idReserva == null) {
            throw new IllegalArgumentException("Debe indicar el ID de la reserva a cancelar.");
        }

        ReservaSala reserva = roomBookingRepository.findById(idReserva)
                .orElseThrow(() -> new IllegalArgumentException("No existe ninguna reserva registrada con el ID: " + idReserva));

        if (reserva.getEstado() == EstadoReservaSala.CANCELADA) {
            throw new IllegalStateException("La reserva #" + idReserva + " ya está cancelada.");
        }
        if (reserva.getEstado() == EstadoReservaSala.FINALIZADA) {
            throw new IllegalStateException("No se puede cancelar una reserva que ya está finalizada.");
        }

        reserva.setEstado(EstadoReservaSala.CANCELADA);
        roomBookingRepository.save(reserva);
    }


    // =========================================================================
    // 1. VALIDACIÓN DEL DTO NO EN EXISTENCIA DE ATRIBUTOS SINO EN LOGICA DE ATRIBUTOS
    // =========================================================================

    public void validarReservaEntrante(RoomBookingDto dto) {
        String idSalaLimpio = dto.getIdSala().trim();
        String serialLimpio = dto.getSerialIdentidad().trim();

        if (estaCancelada(dto.getIdReserva())) {
            throw new IllegalStateException("La reserva #" + dto.getIdReserva() + " está cancelada y no puede modificarse.");
        }
        if (!existeSala(idSalaLimpio)) {
            throw new ResourceNotFoundException("No existe ninguna sala registrada con el ID: " + dto.getIdSala());
        }
        if (!existeUsuario(serialLimpio)) {
            throw new ResourceNotFoundException("No existe ningún usuario registrado con el ID: " + dto.getSerialIdentidad());
        }
        if (!esUsuarioValidoParaReserva(serialLimpio)) {
            throw new InvalidUserStateException("El usuario con ID " + dto.getSerialIdentidad() + " no tiene permitido reservar salas.");
        }
        if (!dto.getHoraInicio().isBefore(dto.getHoraFin())) {
            throw new IllegalArgumentException("La hora de inicio debe ser menor que la hora de finalización.");
        }
        if (!estaEnHorarioHabil(dto.getHoraInicio(), dto.getHoraFin())) {
            throw new IllegalArgumentException("Horario no permitido: las reservas solo pueden realizarse entre las 7:00 AM y las 8:00 PM.");
        }
        if (!esFechaYHoraValida(dto.getFecha(), dto.getHoraInicio())) {
            throw new IllegalArgumentException("No se pueden registrar ni actualizar reservas en fechas u horas que ya pasaron.");
        }
        if (haySobrelapamiento(idSalaLimpio, dto.getFecha(), dto.getHoraInicio(), dto.getHoraFin(), dto.getIdReserva())) {
            throw new IllegalStateException("La sala ya está reservada en ese rango horario.");
        }
    }
    
    // =========================================================================
    // 2. CONVERSIÓN PURA (DTO -> ENTIDAD)
    // =========================================================================

    public ReservaSala convertirDtoAEntidad(RoomBookingDto dto) {
        Sala sala = entityManager.getReference(Sala.class, dto.getIdSala().trim());
        Usuario usuario = entityManager.getReference(Usuario.class, dto.getSerialIdentidad().trim());

        ReservaSala reserva = new ReservaSala();
        if (dto.getIdReserva() != null) {
            reserva.setIdReserva(dto.getIdReserva());
        }

        reserva.setSala(sala);
        reserva.setUsuario(usuario);
        reserva.setFecha(dto.getFecha());
        reserva.setHoraInicio(dto.getHoraInicio());
        reserva.setHoraFin(dto.getHoraFin());
        reserva.setComentarios(dto.getComentarios());

        Set<String> invitados = new HashSet<>();
        if (dto.getSerialesInvitados() != null && !dto.getSerialesInvitados().isBlank()) {
            for (String serial : dto.getSerialesInvitados().split(",")) {
                String limpio = serial.trim();
                if (!limpio.isEmpty()) {
                    invitados.add(limpio);
                }
            }
        }
        reserva.setSerialesInvitados(invitados);

        return reserva;
    }

    // =========================================================================
    // 3. CONVERSIÓN INVERSA (ENTIDAD -> DTO)
    // =========================================================================

    public RoomBookingDto convertirEntidadADto(ReservaSala reserva) {
        RoomBookingDto dto = new RoomBookingDto();
        dto.setIdReserva(reserva.getIdReserva());

        if (reserva.getSala() != null) {
            dto.setIdSala(reserva.getSala().getIdSala());
        }
        if (reserva.getUsuario() != null) {
            dto.setSerialIdentidad(reserva.getUsuario().getSerialIdentidad());
        }

        dto.setFecha(reserva.getFecha());
        dto.setHoraInicio(reserva.getHoraInicio());
        dto.setHoraFin(reserva.getHoraFin());
        dto.setComentarios(reserva.getComentarios());

        if (reserva.getSerialesInvitados() != null && !reserva.getSerialesInvitados().isEmpty()) {
            dto.setSerialesInvitados(String.join(", ", reserva.getSerialesInvitados()));
        } else {
            dto.setSerialesInvitados("");
        }

        return dto;
    }

    // =========================================================================
    // FUNCIONES AUXILIARES DE REGLAS Y ESTRUCTURA
    // =========================================================================

    public boolean existeReserva(Long idReserva) {
        if (idReserva == null) {
            return false;
        }
        return roomBookingRepository.existsById(idReserva);
    }

    public boolean existeSala(String idSala) {
        if (idSala == null || idSala.isBlank()) {
            return false;
        }
        return salaRepository.existsById(idSala.trim());
    }

    public boolean existeUsuario(String serialIdentidad) {
        try {
            usuarioService.obtenerUsuario(serialIdentidad.trim());
            return true;
        } catch (ResourceNotFoundException e) {
            return false;
        }
    }

    public boolean esUsuarioValidoParaReserva(String serialIdentidad) {
        Usuario usuario = usuarioService.obtenerUsuario(serialIdentidad.trim());
        if (usuario == null || !Boolean.TRUE.equals(usuario.getActivo())) {
            return false;
        }
        CargoUsuario cargo = usuario.getCargo();
        return cargo == CargoUsuario.DOCENTE || cargo == CargoUsuario.ADMINISTRATIVO;
    }

    public boolean estaEnHorarioHabil(LocalTime horaInicio, LocalTime horaFin) {
        return !horaInicio.isBefore(HORA_APERTURA) && !horaFin.isAfter(HORA_CIERRE);
    }

    public boolean haySobrelapamiento(String idSala, LocalDate fecha, LocalTime horaInicio, LocalTime horaFin, Long idExcluir) {
        List<ReservaSala> reservasDelDia = roomBookingRepository.findBySala_IdSalaAndFecha(idSala, fecha);

        return reservasDelDia.stream()
                .filter(r -> r.getEstado() != EstadoReservaSala.CANCELADA)
                .filter(r -> idExcluir == null || !idExcluir.equals(r.getIdReserva()))
                .anyMatch(r -> horaInicio.isBefore(r.getHoraFin()) && horaFin.isAfter(r.getHoraInicio()));
    }

    public boolean estaCancelada(Long idReserva) {
        if (idReserva == null) {
            return false;
        }

        return roomBookingRepository.findById(idReserva)
                .map(reserva -> reserva.getEstado() == EstadoReservaSala.CANCELADA)
                .orElse(false);
    }

    public boolean esFechaYHoraValida(LocalDate fecha, LocalTime horaInicio) {
        if (fecha == null || horaInicio == null) {
            return false;
        }

        LocalDateTime inicioReserva = LocalDateTime.of(fecha, horaInicio);
        return !inicioReserva.isBefore(LocalDateTime.now());
    }


    @Transactional(readOnly = true)
    public List<RoomBookingDto> listarReservasActivas() {
        return roomBookingRepository.findAll().stream()
                .filter(reserva -> reserva.getEstado() != EstadoReservaSala.CANCELADA)
                .map(this::convertirEntidadADto)
                .toList();
    }
    
    @Transactional(readOnly = true)
    public List<String> listarIdsSalas() {
        return salaRepository.findAll().stream()
                .map(Sala::getIdSala)
                .sorted()
                .toList();
    }

    @Transactional(readOnly = true)
    public List<RoomBookingDto> listarReservasActivasPorSala(String idSala) {
        if (idSala == null || idSala.isBlank()) {
            return listarReservasActivas();
        }
        String filtro = idSala.trim();
        return roomBookingRepository.findAll().stream()
                .filter(reserva -> reserva.getEstado() != EstadoReservaSala.CANCELADA)
                .filter(reserva -> reserva.getSala() != null
                        && filtro.equalsIgnoreCase(reserva.getSala().getIdSala()))
                .map(this::convertirEntidadADto)
                .toList();
    }
}