package app.platform;

import app.shell.ports.ClockPort;

public final class SystemClock implements ClockPort {

    @Override
    public long monotonicMillis() {
        return System.nanoTime() / 1_000_000L;
    }

    @Override
    public void sleepUntil(long targetMonotonicMillis) {
        long remaining = targetMonotonicMillis - monotonicMillis();
        if (remaining > 0) {
            try {
                Thread.sleep(remaining);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
