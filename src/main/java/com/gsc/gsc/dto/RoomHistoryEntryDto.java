package com.gsc.gsc.dto;

import com.gsc.gsc.model.enums.EstadoReservaSala;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

public class RoomHistoryEntryDto {

    private final Long id;
    private final String sala;
    private final String responsable;
    private final String documento;
    private final LocalDate fecha;
    private final LocalTime horaInicio;
    private final LocalTime horaFin;
    private final EstadoReservaSala estado;
    private final String comentarios;

    public RoomHistoryEntryDto(Long id, String sala, String responsable, String documento,
                               LocalDate fecha, LocalTime horaInicio, LocalTime horaFin,
                               EstadoReservaSala estado, String comentarios) {
        this.id = id;
        this.sala = sala;
        this.responsable = responsable;
        this.documento = documento;
        this.fecha = fecha;
        this.horaInicio = horaInicio;
        this.horaFin = horaFin;
        this.estado = estado;
        this.comentarios = comentarios;
    }

    public RoomHistoryEntryDto(Long id, String sala, String responsable, LocalDate fecha,
                               LocalTime horaInicio, LocalTime horaFin,
                               EstadoReservaSala estado, String comentarios) {
        this(id, sala, responsable, null, fecha, horaInicio, horaFin, estado, comentarios);
    }

    public Long getId() {
        return id;
    }

    public String getSala() {
        return sala;
    }

    public String getResponsable() {
        return responsable;
    }

    public String getDocumento() {
        return documento;
    }

    public LocalDate getFecha() {
        return fecha;
    }

    public LocalTime getHoraInicio() {
        return horaInicio;
    }

    public LocalTime getHoraFin() {
        return horaFin;
    }

    public String getHorario() {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("HH:mm");
        return horaInicio.format(formatter) + " - " + horaFin.format(formatter);
    }

    public EstadoReservaSala getEstado() {
        return estado;
    }

    public String getComentarios() {
        return comentarios;
    }
}