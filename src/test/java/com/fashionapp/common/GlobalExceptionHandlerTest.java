package com.fashionapp.common;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.InvalidDataAccessResourceUsageException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.CannotGetJdbcConnectionException;

import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void returnsConflictOnDuplicateDatabaseEntryWithoutLeakingSql() {
        DataIntegrityViolationException ex = new DataIntegrityViolationException(
                "could not execute statement",
                new SQLException("Duplicate entry 'test@example.com' for key 'users.email'")
        );

        var response = handler.handleDataIntegrityViolation(ex);
        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertNotNull(response.getBody());
        assertFalse(response.getBody().getMessage().contains("Duplicate entry"));
    }

    @Test
    void returnsServiceUnavailableOnJdbcConnectionFailure() {
        CannotGetJdbcConnectionException ex = new CannotGetJdbcConnectionException(
                "Failed to obtain JDBC Connection; Communications link failure"
        );

        var response = handler.handleDatabaseConnectionFailure(ex);
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
        assertNotNull(response.getBody());
        assertFalse(response.getBody().getMessage().contains("jdbc:"));
    }

    @Test
    void returnsGatewayTimeoutOnDatabaseQueryTimeout() {
        var response = handler.handleDatabaseTimeout(new QueryTimeoutException("Statement timed out"));
        assertEquals(HttpStatus.GATEWAY_TIMEOUT, response.getStatusCode());
    }

    @Test
    void returnsSchemaMessageOnMissingTableOrInvalidSql() {
        var response = handler.handleDatabaseResourceUsage(
                new InvalidDataAccessResourceUsageException("Table 'shopeasy_db.orders' doesn't exist")
        );
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        assertNotNull(response.getBody());
        assertFalse(response.getBody().getMessage().contains("shopeasy_db"));
    }
}
