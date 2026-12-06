package com.hotel.reservation.common.exception;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void notFoundReturns404() {
        ResponseEntity<ApiError> res = handler.handleNotFound(new ResourceNotFoundException("Room 12 not found"));
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(res.getBody().message()).isEqualTo("Room 12 not found");
    }

    @Test
    void businessRuleReturns409() {
        ResponseEntity<ApiError> res = handler.handleBusinessRule(new BusinessRuleException("Dates overlap"));
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void unexpectedErrorHidesDetails() {
        ResponseEntity<ApiError> res = handler.handleUnexpected(new IllegalStateException("db password leaked"));
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(res.getBody().message()).doesNotContain("db password");
    }

    @Test
    void unknownUrlReturns404NotServerError() throws Exception {
        org.springframework.test.web.servlet.MockMvc mvc =
                org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup(new Object())
                        .setControllerAdvice(handler).build();
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/nothing-here"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isNotFound());
    }
}
