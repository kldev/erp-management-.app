package erp.shared.application;

import java.util.List;
import java.util.function.Function;

/** A part of a list and whether there is more. Nobody counts all the rows. */
public record Chunk<T>(List<T> items, boolean hasMore) {

    public Chunk {
        items = List.copyOf(items);
    }

    public <R> Chunk<R> map(Function<T, R> mapper) {
        return new Chunk<>(items.stream().map(mapper).toList(), hasMore);
    }
}
