package com.gsc.gsc.controller;

import com.gsc.gsc.model.enums.EstadoReservaSala;
import com.gsc.gsc.service.RoomHistoryService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;

@Controller
@RequestMapping("/historial/sala")
@PreAuthorize("hasAnyRole('ADMIN', 'MONITOR')")
public class RoomHistoryController {

    private final RoomHistoryService roomHistoryService;

    public RoomHistoryController(RoomHistoryService roomHistoryService) {
        this.roomHistoryService = roomHistoryService;
    }

    @GetMapping
    public String mostrarHistorial(
            @RequestParam(required = false) String sala,
            @RequestParam(required = false) String responsable,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate fecha,
            @RequestParam(required = false) String estado,
            Authentication authentication,
            Model model) {
        EstadoReservaSala estadoSeleccionado = parsearEstado(estado);
        boolean administrador = esAdministrador(authentication);

        model.addAttribute("historial", roomHistoryService.buscar(
                sala, responsable, fecha, estadoSeleccionado, administrador));
        model.addAttribute("salas", roomHistoryService.obtenerSalas());
        model.addAttribute("estados", Arrays.asList(EstadoReservaSala.values()));
        model.addAttribute("esAdministrador", administrador);
        model.addAttribute("filtroSala", sala == null ? "" : sala);
        model.addAttribute("filtroResponsable", responsable == null ? "" : responsable);
        model.addAttribute("filtroFecha", fecha == null ? "" : fecha.format(DateTimeFormatter.ISO_LOCAL_DATE));
        model.addAttribute("filtroEstado", estadoSeleccionado);
        return "views/RoomHistoryGUI";
    }

    @PostMapping("/{id}/actualizar")
    public String actualizarRegistro(
            @PathVariable Long id,
            @RequestParam String estado,
            @RequestParam(required = false) String comentario,
            @RequestParam(required = false) String salaFiltro,
            @RequestParam(required = false) String responsableFiltro,
            @RequestParam(required = false) String fechaFiltro,
            @RequestParam(required = false) String estadoFiltro,
            RedirectAttributes redirectAttributes) {
        try {
            roomHistoryService.actualizar(id, EstadoReservaSala.valueOf(estado), comentario);
            redirectAttributes.addFlashAttribute("mensajeExito", "Registro actualizado correctamente.");
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("mensajeError", e.getMessage());
        }

        redirectAttributes.addAttribute("sala", salaFiltro);
        redirectAttributes.addAttribute("responsable", responsableFiltro);
        redirectAttributes.addAttribute("fecha", fechaFiltro);
        redirectAttributes.addAttribute("estado", estadoFiltro);
        return "redirect:/historial/sala";
    }

    private boolean esAdministrador(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
    }

    private EstadoReservaSala parsearEstado(String estado) {
        if (estado == null || estado.isBlank()) {
            return null;
        }
        try {
            return EstadoReservaSala.valueOf(estado);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}