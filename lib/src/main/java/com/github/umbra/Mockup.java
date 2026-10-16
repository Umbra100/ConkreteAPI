package com.github.umbra;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.github.umbra.conkrete.concurrency.Task;
import com.github.umbra.conkrete.output.DataResult;

@SuppressWarnings ("null")
public class Mockup extends Task {
    public Mockup(@Nullable State state, Task t) {
        super(state);
        
    }

    public static void main(String[] args) {
        List<DataResult<String>> greetings = test();
        
        DataResult.checkAll(greetings, s -> s.contains("Hello"));
        DataResult.checkAll(greetings, s -> s.contains("World"));
        DataResult.requireAll(greetings);
    }

    private static List<DataResult<String>> test(){
        return new ArrayList<DataResult<String>>(List.of(new DataResult<String>("Hello World")));
    }
}
