package com.example.hellospring.web;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;

import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.*;

class ApiExceptionHandlerTest {
    private final ApiExceptionHandler handler = new ApiExceptionHandler();

    @Test
    void distinguishesDatabaseStatesAndHidesInternalDetails() {
        assertEquals(HttpStatus.CONFLICT, handler.handleIntegrity(violation("23505")).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, handler.handleIntegrity(violation("22001")).getStatusCode());
        var internal = handler.handleIntegrity(violation("23502"));
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, internal.getStatusCode());
        assertEquals("Could not save the record", internal.getBody().get("error"));
    }

    private DataIntegrityViolationException violation(String state) {
        return new DataIntegrityViolationException("database detail", new SQLException("database detail", state));
    }
}
