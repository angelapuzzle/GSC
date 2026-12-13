package com.gsc.gsc.controller;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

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
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));

        List<ReservaComputador> historial = historyRegistryService.obtenerHistorial(fecha);

        if (historial != null) {
            if (documento != null && !documento.isBlank()) {
                String busqueda = documento.trim().toLowerCase();
                historial = historial.stream().filter(reg -> {
                    if (reg.getUsuario() == null) {
                        return false;
                    }
                    boolean coincideNombre = reg.getUsuario().getNombreCompleto() != null
                            && reg.getUsuario().getNombreCompleto().toLowerCase().contains(busqueda);
                    boolean coincideDocumento = esAdmin
                            && reg.getUsuario().getSerialIdentidad() != null
                            && reg.getUsuario().getSerialIdentidad().toLowerCase().contains(busqueda);
                    return coincideNombre || coincideDocumento;
                }).collect(Collectors.toList());
            }

            if (fecha != null && !fecha.toString().isBlank()) {
                historial = historial.stream()
                        .filter(reg -> fecha.equals(reg.getFecha()))
                        .collect(Collectors.toList());
            }

            if (sala != null && !sala.isBlank()) {
                String salaBusqueda = sala.trim().toLowerCase();
                historial = historial.stream()
                        .filter(reg -> reg.getComputador() != null &&
                                reg.getComputador().getSala() != null &&
                                reg.getComputador().getSala().getIdSala() != null &&
                                reg.getComputador().getSala().getIdSala().toLowerCase().contains(salaBusqueda))
                        .collect(Collectors.toList());
            }

            if (puesto != null) {
                historial = historial.stream()
                        .filter(reg -> reg.getComputador() != null &&
                                puesto.equals(reg.getComputador().getNumComputador()))
                        .collect(Collectors.toList());
            }

            if (estado != null && !estado.isBlank()) {
                historial = historial.stream()
                        .filter(reg -> estado.equalsIgnoreCase(reg.getEstadoReserva()))
                        .collect(Collectors.toList());
            }
        }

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