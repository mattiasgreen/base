package app.shell;

import app.core.common.DomainError;
import app.core.common.Result;
import app.core.retry.RetryMachine;
import app.core.retry.RetryMachine.Effect;
import app.core.retry.RetryMachine.Event;
import app.core.retry.RetryMachine.Policy;
import app.core.retry.RetryMachine.State;
import app.shell.ports.ActionPort;
import app.shell.ports.ClockPort;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Minimal imperative shell: interprets pure {@link RetryMachine.Effect} values against narrow ports.
 */
public final class RetryExecutor {

    private final ClockPort clock;
    private final ActionPort action;

    public RetryExecutor(ClockPort clock, ActionPort action) {
        this.clock = clock;
        this.action = action;
    }

    public Result<String, DomainError> run(Policy policy) {
        State state = new State.Idle();
        Deque<Event> queue = new ArrayDeque<>();
        queue.add(new Event.Start());

        while (!queue.isEmpty()) {
            RetryMachine.Step step = RetryMachine.step(policy, state, queue.removeFirst());
            state = step.nextState();
            for (Effect effect : step.effects()) {
                queue.addLast(interpret(effect));
            }
        }

        return switch (state) {
            case State.Succeeded(String payload) -> Result.ok(payload);
            case State.Exhausted(int ignored, DomainError lastError) -> Result.err(lastError);
            default -> Result.err(new DomainError("UNEXPECTED_STATE", "Machine ended in non-terminal state"));
        };
    }

    private Event interpret(Effect effect) {
        return switch (effect) {
            case Effect.InvokeAction(int attempt) -> switch (action.execute(attempt)) {
                case Result.Ok<String, DomainError>(String payload) -> new Event.IoSucceeded(attempt, payload);
                case Result.Err<String, DomainError>(DomainError err) ->
                    new Event.IoFailed(attempt, err, true, clock.monotonicMillis());
            };
            case Effect.ScheduleTick(long atMs) -> {
                clock.sleepUntil(atMs);
                yield new Event.Tick(clock.monotonicMillis());
            }
        };
    }
}
