package com.github.umbra.internal;

import com.github.umbra.conkrete.output.DataResult;
import com.github.umbra.conkrete.output.Result;

// TODO - Add unit tests for this utility

/** Utility class used to convert Result objects to DataResult objects and vice versa while preserving data. */
@org.jspecify.annotations.NullMarked
public class ResultMappingsUtil {
    /**
     * Converts a {@link Result} instance to a {@link DataResult} instance. Keeps the success and error fields,
     * and inputs a data field if applicable. If the original result did not succeed, the data result will
     * not carry the data.
     * @param <T> Type of data the DataResult should hold and accept
     * @param result Result instance to map from
     * @param data Data to import into new DataResult object.
     * @return Converted data result
     */
    public static <T> DataResult<T> resultToDataResult(Result result, T data){
        if (!result.success()) return new DataResult<T>(result.error());
        else return new DataResult<T>(data);
    }

    /**
     * Converts a {@link DataResult} instance to a {@link Result} instance. Data is lost during the conversion.
     * Or more specifically, is inaccessible since the conversion simple casts the object.
     * @param dataResult Data result to downcast into a normal result object
     * @return Converted result
     */
    public static Result dataResultToResult(DataResult<?> dataResult){
        return (Result) dataResult;
    }
}
