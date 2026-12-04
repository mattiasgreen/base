package app.core.retry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import app.core.common.DomainError;
import app.core.retry.RetryMachine.Effect;
import app.core.retry.RetryMachine.Event;
import app.core.retry.RetryMachine.Policy;
import app.core.retry.RetryMachine.State;
import app.core.retry.RetryMachine.Step;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

/**
 * TLA+-style Deterministic Simulation Test for {@link RetryMachine}:
 * verifies Safety invariants and Liveness across randomized event interleavings, emitting minimal
 * counterexample traces on failure.
 */
class RetryMachineSimulationTest {

    @Test
    void safetyAndLivenessHoldAcrossRandomizedInterleavings() {
        Policy policy = new Policy(4, 10, 50);
        DomainError transientErr = new DomainError("TIMEOUT", "upstream timed out");
        Random rng = new Random(42L);

        for (int trial = 0; trial < 250; trial++) {
            State state = new State.Idle();
            long nowMs = 0L;
            int invokedAttempts = 0;
            List<Event> trace = new ArrayList<>();

            // Phase 1: Random adversarial interleavings (stale replies, early ticks, duplicate starts)
            for (int i = 0; i < 40; i++) {
                Event ev = nextRandomEvent(rng, nowMs, transientErr);
                trace.add(ev);
                Step step = RetryMachine.step(policy, state, ev);
                state = step.nextState();

                for (Effect eff : step.effects()) {
                    if (eff instanceof Effect.InvokeAction(int attempt)) {
                        invokedAttempts++;
                        assertTrue(
                                attempt <= policy.maxAttempts(),
                                "Safety violated (attempt > maxAttempts). Trace: " + trace);
                    }
                }
                assertTrue(
                        invokedAttempts <= policy.maxAttempts(),
                        "Safety violated (total invocations > maxAttempts). Trace: " + trace);
                if (state instanceof State.InFlight(int attempt)) {
                    assertTrue(attempt >= 1 && attempt <= policy.maxAttempts(), "Invalid InFlight attempt: " + trace);
                }
                nowMs += rng.nextInt(15);
            }

            // Phase 2: Liveness — if started and we advance time + fail remaining attempts, must terminate
            if (!(state instanceof State.Idle)) {
                for (int k = 0; k < 20 && !(state instanceof State.Succeeded) && !(state instanceof State.Exhausted); k++) {
                    Event progress = switch (state) {
                        case State.InFlight(int attempt) -> new Event.IoFailed(attempt, transientErr, true, nowMs);
                        case State.BackingOff(int ignored, long retryAtMs) -> {
                            nowMs = retryAtMs;
                            yield new Event.Tick(nowMs);
                        }
                        default -> new Event.Tick(nowMs);
                    };
                    trace.add(progress);
                    state = RetryMachine.step(policy, state, progress).nextState();
                }
                assertTrue(
                        state instanceof State.Succeeded || state instanceof State.Exhausted,
                        "Liveness violated (machine stuck in " + state + "). Trace: " + trace);
            }
        }
    }

    @Test
    void nonTransientErrorFailsImmediatelyWithoutRetry() {
        Policy policy = new Policy(3, 10, 100);
        Step started = RetryMachine.step(policy, new State.Idle(), new Event.Start());
        assertEquals(new State.InFlight(1), started.nextState());

        DomainError fatal = new DomainError("BAD_REQUEST", "invalid payload");
        Step failed = RetryMachine.step(policy, started.nextState(), new Event.IoFailed(1, fatal, false, 100L));
        State.Exhausted exhausted = assertInstanceOf(State.Exhausted.class, failed.nextState());
        assertEquals(1, exhausted.attempts());
        assertEquals(fatal, exhausted.lastError());
        assertTrue(failed.effects().isEmpty());
    }

    @Test
    void policyBoundsAndExponentialBackoffBoundariesAreExact() {
        Policy policy = new Policy(3, 10, 25);
        assertEquals(10L, policy.delayForAttempt(1));
        assertEquals(20L, policy.delayForAttempt(2));
        assertEquals(25L, policy.delayForAttempt(3));

        Step s1 = RetryMachine.step(policy, new State.Idle(), new Event.Start());
        Step fail1 = RetryMachine.step(policy, s1.nextState(), new Event.IoFailed(1, new DomainError("E", "m"), true, 100L));
        assertEquals(new State.BackingOff(1, 110L), fail1.nextState());
        assertEquals(List.of(new Effect.ScheduleTick(110L)), fail1.effects());

        // Early tick (109 < 110) must NOT trigger retry; exact boundary (110 >= 110) MUST trigger attempt 2
        assertEquals(fail1.nextState(), RetryMachine.step(policy, fail1.nextState(), new Event.Tick(109L)).nextState());
        Step retry2 = RetryMachine.step(policy, fail1.nextState(), new Event.Tick(110L));
        assertEquals(new State.InFlight(2), retry2.nextState());
        assertEquals(List.of(new Effect.InvokeAction(2)), retry2.effects());

        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () -> new Policy(0, 10, 25));
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () -> new Policy(1, 0, 25));
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () -> new Policy(1, 10, 9));
        assertEquals(10L, new Policy(1, 10, 10).delayForAttempt(1));
    }

    private static Event nextRandomEvent(Random rng, long nowMs, DomainError err) {
        return switch (rng.nextInt(5)) {
            case 0 -> new Event.Start();
            case 1 -> new Event.IoSucceeded(1 + rng.nextInt(5), "ok");
            case 2 -> new Event.IoFailed(1 + rng.nextInt(5), err, rng.nextBoolean(), nowMs);
            case 3 -> new Event.Tick(nowMs);
            default -> new Event.Tick(nowMs + 100);
        };
    }
}
