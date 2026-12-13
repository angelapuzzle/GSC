package com.gsc.gsc.controller;

import java.time.LocalDate;
import java.util.List;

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

import com.gsc.gsc.model.ReservaComputador;
import com.gsc.gsc.service.HistoryRegistryService;

@Controller
@RequestMapping("/historial")
public class HistoryController {

    private final HistoryRegistryService historyRegistryService;

    HistoryController(HistoryRegistryService historyRegistryService) {
        this.historyRegistryService = historyRegistryService;
    }

    @PreAuthorize("hasRole('ADMIN') or hasRole('MONITOR')")
    @GetMapping
    public String verHistorial(
            @RequestParam(required = false) String documento,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
            @RequestParam(required = false) String sala,
            @RequestParam(required = false) Integer puesto,
            @RequestParam(required = false) String estado,
            Authentication authentication,
            Model model) {

        boolean esAdmin = authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));

        List<ReservaComputador> historial = historyRegistryService.obtenerHistorialFiltrado(
                (esAdmin ? documento : null), fecha, sala, puesto, estado);

        model.addAttribute("historial", historial);
        model.addAttribute("esAdmin", esAdmin);
        return "views/HistoryViewerGUI";
    }

    @PreAuthorize("hasRole('ADMIN') or hasRole('MONITOR')")
    @PostMapping("/{idReserva}/comentario")
    public String guardarComentario(
            @PathVariable Long idReserva,
            @RequestParam(value = "comentarios", required = false) String comentarios) {
        historyRegistryService.agregarComentario(idReserva, comentarios);
        return "redirect:/historial";
    }
}