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
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.gsc.gsc.dto.AuthDtos.RegisterAppUserDto;
import com.gsc.gsc.exception.ResourceAlreadyExistsException;
import com.gsc.gsc.model.AppUser;
import com.gsc.gsc.repository.AppUserRepository;

@ExtendWith(MockitoExtension.class)
class AppUserAuthServiceTest {

    @Mock
    private AppUserRepository appUserRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private AppUserAuthService appUserAuthService;

    private AppUser adminUser;

    @BeforeEach
    void setUp() {
        adminUser = new AppUser();
        adminUser.setUsername("admin");
        adminUser.setPassword("$2a$10$encodedPasswordHash");
        adminUser.setRole("ADMIN");
    }

    @Test
    @DisplayName("loadUserByUsername construye UserDetails o lanza UsernameNotFoundException")
    void testLoadUserByUsername() {
        when(appUserRepository.findByUsername("admin")).thenReturn(Optional.of(adminUser));
        when(appUserRepository.findByUsername("desconocido")).thenReturn(Optional.empty());

        UserDetails details = appUserAuthService.loadUserByUsername("admin");
        assertEquals("admin", details.getUsername());
        assertEquals("$2a$10$encodedPasswordHash", details.getPassword());
        assertTrue(details.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority())));

        assertThrows(UsernameNotFoundException.class,
                () -> appUserAuthService.loadUserByUsername("desconocido"));
    }

    @Test
    @DisplayName("findByUsername retorna AppUser existente o lanza UsernameNotFoundException")
    void testFindByUsername() {
        when(appUserRepository.findByUsername("admin")).thenReturn(Optional.of(adminUser));
        when(appUserRepository.findByUsername("noexiste")).thenReturn(Optional.empty());

        AppUser encontrado = appUserAuthService.findByUsername("admin");
        assertEquals("admin", encontrado.getUsername());

        assertThrows(UsernameNotFoundException.class,
                () -> appUserAuthService.findByUsername("noexiste"));
    }

    @Test
    @DisplayName("existsUsers retorna true cuando hay registros y false cuando esta vacio")
    void testExistsUsers() {
        when(appUserRepository.count()).thenReturn(2L);
        assertTrue(appUserAuthService.existsUsers());

        when(appUserRepository.count()).thenReturn(0L);
        assertFalse(appUserAuthService.existsUsers());
    }

    @Test
    @DisplayName("registrarUsuario encripta contrasena con BCrypt y valida duplicados")
    void testRegistrarUsuario() {
        when(appUserRepository.existsByUsername("monitor1")).thenReturn(false);
        when(passwordEncoder.encode("clave123")).thenReturn("$2a$10$hashedClave123");
        when(appUserRepository.save(any(AppUser.class))).thenAnswer(i -> i.getArgument(0));

        RegisterAppUserDto dto = new RegisterAppUserDto("monitor1", "clave123", "MONITOR");
        AppUser guardado = appUserAuthService.registrarUsuario(dto);

        assertEquals("monitor1", guardado.getUsername());
        assertEquals("$2a$10$hashedClave123", guardado.getPassword());
        assertEquals("MONITOR", guardado.getRole());

        when(appUserRepository.existsByUsername("monitor1")).thenReturn(true);
        assertThrows(ResourceAlreadyExistsException.class,
                () -> appUserAuthService.registrarUsuario("monitor1", "clave123", "MONITOR"));
    }
}