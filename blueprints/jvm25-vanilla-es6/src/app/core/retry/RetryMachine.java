package app.core.retry;

import app.core.common.DomainError;
import java.util.List;
import java.util.Objects;

/**
 * Pure Sans-I/O effect state machine for bounded exponential-backoff retries.
 * Enables TLA+-style safety &amp; liveness verification directly in Level 1 unit tests.
 */
public final class RetryMachine {

    private RetryMachine() {}

    public record Policy(int maxAttempts, long baseDelayMs, long maxDelayMs) {
        public Policy {
            if (maxAttempts < 1) {
                throw new IllegalArgumentException("maxAttempts must be >= 1");
            }
            if (baseDelayMs < 1 || maxDelayMs < baseDelayMs) {
                throw new IllegalArgumentException("Invalid delay bounds");
            }
        }

        public long delayForAttempt(int attempt) {
            long shifted = baseDelayMs << Math.min(attempt - 1, 16);
            return Math.min(maxDelayMs, shifted);
        }
    }

    public sealed interface State permits State.Idle, State.InFlight, State.BackingOff, State.Succeeded, State.Exhausted {
        record Idle() implements State {}

        record InFlight(int attempt) implements State {}

        record BackingOff(int completedAttempts, long retryAtMs) implements State {}

        record Succeeded(String payload) implements State {
            public Succeeded {
                Objects.requireNonNull(payload, "payload");
            }
        }

        record Exhausted(int attempts, DomainError lastError) implements State {
            public Exhausted {
                Objects.requireNonNull(lastError, "lastError");
            }
        }
    }

    public sealed interface Event permits Event.Start, Event.IoSucceeded, Event.IoFailed, Event.Tick {
        record Start() implements Event {}

        record IoSucceeded(int attempt, String payload) implements Event {
            public IoSucceeded {
                Objects.requireNonNull(payload, "payload");
            }
        }

        record IoFailed(int attempt, DomainError error, boolean transientFailure, long nowMs) implements Event {
            public IoFailed {
                Objects.requireNonNull(error, "error");
            }
        }

        record Tick(long nowMs) implements Event {}
    }

    public sealed interface Effect permits Effect.InvokeAction, Effect.ScheduleTick {
        record InvokeAction(int attempt) implements Effect {}

        record ScheduleTick(long atMs) implements Effect {}
    }

    public record Step(State nextState, List<Effect> effects) {
        public Step {
            Objects.requireNonNull(nextState, "nextState");
            effects = List.copyOf(Objects.requireNonNull(effects, "effects"));
        }
    }

    public static Step step(Policy policy, State state, Event event) {
        return switch (state) {
            case State.Idle() -> switch (event) {
                case Event.Start() -> new Step(new State.InFlight(1), List.of(new Effect.InvokeAction(1)));
                case Event.IoSucceeded ignored -> new Step(state, List.of());
                case Event.IoFailed ignored -> new Step(state, List.of());
                case Event.Tick ignored -> new Step(state, List.of());
            };
            case State.InFlight(int attempt) -> switch (event) {
                case Event.IoSucceeded(int evAttempt, String payload) when evAttempt == attempt ->
                    new Step(new State.Succeeded(payload), List.of());
                case Event.IoFailed(int evAttempt, DomainError err, boolean isTransient, long nowMs)
                    when evAttempt == attempt -> handleFailure(policy, attempt, err, isTransient, nowMs);
                case Event.Start ignored -> new Step(state, List.of());
                case Event.IoSucceeded ignored -> new Step(state, List.of());
                case Event.IoFailed ignored -> new Step(state, List.of());
                case Event.Tick ignored -> new Step(state, List.of());
            };
            case State.BackingOff(int completed, long retryAtMs) -> switch (event) {
                case Event.Tick(long nowMs) when nowMs >= retryAtMs -> {
                    int nextAttempt = completed + 1;
                    yield new Step(new State.InFlight(nextAttempt), List.of(new Effect.InvokeAction(nextAttempt)));
                }
                case Event.Start ignored -> new Step(state, List.of());
                case Event.IoSucceeded ignored -> new Step(state, List.of());
                case Event.IoFailed ignored -> new Step(state, List.of());
                case Event.Tick ignored -> new Step(state, List.of());
            };
            case State.Succeeded ignored -> new Step(state, List.of());
            case State.Exhausted ignored -> new Step(state, List.of());
        };
    }

    private static Step handleFailure(Policy policy, int attempt, DomainError err, boolean isTransient, long nowMs) {
        if (!isTransient || attempt >= policy.maxAttempts()) {
            return new Step(new State.Exhausted(attempt, err), List.of());
        }
        long retryAtMs = nowMs + policy.delayForAttempt(attempt);
        return new Step(new State.BackingOff(attempt, retryAtMs), List.of(new Effect.ScheduleTick(retryAtMs)));
    }
}
