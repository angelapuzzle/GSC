package com.gsc.gsc.controller;

import java.util.List;
import com.gsc.gsc.dto.RoomBookingDto;
import com.gsc.gsc.exception.InvalidUserStateException;
import com.gsc.gsc.exception.ResourceNotFoundException;
import com.gsc.gsc.service.RoomBookingService;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/sala/reservas")
public class RoomBookingController {

    private final RoomBookingService roomBookingService;

    public RoomBookingController(RoomBookingService roomBookingService) {
        this.roomBookingService = roomBookingService;
    }

    @GetMapping
    public String mostrarFormulario(@RequestParam(value = "idSala", required = false) String idSala,
                                    Model model) {
        String salaLimpia = (idSala != null && !idSala.isBlank()) ? idSala.trim() : "";

        if (!model.containsAttribute("reservaDto")) {
            RoomBookingDto dto = new RoomBookingDto();
            if (!salaLimpia.isEmpty()) {
                dto.setIdSala(salaLimpia);
            }
            model.addAttribute("reservaDto", dto);
        }

        model.addAttribute("salaSeleccionada", salaLimpia);
        model.addAttribute("salas", roomBookingService.listarIdsSalas());
        return "views/RoomBookingGUI";
    }

    @PostMapping
    public String crearReserva(@Valid @ModelAttribute("reservaDto") RoomBookingDto reservaDto,
                               BindingResult bindingResult,
                               RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            String mensaje = bindingResult.getFieldErrors().get(0).getDefaultMessage();
            redirectAttributes.addFlashAttribute("mensajeError", mensaje);
            redirectAttributes.addFlashAttribute("reservaDto", reservaDto);
            return "redirect:/sala/reservas";
        }

        try {
            roomBookingService.registrarReserva(reservaDto);
            redirectAttributes.addFlashAttribute("mensajeExito", "Reserva registrada correctamente.");
        } catch (IllegalArgumentException | IllegalStateException |
                 ResourceNotFoundException | InvalidUserStateException e) {
            redirectAttributes.addFlashAttribute("mensajeError", e.getMessage());
            redirectAttributes.addFlashAttribute("reservaDto", reservaDto);
        } catch (DataIntegrityViolationException e) {
            redirectAttributes.addFlashAttribute("mensajeError", "El ID de la sala o del usuario no existe en la base de datos.");
            redirectAttributes.addFlashAttribute("reservaDto", reservaDto);
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("mensajeError", "Ocurrió un error inesperado al guardar la reserva.");
            redirectAttributes.addFlashAttribute("reservaDto", reservaDto);
        }

        return "redirect:/sala/reservas";
    }

    @GetMapping("/buscar/{id}")
    @ResponseBody
    public ResponseEntity<?> buscarReserva(@PathVariable("id") Long id) {
        try {
            RoomBookingDto filtro = new RoomBookingDto();
            filtro.setIdReserva(id);
            RoomBookingDto resultado = roomBookingService.buscarReserva(filtro);
            return ResponseEntity.ok(resultado);
        } catch (IllegalArgumentException | ResourceNotFoundException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Ocurrió un error inesperado al consultar la reserva.");
        }
    }

    @PostMapping("/editar")
    public String editarReserva(@Valid @ModelAttribute("reservaDto") RoomBookingDto reservaDto,
                                BindingResult bindingResult,
                                RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            String mensaje = bindingResult.getFieldErrors().get(0).getDefaultMessage();
            redirectAttributes.addFlashAttribute("mensajeError", mensaje);
            return "redirect:/sala/reservas";
        }

        try {
            roomBookingService.actualizarReserva(reservaDto);
            redirectAttributes.addFlashAttribute("mensajeExito",
                    "Reserva #" + reservaDto.getIdReserva() + " actualizada correctamente.");
        } catch (IllegalArgumentException | IllegalStateException |
                 ResourceNotFoundException | InvalidUserStateException e) {
            redirectAttributes.addFlashAttribute("mensajeError", e.getMessage());
        } catch (DataIntegrityViolationException e) {
            redirectAttributes.addFlashAttribute("mensajeError",
                    "El ID de la sala o del usuario no existe en la base de datos.");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("mensajeError",
                    "Ocurrió un error inesperado al actualizar la reserva.");
        }
        return "redirect:/sala/reservas";
    }

    @PostMapping("/eliminar")
    public String cancelarReserva(@RequestParam("idReserva") Long idReserva,
                                  RedirectAttributes redirectAttributes) {
        try {
            roomBookingService.cancelarReserva(idReserva);
            redirectAttributes.addFlashAttribute("mensajeExito",
                    "Reserva #" + idReserva + " cancelada correctamente.");
        } catch (IllegalArgumentException | IllegalStateException | ResourceNotFoundException e) {
            redirectAttributes.addFlashAttribute("mensajeError", e.getMessage());
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("mensajeError",
                    "Ocurrió un error inesperado al cancelar la reserva.");
        }
        return "redirect:/sala/reservas";
    }

    @GetMapping("/listar")
    @ResponseBody
    public ResponseEntity<List<RoomBookingDto>> listarReservas(
            @RequestParam(value = "idSala", required = false) String idSala) {
        return ResponseEntity.ok(roomBookingService.listarReservasActivasPorSala(idSala));
    }
}