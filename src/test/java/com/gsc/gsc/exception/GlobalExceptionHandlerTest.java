package com.gsc.gsc.exception;

import com.gsc.gsc.dto.ApiResponseDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GlobalExceptionHandlerTest {

    private GlobalExceptionHandler handler;

    @BeforeEach
    void setUp() {
        handler = new GlobalExceptionHandler();
    }

    @Test
    void shouldReturn404WhenResourceNotFoundExceptionIsThrown() {
        var ex = new ResourceNotFoundException("Sala no encontrada");

        ResponseEntity<ApiResponseDto> response = handler.handleResourceNotFoundException(ex);

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertNotNull(response.getBody());
        assertFalse(response.getBody().isSuccess());
        assertEquals("Sala no encontrada", response.getBody().getMessage());
    }

    @Test
    void shouldReturn400WhenInvalidUserStateExceptionIsThrown() {
        var ex = new InvalidUserStateException("Usuario inactivo");

        ResponseEntity<ApiResponseDto> response = handler.handleInvalidUserStateException(ex);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
        assertFalse(response.getBody().isSuccess());
        assertEquals("Usuario inactivo", response.getBody().getMessage());
    }

    @Test
    void shouldReturn409WhenResourceAlreadyExistsExceptionIsThrown() {
        var ex = new ResourceAlreadyExistsException("El correo ya está registrado");

        ResponseEntity<ApiResponseDto> response = handler.handleResourceAlreadyExistsException(ex);

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertNotNull(response.getBody());
        assertFalse(response.getBody().isSuccess());
        assertEquals("El correo ya está registrado", response.getBody().getMessage());
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldReturn400WithFieldErrorsWhenMethodArgumentNotValidExceptionIsThrown() {
        MethodArgumentNotValidException ex = mock(MethodArgumentNotValidException.class);
        BindingResult bindingResult = mock(BindingResult.class);

        List<FieldError> fieldErrors = List.of(
                new FieldError("registerRequest", "email", "Debe ser un correo válido"),
                new FieldError("registerRequest", "password", "No puede estar vacía")
        );

        when(ex.getBindingResult()).thenReturn(bindingResult);
        when(bindingResult.getFieldErrors()).thenReturn(fieldErrors);

        ResponseEntity<Object> response = handler.handleValidationExceptions(ex);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertInstanceOf(Map.class, response.getBody());

        Map<String, Object> body = (Map<String, Object>) response.getBody();
        assertEquals(false, body.get("success"));
        assertEquals("Errores de validación en la solicitud", body.get("message"));

        Map<String, String> errors = (Map<String, String>) body.get("errors");
        assertEquals("Debe ser un correo válido", errors.get("email"));
        assertEquals("No puede estar vacía", errors.get("password"));
    }
}