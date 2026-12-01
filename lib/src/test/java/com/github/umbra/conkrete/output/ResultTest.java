package com.github.umbra.conkrete.output;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Queue;
import java.util.Stack;

import org.junit.jupiter.api.Test;

// Disclosure -> This unit test suite was made with the help of VSCode Copilot.

@SuppressWarnings("null")
class ResultTest {
    // Constructors
    @Test
    void successConstructorCreatesSuccessfulResult() {
        Result result = new Result(Result.Status.SUCCEEDED);

        assertEquals(Result.Status.SUCCEEDED, result.status());
        assertEquals(true, result.success());
        assertEquals(null, result.error());
    }

    @Test
    void exceptionConstructorStoresTheSameException() {
        Exception error = new IllegalStateException("operation failed");
        Result result = new Result(error);

        assertEquals(false, result.success());
        assertEquals(Result.Status.FAILED, result.status());
        assertSame(error, result.error());
        assertEquals(true, result.containsException());
    }

    @Test
    void nullExceptionConstructorCreatesFailureWithoutAnAttachedException() {
        Result result = new Result((Exception) null);

        assertEquals(false, result.success());
        assertEquals(Result.Status.FAILED, result.status());
        assertEquals(null, result.error());
        assertEquals(false, result.containsException());
    }

    @Test
    void statusConstructorRejectsNull() {
        assertThrows(NullPointerException.class, () -> new Result((Result.Status) null));
    }

    // Getters
    @Test
    void successGetterReturnsTrueForSucceededResult() {
        Result result = new Result(Result.Status.SUCCEEDED);

        assertEquals(true, result.success());
    }

    @Test
    void successGetterReturnsFalseForFailedResult() {
        Result result = new Result(new IllegalStateException("operation failed"));

        assertEquals(false, result.success());
    }

    @Test
    void failedGetterReturnsFalseForSucceededResult() {
        Result result = new Result(Result.Status.SUCCEEDED);

        assertEquals(false, result.failed());
    }

    @Test
    void failedGetterReturnsTrueForFailedResult() {
        Result result = new Result(new IllegalStateException("operation failed"));

        assertEquals(true, result.failed());
    }

    @Test
    void statusGetterReturnsSucceededEnumForSuccessfulResult() {
        Result result = new Result(Result.Status.SUCCEEDED);

        assertEquals(Result.Status.SUCCEEDED, result.status());
    }

    @Test
    void statusGetterReturnsFailedEnumForFailedResult() {
        Result result = new Result(new IllegalStateException("operation failed"));

        assertEquals(Result.Status.FAILED, result.status());
    }

    @Test
    void errorGetterReturnsNullWhenNoErrorIsStored() {
        Result result = new Result(Result.Status.SUCCEEDED);

        assertEquals(null, result.error());
    }

    @Test
    void errorGetterReturnsStoredException() {
        Exception error = new IllegalStateException("operation failed");
        Result result = new Result(error);

        assertSame(error, result.error());
    }

    @Test
    void containsExceptionReturnsFalseWhenNoErrorIsStored() {
        Result result = new Result(Result.Status.SUCCEEDED);

        assertEquals(false, result.containsException());
    }

    @Test
    void containsExceptionReturnsTrueWhenErrorIsStored() {
        Exception error = new IllegalStateException("operation failed");
        Result result = new Result(error);

        assertEquals(true, result.containsException());
    }

    // Other methods
    @Test
    void requireReturnsTheSameResultForSuccessfulInstance() {
        Result result = new Result(Result.Status.SUCCEEDED);

        assertSame(result, result.require());
    }

    @Test
    void requireWithReasonReturnsTheSameResultForSuccessfulInstance() {
        Result result = new Result(Result.Status.SUCCEEDED);

        assertSame(result, result.require("A result was required."));
    }

    @Test
    void requireWithReasonUsesProvidedMessageAndPreservesFailure() {
        Exception error = new IllegalStateException("operation failed");
        Result result = new Result(error);

        Result.ResultRequiredException exception = assertThrows(
                Result.ResultRequiredException.class,
                () -> result.require("A result was required."));

        assertEquals("A result was required.", exception.getMessage());
        assertSame(error, exception.getSuppressed()[0]);
    }

