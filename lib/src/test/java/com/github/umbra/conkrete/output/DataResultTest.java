package com.github.umbra.conkrete.output;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.Test;

class DataResultTest {
    // Constructors
    @Test
    void successConstructorCreatesSuccessfulResult() {
        DataResult<String> result = new DataResult<>("payload");

        assertEquals(Result.Status.SUCCEEDED, result.status());
        assertEquals(true, result.success());
        assertEquals(null, result.error());
        assertEquals("payload", result.data());
    }

    @Test
    void exceptionConstructorStoresTheSameException() {
        Exception error = new IllegalStateException("operation failed");
        DataResult<String> result = new DataResult<>(error);

        assertEquals(false, result.success());
        assertEquals(Result.Status.FAILED, result.status());
        assertSame(error, result.error());
        assertEquals(true, result.containsException());
        assertThrows(DataResult.EmptyDataResultException.class, result::data);
    }

    @Test
    void nullExceptionConstructorCreatesFailureWithoutAnAttachedException() {
        DataResult<String> result = new DataResult<>((Exception) null);

        assertEquals(false, result.success());
        assertEquals(Result.Status.FAILED, result.status());
        assertEquals(null, result.error());
        assertEquals(false, result.containsException());
        assertThrows(DataResult.EmptyDataResultException.class, result::data);
    }

    // Getters
    @Test
    void dataGetterReturnsStoredData() {
        List<String> data = List.of("one", "two", "three");
        DataResult<List<String>> result = new DataResult<>(data);

        assertSame(data, result.data());
    }

    @Test
    void dataGetterReturnsNullWhenSuccessfulResultStoresNullData() {
        DataResult<String> result = new DataResult<>((String) null);

        assertNull(result.data());
    }

    @Test
    void dataGetterThrowsEmptyDataResultExceptionOnFailedResult() {
        DataResult<String> result = new DataResult<>(new RuntimeException("failure"));

        DataResult.EmptyDataResultException exception = assertThrows(
                DataResult.EmptyDataResultException.class,
                result::data);

        assertEquals("Tried to get data from failed DataResult instance.", exception.getMessage());
    }

    @Test
    void dataGetterThrowsOnFailedResultWithoutAttachedException() {
        DataResult<String> result = new DataResult<>((Exception) null);

        DataResult.EmptyDataResultException exception = assertThrows(
                DataResult.EmptyDataResultException.class,
                result::data);

        assertEquals("Tried to get data from failed DataResult instance.", exception.getMessage());
    }

    // Other methods
    @Test
    void requireReturnsTheSameResultForSuccessfulInstance() {
        DataResult<String> result = new DataResult<>("payload");

        assertSame(result, result.require());
    }

    @Test
    void failedStatusCreatesFailedResult() {
        Exception error = new RuntimeException("failure");
        DataResult<String> result = new DataResult<>(error);

        Result.ResultRequiredException exception = assertThrows(
                Result.ResultRequiredException.class,
                result::require);

        assertEquals(1, exception.getSuppressed().length);
        assertSame(error, exception.getSuppressed()[0]);
    }

    @Test
    void throwErrorIsAliasForRequireOnFailure() {
        Exception error = new IllegalArgumentException("failure");
        DataResult<String> result = new DataResult<>(error);

        Result.ResultRequiredException exception = assertThrows(
                Result.ResultRequiredException.class,
                result::throwError);

        assertSame(error, exception.getSuppressed()[0]);
    }

    @Test
    void successfulDataResultThrowErrorReturnsTheSameInstance() {
        DataResult<String> result = new DataResult<>("payload");

        assertSame(result, result.throwError());
    }

    @Test
    void requireAllowsNullDataWhenTheResultSucceeded() {
        DataResult<String> result = new DataResult<>((String) null);

        assertDoesNotThrow(result::require);
        assertNull(result.data());
    }

    // Static classes
    @Test
    void emptyDataResultExceptionStoresMessageAndCause() {
        Throwable cause = new IllegalStateException("cause");
        DataResult.EmptyDataResultException exception = new DataResult.EmptyDataResultException(
                "message",
                cause);

        assertEquals("message", exception.getMessage());
        assertSame(cause, exception.getCause());
        assertEquals(DataResult.EmptyDataResultException.class, exception.getClass());
    }

    @Test
    void emptyDataResultExceptionCanWrapThrowable() {
        Throwable cause = new IllegalStateException("cause");
        DataResult.EmptyDataResultException exception = new DataResult.EmptyDataResultException(cause);

        assertSame(cause, exception.getCause());
    }
}
