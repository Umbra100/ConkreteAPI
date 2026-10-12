package com.github.umbra.conkrete.output;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.Test;

@SuppressWarnings ("null")
class ResultTest {
    @Test
    void succeededStatusCreatesRequireableResult() {
        Result result = new Result(Result.Status.SUCCEEDED);

        assertSame(result, result.require());
        assertSame(result, result.throwError());
    }

    @Test
    void failedStatusCreatesFailedResult() {
        Result result = new Result(Result.Status.FAILED);

        Result.ResultRequiredException exception = assertThrows(
                Result.ResultRequiredException.class,
                result::require);
        
        assertEquals(0, exception.getSuppressed().length);
    }

    @Test
    void statusConstructorRejectsNull() {
        assertThrows(NullPointerException.class, () -> new Result((Result.Status) null));
    }

    @Test
    void exceptionConstructorStoresTheSameException() {
        Exception error = new IllegalStateException("operation failed");
        Result result = new Result(error);

        Result.ResultRequiredException exception = assertThrows(
                Result.ResultRequiredException.class,
                result::require);

        assertEquals(1, exception.getSuppressed().length);
        assertSame(error, exception.getSuppressed()[0]);
    }

    @Test
    void nullExceptionConstructorCreatesFailureWithoutAnAttachedException() {
        Result result = new Result((Exception) null);

        Result.ResultRequiredException exception = assertThrows(
                Result.ResultRequiredException.class,
                result::require);

        assertEquals(0, exception.getSuppressed().length);
    }

    @Test
    void throwErrorIsAliasForRequireOnFailure() {
        Exception error = new RuntimeException("failure");
        Result result = new Result(error);

        Result.ResultRequiredException exception = assertThrows(
                Result.ResultRequiredException.class,
                result::throwError);

        assertSame(error, exception.getSuppressed()[0]);
    }

    @Test
    void successFactoryCreatesRequireableResult() {
        Result result = Result.success();

        assertSame(result, result.require());
        assertSame(result, result.throwError());
    }

    @Test
    void failedFactoryWithoutErrorCreatesFailedResult() {
        Result result = Result.failed();

        Result.ResultRequiredException exception = assertThrows(
                Result.ResultRequiredException.class,
                result::require);

        assertEquals(0, exception.getSuppressed().length);
    }

    @Test
    void failedFactoryPreservesProvidedException() {
        Exception error = new IllegalArgumentException("invalid input");
        Result result = Result.failed(error);

        Result.ResultRequiredException exception = assertThrows(
                Result.ResultRequiredException.class,
                result::require);

        assertEquals(1, exception.getSuppressed().length);
        assertSame(error, exception.getSuppressed()[0]);
    }

    @Test
    void requireAllAcceptsEmptyAndSuccessfulLists() {
        assertDoesNotThrow(() -> Result.requireAll(List.of()));
        assertDoesNotThrow(() -> Result.requireAll(List.of(Result.success(), Result.success())));
        assertDoesNotThrow(() -> Result.throwAnyErrors(List.of(Result.success())));
    }

    @Test
    void requireAllReportsIndexAndNestsFailedResultException() {
        Exception error = new RuntimeException("failure");
        List<Result> results = List.of(Result.success(), Result.success(), Result.failed(error));

        Result.ResultRequiredException exception = assertThrows(
                Result.ResultRequiredException.class,
                () -> Result.requireAll(results));

        assertEquals(1, exception.getSuppressed().length);
        Throwable nestedException = exception.getSuppressed()[0];
        assertEquals(1, nestedException.getSuppressed().length);
        assertSame(error, nestedException.getSuppressed()[0]);
    }

    @Test
    void throwAnyErrorsIsAliasForRequireAll() {
        assertThrows(
                Result.ResultRequiredException.class,
                () -> Result.throwAnyErrors(List.of(Result.success(), Result.failed(new RuntimeException()))));
    }
}
