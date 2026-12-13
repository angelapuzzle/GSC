package com.gsc.gsc.controller;

import com.gsc.gsc.dto.AsignacionPcDto;
import com.gsc.gsc.model.AppUser;
import com.gsc.gsc.model.Computador;
import com.gsc.gsc.model.Sala;
import com.gsc.gsc.model.enums.DisponibilidadComputador;
import com.gsc.gsc.model.enums.DisponibilidadSala;
import com.gsc.gsc.service.AppUserAuthService;
import com.gsc.gsc.service.RoomStatusManager;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.security.Principal;

import java.util.List;

@Controller
@RequestMapping("/sala")
public class RoomStatusController {

    private final RoomStatusManager roomStatusManager;

    private final AppUserAuthService appUserAuthService;

    RoomStatusController(RoomStatusManager roomStatusManager, AppUserAuthService appUserAuthService) {
        this.roomStatusManager = roomStatusManager;
        this.appUserAuthService = appUserAuthService;
    }

    @GetMapping("/registro")
    public String mostrarFormularioRegistro(
            @RequestParam(name = "tipoAccion", defaultValue = "INGRESO") String tipoAccion,
            Model model,
            Principal principal) {

        AppUser user = appUserAuthService.findByUsername(principal.getName());
        DisponibilidadComputador estadoFiltro = DisponibilidadComputador.DISPONIBLE;
        if ("SALIDA".equalsIgnoreCase(tipoAccion)) {
            estadoFiltro = DisponibilidadComputador.OCUPADO;
        }

        model.addAttribute("tipoAccionActual", tipoAccion.toUpperCase());
        model.addAttribute("equiposHabilitados", roomStatusManager.obtenerEquiposDeSalaActualPorEstado(user, estadoFiltro));
        return "views/UserRegistrationGUI";
    }


    @PostMapping("/registrar")
    public String procesarRegistro(@ModelAttribute AsignacionPcDto dto, Model model, Principal principal) {
        AppUser user = appUserAuthService.findByUsername(principal.getName());
        String resultado = roomStatusManager.procesarIngresoOSalida(dto);

        String tipoAccion = "INGRESO";
        if (dto.getTipoAccion() != null) {
            tipoAccion = dto.getTipoAccion().toUpperCase();
        }

        DisponibilidadComputador estadoFiltro = DisponibilidadComputador.DISPONIBLE;
        if ("SALIDA".equals(tipoAccion)) {
            estadoFiltro = DisponibilidadComputador.OCUPADO;
        }
        model.addAttribute("resultado", resultado);
        model.addAttribute("tipoAccionActual", tipoAccion);
        model.addAttribute("equiposHabilitados", roomStatusManager.obtenerEquiposDeSalaActualPorEstado(user, estadoFiltro));
        return "views/UserRegistrationGUI";
    }

    @GetMapping("/monitoreo")
    public String mostrarMonitoreoSala(@RequestParam(name = "idSala", required = false) String idSala, Model model) {
        List<Sala> salas = roomStatusManager.obtenerTodasLasSalas();
        model.addAttribute("salas", salas);

        if (idSala == null || idSala.isBlank()) {
            idSala = salas.get(0).getIdSala();
        } else {
            boolean existeSala = false;
            for (Sala s : salas) {
                if (s.getIdSala().equals(idSala)) {
                    existeSala = true;
                    break;
                }
            }
            if (!existeSala) {
                return "redirect:/sala/monitoreo";
            }
        }

        List<Computador> equipos = roomStatusManager.obtenerEquiposPorSala(idSala);

        model.addAttribute("salaActual", idSala);
        model.addAttribute("computadoresSala", equipos);
        model.addAttribute("totalEquipos", equipos.size());
        model.addAttribute("totalDisponibles", roomStatusManager.contarPorEstado(equipos, DisponibilidadComputador.DISPONIBLE));
        model.addAttribute("totalOcupados", roomStatusManager.contarPorEstado(equipos, DisponibilidadComputador.OCUPADO));
        
        Sala salaSeleccionada = null;
        for (Sala s : salas) {
            if (s.getIdSala().equals(idSala)) {
                salaSeleccionada = s;
                break;
            }
        }
        model.addAttribute("salaSeleccionada", salaSeleccionada);

        return "views/RoomMonitoringGUI";
    }


    @PostMapping("/cambiar-estado")
    public String cambiarEstadoComputador(
            @RequestParam("idSala") String idSala,
            @RequestParam("numComputador") Integer numComputador,
            @RequestParam("nuevoEstado") DisponibilidadComputador nuevoEstado) {

        roomStatusManager.cambiarEstadoComputador(idSala, numComputador, nuevoEstado);
        return "redirect:/sala/monitoreo?idSala=" + idSala;
    }
    
    @PostMapping("/cambiar-estado-sala")
    public String cambiarEstadoSala(
            @RequestParam("idSala") String idSala,
            @RequestParam("nuevoEstado") DisponibilidadSala nuevoEstado) {

        roomStatusManager.cambiarEstadoSala(idSala, nuevoEstado);
        return "redirect:/sala/monitoreo?idSala=" + idSala;
    }

}