package app.core.common;

import java.util.Objects;

public record DomainError(String code, String message) {
    public DomainError {
        Objects.requireNonNull(code, "code");
        Objects.requireNonNull(message, "message");
    }
}
