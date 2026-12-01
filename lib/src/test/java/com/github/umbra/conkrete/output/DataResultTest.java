package com.github.umbra.conkrete.output;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.Test;

// Disclosure -> This unit test suite was made with the help of VSCode Copilot.

@SuppressWarnings ("null")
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
    void requireWithReasonReturnsTheSameDataResultForSuccessfulInstance() {
        DataResult<String> result = new DataResult<>("payload");

        DataResult<String> required = result.require("Data was required.");

        assertSame(result, required);
        assertEquals("payload", required.data());
    }

    @Test
    void requireWithReasonUsesProvidedMessageAndPreservesFailure() {
        Exception error = new IllegalStateException("operation failed");
        DataResult<String> result = new DataResult<>(error);

        Result.ResultRequiredException exception = assertThrows(
                Result.ResultRequiredException.class,
                () -> result.require("Data was required."));

        assertEquals("Data was required.", exception.getMessage());
        assertSame(error, exception.getSuppressed()[0]);
    }

    @Test
    void requireWithReasonDoesNotAddSuppressedExceptionWhenFailureHasNoError() {
        DataResult<String> result = new DataResult<>((Exception) null);

        Result.ResultRequiredException exception = assertThrows(
                Result.ResultRequiredException.class,
                () -> result.require("Data was required."));

        assertEquals("Data was required.", exception.getMessage());
        assertEquals(0, exception.getSuppressed().length);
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

    // Check methods
    @Test
    void checkReturnsTheSameResultWhenTheCheckerPasses() {
        DataResult<String> result = new DataResult<>("hello world");

        DataResult<String> checked = result.check(value -> value.contains("hello"));

        assertSame(result, checked);
        assertEquals(true, result.success());
        assertEquals(null, result.error());
    }

    @Test
    void checkMarksResultFailedWhenTheCheckerReturnsFalse() {
        DataResult<String> result = new DataResult<>("hello world");

        DataResult<String> checked = result.check(value -> value.contains("goodbye"));

        assertSame(result, checked);
        assertEquals(false, result.success());
        assertEquals(Result.Status.FAILED, result.status());
        assertEquals(DataResult.DataResultFailedCheckException.class, result.error().getClass());
    }

    @Test
    void checkStoresThrownExceptionAsSuppressedFailureCause() {
        IllegalStateException cause = new IllegalStateException("invalid value");
        DataResult<String> result = new DataResult<>("hello world");

        DataResult<String> checked = result.check(value -> {
            throw cause;
        });

        assertSame(result, checked);
        assertEquals(false, result.success());
        assertEquals(DataResult.DataResultFailedCheckException.class, result.error().getClass());
        assertEquals(1, result.error().getSuppressed().length);
        assertSame(cause, result.error().getSuppressed()[0]);
    }

    @Test
    void checkSkipsWhenTheResultAlreadyFailed() {
        Exception originalError = new IllegalStateException("operation failed");
        DataResult<String> result = new DataResult<>(originalError);

        DataResult<String> checked = result.check(value -> value.contains("hello"));

        assertSame(result, checked);
        assertEquals(false, result.success());
        assertSame(originalError, result.error());
    }

    @Test
    void checkAllAppliesTheCheckerToEveryResult() {
        DataResult<String> first = new DataResult<>("hello");
        DataResult<String> second = new DataResult<>("world");
        DataResult<String> third = new DataResult<>("hello again");

        DataResult.checkAll(List.of(first, second, third), value -> value.contains("hello"));

        assertEquals(true, first.success());
        assertEquals(false, second.success());
        assertEquals(true, third.success());
    }

    @Test
    void checkAllDoesNotThrowAndLeavesFailedResultsUnchangedWhenACheckFails() {
        DataResult<String> first = new DataResult<>("hello");
        DataResult<String> second = new DataResult<>("world");

        assertDoesNotThrow(() -> DataResult.checkAll(List.of(first, second), value -> value.contains("hello")));
        assertEquals(true, first.success());
        assertEquals(false, second.success());
        assertEquals(DataResult.DataResultFailedCheckException.class, second.error().getClass());
    }

    @Test
    void chainedCheckMethodsCanBeUsedSequentially() {
        DataResult<String> result = new DataResult<>("hello world")
                .check(value -> value.startsWith("hello"))
                .check(value -> value.contains("world"));

        assertEquals(true, result.success());
        assertEquals("hello world", result.data());
    }

    @Test
    void chainedCheckMethodsStopOnTheFirstFailedCheck() {
        DataResult<String> result = new DataResult<>("hello world")
                .check(value -> value.startsWith("hello"))
                .check(value -> value.contains("goodbye"));

        assertEquals(false, result.success());
        assertEquals(Result.Status.FAILED, result.status());
        assertEquals(DataResult.DataResultFailedCheckException.class, result.error().getClass());
        assertThrows(DataResult.EmptyDataResultException.class, result::data);
    }

    @Test
    void chainedChecksCanBeFollowedByRequireAndThenGetData() {
        DataResult<String> result = new DataResult<>("hello world")
                .check(value -> value.startsWith("hello"))
                .check(value -> value.contains("world"))
                .require();

        assertSame(result, result.require());
        assertEquals("hello world", result.data());
    }

    @Test
    void chainedChecksWithRequireThrowWhenACheckFails() {
        DataResult<String> result = new DataResult<>("hello world")
                .check(value -> value.startsWith("hello"))
                .check(value -> value.contains("goodbye"));

        Result.ResultRequiredException exception = assertThrows(
                Result.ResultRequiredException.class,
                result::require);

        assertEquals(1, exception.getSuppressed().length);
        assertEquals(DataResult.DataResultFailedCheckException.class, exception.getSuppressed()[0].getClass());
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

    @Test
    void failedCheckExceptionStoresMessageAndCause() {
        Throwable cause = new IllegalStateException("cause");
        DataResult.DataResultFailedCheckException exception = new DataResult.DataResultFailedCheckException(
                "message",
                cause);

        assertEquals("message", exception.getMessage());
        assertSame(cause, exception.getCause());
        assertEquals(DataResult.DataResultFailedCheckException.class, exception.getClass());
    }
}