    @Test
    void requireWithReasonDoesNotAddSuppressedExceptionWhenFailureHasNoError() {
        Result result = new Result(Result.Status.FAILED);

        Result.ResultRequiredException exception = assertThrows(
                Result.ResultRequiredException.class,
                () -> result.require("A result was required."));

        assertEquals("A result was required.", exception.getMessage());
        assertEquals(0, exception.getSuppressed().length);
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
    void throwErrorIsAliasForRequireOnFailure() {
        Exception error = new RuntimeException("failure");
        Result result = new Result(error);

        Result.ResultRequiredException exception = assertThrows(
                Result.ResultRequiredException.class,
                result::throwError);

        assertSame(error, exception.getSuppressed()[0]);
    }

    // Static methods
    @Test
    void successFactoryCreatesRequireableResult() {
        Result result = Result.createSuccess();

        assertSame(result, result.require());
        assertSame(result, result.throwError());
    }

    @Test
    void failedFactoryWithoutErrorCreatesFailedResult() {
        Result result = Result.createFailed();

        Result.ResultRequiredException exception = assertThrows(
                Result.ResultRequiredException.class,
                result::require);

        assertEquals(0, exception.getSuppressed().length);
    }

    @Test
    void failedFactoryPreservesProvidedException() {
        Exception error = new IllegalArgumentException("invalid input");
        Result result = Result.createFailed(error);

        Result.ResultRequiredException exception = assertThrows(
                Result.ResultRequiredException.class,
                result::require);

        assertEquals(1, exception.getSuppressed().length);
        assertSame(error, exception.getSuppressed()[0]);
    }

    @Test
    void requireAllAcceptsListCollections() {
        assertDoesNotThrow(() -> Result.requireAll(List.of()));
        assertDoesNotThrow(() -> Result.requireAll(List.of(Result.createSuccess(), Result.createSuccess())));
        assertDoesNotThrow(() -> Result.throwAnyErrors(List.of(Result.createSuccess())));
    }

    @Test
    void requireAllAcceptsArrayDequeCollections() {
        ArrayDeque<Result> deque = new ArrayDeque<>();
        deque.add(Result.createSuccess());
        deque.add(Result.createSuccess());

        assertDoesNotThrow(() -> Result.requireAll(deque));
        assertDoesNotThrow(() -> Result.throwAnyErrors(new ArrayDeque<>(List.of(Result.createSuccess()))));
    }

    @Test
    void requireAllReportsFailureForListCollections() {
        Exception error = new RuntimeException("failure");
        List<Result> results = List.of(Result.createSuccess(), Result.createSuccess(), Result.createFailed(error));

        Result.ResultRequiredException exception = assertThrows(
                Result.ResultRequiredException.class,
                () -> Result.requireAll(results));

        assertEquals(1, exception.getSuppressed().length);
        Throwable nestedException = exception.getSuppressed()[0];
        assertEquals(1, nestedException.getSuppressed().length);
        assertSame(error, nestedException.getSuppressed()[0]);
    }

    @Test
    void requireAllReportsFailureForLongerListCollections() {
        Exception error = new RuntimeException("failure");
        List<Result> results = List.of(
                Result.createSuccess(),
                Result.createSuccess(),
                Result.createSuccess(),
                Result.createSuccess(),
                Result.createFailed(error),
                Result.createSuccess());

        Result.ResultRequiredException exception = assertThrows(
                Result.ResultRequiredException.class,
                () -> Result.requireAll(results));

        assertTrue(exception.getMessage().contains("index 4"));
    }

    @Test
    void requireAllReportsCorrectIndexWhenMultipleResultsFail() {
        Result firstFailure = Result.createFailed(new RuntimeException("first failure"));
        Result secondFailure = Result.createFailed(new RuntimeException("second failure"));
        List<Result> results = List.of(
                Result.createSuccess(),
                Result.createSuccess(),
                firstFailure,
                secondFailure,
                Result.createSuccess());

        Result.ResultRequiredException exception = assertThrows(
                Result.ResultRequiredException.class,
                () -> Result.requireAll(results));

        assertTrue(exception.getMessage().contains("index 2"));
        assertTrue(!exception.getMessage().contains("index 3"));
    }

    @Test
    void requireAllReportsFailureForArrayDequeCollections() {
        Exception error = new RuntimeException("failure");
        ArrayDeque<Result> results = new ArrayDeque<>();
        results.add(Result.createSuccess());
        results.add(Result.createFailed(error));

        Result.ResultRequiredException exception = assertThrows(
                Result.ResultRequiredException.class,
                () -> Result.requireAll(results));

        assertTrue(exception.getMessage().contains("index 1"));
    }

    @Test
    void throwAnyErrorsIsAliasForRequireAllOnListCollections() {
        assertThrows(
                Result.ResultRequiredException.class,
                () -> Result.throwAnyErrors(List.of(Result.createSuccess(), Result.createFailed(new RuntimeException()))));
    }

    @Test
    void throwAnyErrorsReportsFailureOnLongerListCollections() {
        List<Result> results = List.of(
                Result.createSuccess(),
                Result.createSuccess(),
                Result.createSuccess(),
                Result.createSuccess(),
                Result.createFailed(new RuntimeException("failure")),
                Result.createSuccess());

        assertThrows(
                Result.ResultRequiredException.class,
                () -> Result.throwAnyErrors(results));
    }

    @Test
    void throwAnyErrorsReportsCorrectIndexWhenMultipleResultsFail() {
    Result firstFailure = Result.createFailed(new RuntimeException("first failure"));
    Result secondFailure = Result.createFailed(new RuntimeException("second failure"));
    List<Result> results = List.of(
        Result.createSuccess(),
        Result.createSuccess(),
        firstFailure,
        secondFailure,
        Result.createSuccess());

    Result.ResultRequiredException exception = assertThrows(
        Result.ResultRequiredException.class,
        () -> Result.throwAnyErrors(results));

    assertTrue(exception.getMessage().contains("index 2"));
    assertTrue(!exception.getMessage().contains("index 3"));
    }

    @Test
    void throwAnyErrorsIsAliasForRequireAllOnArrayDequeCollections() {
        ArrayDeque<Result> results = new ArrayDeque<>();
        results.add(Result.createSuccess());
        results.add(Result.createFailed(new RuntimeException("failure")));

        assertThrows(
                Result.ResultRequiredException.class,
                () -> Result.throwAnyErrors(results));
    }

    @Test
    void requireAllAcceptsHashMapValues() {
        HashMap<String, Result> results = new HashMap<>();
        results.put("first", Result.createSuccess());
        results.put("second", Result.createSuccess());

        assertDoesNotThrow(() -> Result.requireAll(results.values()));
    }

    @Test
    void requireAllReportsFailureForHashMapValues() {
        Exception error = new RuntimeException("failure");
        HashMap<String, Result> results = new HashMap<>();
        results.put("first", Result.createSuccess());
        results.put("second", Result.createFailed(error));

        Result.ResultRequiredException exception = assertThrows(
                Result.ResultRequiredException.class,
                () -> Result.requireAll(results.values()));

        assertTrue(exception.getMessage().contains("index 1"));
    }

    @Test
    void requireAllAcceptsStackCollections() {
        Stack<Result> results = new Stack<>();
        results.push(Result.createSuccess());
        results.push(Result.createSuccess());

        assertDoesNotThrow(() -> Result.requireAll(results));
    }

    @Test
    void requireAllReportsFailureForStackCollections() {
        Exception error = new RuntimeException("failure");
        Stack<Result> results = new Stack<>();
        results.push(Result.createSuccess());
        results.push(Result.createFailed(error));

        Result.ResultRequiredException exception = assertThrows(
                Result.ResultRequiredException.class,
                () -> Result.requireAll(results));

        assertTrue(exception.getMessage().contains("index 1"));
    }

    @Test
    void throwAnyErrorsAcceptsQueueCollections() {
        Queue<Result> results = new ArrayDeque<>();
        results.add(Result.createSuccess());
        results.add(Result.createSuccess());

        assertDoesNotThrow(() -> Result.throwAnyErrors(results));
    }

    @Test
    void throwAnyErrorsReportsFailureForQueueCollections() {
        Queue<Result> results = new ArrayDeque<>();
        results.add(Result.createSuccess());
        results.add(Result.createFailed(new RuntimeException("failure")));

        assertThrows(
                Result.ResultRequiredException.class,
                () -> Result.throwAnyErrors(results));
    }

    // Static classes
    @Test
    void statusEnumContainsSucceededAndFailedValues() {
        Result.Status[] values = Result.Status.values();

        assertEquals(2, values.length);
        assertEquals(Result.Status.SUCCEEDED, values[0]);
        assertEquals(Result.Status.FAILED, values[1]);
    }

    @Test
    void resultRequiredExceptionStoresMessageAndCause() {
        Throwable cause = new IllegalStateException("cause");
        Result.ResultRequiredException exception = new Result.ResultRequiredException(
                "message",
                cause);

        assertEquals("message", exception.getMessage());
        assertSame(cause, exception.getCause());
        assertEquals(Result.ResultRequiredException.class, exception.getClass());
    }
}
