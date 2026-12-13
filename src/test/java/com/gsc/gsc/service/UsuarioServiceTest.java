package com.gsc.gsc.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.gsc.gsc.dto.UserDtos.UserCreateRequestDto;
import com.gsc.gsc.dto.UserDtos.UserPatchRequestDto;
import com.gsc.gsc.exception.InvalidUserStateException;
import com.gsc.gsc.exception.ResourceAlreadyExistsException;
import com.gsc.gsc.exception.ResourceNotFoundException;
import com.gsc.gsc.model.Usuario;
import com.gsc.gsc.model.enums.CargoUsuario;
import com.gsc.gsc.repository.UsuarioRepository;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @InjectMocks
    private UsuarioService usuarioService;

    private Usuario usuarioActivo;

    @BeforeEach
    void setUp() {
        usuarioActivo = new Usuario();
        usuarioActivo.setSerialIdentidad("1001");
        usuarioActivo.setNombre("Ana");
        usuarioActivo.setApellido("Lopez");
        usuarioActivo.setActivo(true);
        usuarioActivo.setCargo(CargoUsuario.ESTUDIANTE);
    }

    @Test
    @DisplayName("obtenerUsuario retorna el usuario si existe o lanza ResourceNotFoundException")
    void testObtenerUsuario() {
        when(usuarioRepository.findById("1001")).thenReturn(Optional.of(usuarioActivo));
        when(usuarioRepository.findById("9999")).thenReturn(Optional.empty());

        Usuario encontrado = usuarioService.obtenerUsuario("1001");
        assertEquals("Ana", encontrado.getNombre());

        assertThrows(ResourceNotFoundException.class, () -> usuarioService.obtenerUsuario("9999"));
    }

    @Test
    @DisplayName("validarUsuarioActivo valida usuario activo, nulo, inactivo o con activo null")
    void testValidarUsuarioActivo() {
        assertDoesNotThrow(() -> usuarioService.validarUsuarioActivo(usuarioActivo));

        assertThrows(IllegalArgumentException.class, () -> usuarioService.validarUsuarioActivo((Usuario) null));

        Usuario inactivo = new Usuario();
        inactivo.setSerialIdentidad("1002");
        inactivo.setActivo(false);
        assertThrows(InvalidUserStateException.class, () -> usuarioService.validarUsuarioActivo(inactivo));

        Usuario activoNull = new Usuario();
        activoNull.setSerialIdentidad("1003");
        activoNull.setActivo(null);
        assertThrows(InvalidUserStateException.class, () -> usuarioService.validarUsuarioActivo(activoNull));

        when(usuarioRepository.findById("1001")).thenReturn(Optional.of(usuarioActivo));
        assertDoesNotThrow(() -> usuarioService.validarUsuarioActivo("1001"));
    }

    @Test
    @DisplayName("crearUsuario guarda nuevo usuario o lanza ResourceAlreadyExistsException si ya existe")
    void testCrearUsuario() {
        UserCreateRequestDto dto = new UserCreateRequestDto(
                "2001", "Carlos", "Ruiz", true, "DOCENTE");

        when(usuarioRepository.existsById("2001")).thenReturn(false);
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(i -> i.getArgument(0));

        Usuario creado = usuarioService.crearUsuario(dto);
        assertEquals("2001", creado.getSerialIdentidad());
        assertEquals("Carlos", creado.getNombre());
        assertEquals(CargoUsuario.DOCENTE, creado.getCargo());

        when(usuarioRepository.existsById("2001")).thenReturn(true);
        assertThrows(ResourceAlreadyExistsException.class, () -> usuarioService.crearUsuario(dto));
    }

    @Test
    @DisplayName("actualizarUsuario actualiza campos no nulos y lanza excepcion si no existe")
    void testActualizarUsuario() {
        UserPatchRequestDto patchCompleto = new UserPatchRequestDto(
                "1001", "Ana Maria", "Gomez", false, "ADMINISTRATIVO");

        when(usuarioRepository.findById("1001")).thenReturn(Optional.of(usuarioActivo));
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(i -> i.getArgument(0));

        Usuario actualizado = usuarioService.actualizarUsuario(patchCompleto);
        assertEquals("Ana Maria", actualizado.getNombre());
        assertEquals("Gomez", actualizado.getApellido());
        assertFalse(actualizado.getActivo());
        assertEquals(CargoUsuario.ADMINISTRATIVO, actualizado.getCargo());

        UserPatchRequestDto patchVacio = new UserPatchRequestDto("1001", null, null, null, null);
        Usuario sinCambios = usuarioService.actualizarUsuario(patchVacio);
        assertEquals("Ana Maria", sinCambios.getNombre());

        UserPatchRequestDto noExiste = new UserPatchRequestDto("9999", "X", null, null, null);
        when(usuarioRepository.findById("9999")).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> usuarioService.actualizarUsuario(noExiste));
    }

    @Test
    @DisplayName("eliminarUsuario elimina usuario existente o lanza ResourceNotFoundException")
    void testEliminarUsuario() {
        when(usuarioRepository.findById("1001")).thenReturn(Optional.of(usuarioActivo));
        usuarioService.eliminarUsuario("1001");
        verify(usuarioRepository, times(1)).delete(usuarioActivo);

        when(usuarioRepository.findById("9999")).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> usuarioService.eliminarUsuario("9999"));
    }
}