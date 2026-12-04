package app.shell.ports;

import app.core.common.DomainError;
import app.core.common.Result;

public interface ActionPort {
    Result<String, DomainError> execute(int attempt);
}
