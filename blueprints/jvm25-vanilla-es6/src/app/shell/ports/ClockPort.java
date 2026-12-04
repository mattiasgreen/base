package app.shell.ports;

public interface ClockPort {
    long monotonicMillis();

    void sleepUntil(long targetMonotonicMillis);
}
