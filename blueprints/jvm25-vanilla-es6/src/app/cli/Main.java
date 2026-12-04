package app.cli;

import app.core.common.DomainError;
import app.core.common.Result;
import app.core.retry.RetryMachine.Policy;
import app.platform.SystemClock;
import app.shell.RetryExecutor;

public final class Main {

    private Main() {}

    public static void main(String[] args) {
        if (args.length > 0 && "--smoke".equals(args[0])) {
            RetryExecutor executor = new RetryExecutor(new SystemClock(), attempt -> Result.ok("ready"));
            Result<String, DomainError> res = executor.run(new Policy(3, 10, 100));
            switch (res) {
                case Result.Ok<String, DomainError>(String val) -> System.out.println("factory-blueprint: " + val);
                case Result.Err<String, DomainError>(DomainError err) -> {
                    System.err.println(err.code() + ": " + err.message());
                    System.exit(1);
                }
            }
        }
    }
}
