package app.core.common;

import java.util.Objects;
import java.util.function.Function;

public sealed interface Result<T, E> permits Result.Ok, Result.Err {

    record Ok<T, E>(T value) implements Result<T, E> {
        public Ok {
            Objects.requireNonNull(value, "value");
        }
    }

    record Err<T, E>(E error) implements Result<T, E> {
        public Err {
            Objects.requireNonNull(error, "error");
        }
    }

    static <T, E> Result<T, E> ok(T value) {
        return new Ok<>(value);
    }

    static <T, E> Result<T, E> err(E error) {
        return new Err<>(error);
    }

    default <U> Result<U, E> map(Function<T, U> mapper) {
        return switch (this) {
            case Ok<T, E>(var value) -> ok(mapper.apply(value));
            case Err<T, E>(var error) -> err(error);
        };
    }

    default <U> Result<U, E> castError() {
        return switch (this) {
            case Ok<T, E> ignored -> throw new IllegalStateException("Cannot castError on Ok");
            case Err<T, E>(var error) -> err(error);
        };
    }
}
