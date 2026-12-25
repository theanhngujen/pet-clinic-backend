package vn.phsms.support;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/**
 * The fake clock: replaces the application's {@link Clock} so tests can set and advance time. Like the real clock,
 * {@link #withZone(ZoneId)} gives a view in another zone; every view shares the same time. It stands still until a test
 * sets or advances it, so nothing is ever older than now without that. Only {@link ApiTest#whileTimePasses} lets it
 * run.
 */
public final class MutableClock extends Clock {

    private final Time time;
    private final ZoneId zone;

    MutableClock(Instant now) {
        this(new Time(now), ZoneOffset.UTC);
    }

    private MutableClock(Time time, ZoneId zone) {
        this.time = time;
        this.zone = zone;
    }

    public void set(Instant instant) {
        time.set(instant);
    }

    public void advance(Duration duration) {
        time.advance(duration);
    }

    /** Lets the clock run on from now at the speed of the real one, until it is stopped. */
    void start() {
        time.run(true);
    }

    /** Lets the clock stand still again, at the time it reached. */
    void stop() {
        time.run(false);
    }

    @Override
    public Instant instant() {
        return time.now();
    }

    @Override
    public ZoneId getZone() {
        return zone;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return new MutableClock(time, zone);
    }

    /**
     * The time every view shares. While it runs, each reading is calculated from the real time that passed. No thread
     * moves it, since a busy machine may give that thread no time, and the clock would stand still meanwhile. The
     * methods are synchronized, so nobody reads a later time than the one the clock is stopped at.
     */
    private static final class Time {

        private Instant setTo;
        private long setAtNanos;
        private boolean running;

        Time(Instant setTo) {
            this.setTo = setTo;
        }

        synchronized Instant now() {
            return running ? setTo.plusNanos(System.nanoTime() - setAtNanos) : setTo;
        }

        synchronized void set(Instant instant) {
            setTo = instant;
            setAtNanos = System.nanoTime();
        }

        synchronized void advance(Duration duration) {
            set(now().plus(duration));
        }

        synchronized void run(boolean run) {
            set(now());
            running = run;
        }
    }
}
