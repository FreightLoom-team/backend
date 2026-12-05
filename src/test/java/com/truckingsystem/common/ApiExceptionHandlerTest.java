package com.truckingsystem.common;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ApiExceptionHandlerTest {
    private final ApiExceptionHandler handler = new ApiExceptionHandler();

    @Test
    void mapsMissingRoutesToNotFound() {
        ResponseEntity<ProblemDetail> response =
                handler.handleRouteNotFound(new ResourceNotFoundException("Missing load"));

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertEquals("The requested URL was not found", response.getBody().getDetail());
    }

    @Test
    void hidesUnexpectedExceptionDetailsFromClients() {
        ResponseEntity<ProblemDetail> response =
                handler.handleUnexpectedException(new IllegalStateException("database credentials"));

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        assertEquals("An unexpected error occurred", response.getBody().getDetail());
    }
}
