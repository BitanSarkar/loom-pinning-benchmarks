import java.time.*;
import java.util.concurrent.*;

/**
 * Pinning is not confined to the code that does it. Carriers are a shared,
 * JVM-wide resource: while they are held, every other virtual thread waits —
 * including requests that touch none of the offending code.
 *
 * A "victim" task does 1ms of trivial work. We measure how long it takes to
 * finish while a background load is running, first blocking normally, then pinning.
 */
public class BlastRadius {
    static final int LOAD = 32, HOLD_MS = 2000, VICTIMS = 20;

    public static void main(String[] args) throws Exception {
        System.out.printf("cores=%d | background: %d tasks holding %dms | victims: %d trivial tasks%n%n",
                Runtime.getRuntime().availableProcessors(), LOAD, HOLD_MS, VICTIMS);

        System.out.printf("no background load                    victims finished in %5d ms%n", victimsUnder(null));
        System.out.printf("background BLOCKING (plain sleep)     victims finished in %5d ms%n", victimsUnder(false));
        System.out.printf("background PINNING  (synchronized)    victims finished in %5d ms%n", victimsUnder(true));
    }

    /** @param pinning null = no load, false = ordinary blocking load, true = pinning load */
    static long victimsUnder(Boolean pinning) throws Exception {
        var loadPool = Executors.newVirtualThreadPerTaskExecutor();
        if (pinning != null) {
            for (int i = 0; i < LOAD; i++) {
                final Object lock = new Object();
                if (pinning) loadPool.submit(() -> { synchronized (lock) { sleep(HOLD_MS); } });
                else         loadPool.submit(() -> sleep(HOLD_MS));
            }
            Thread.sleep(200);   // let the background load take hold
        }

        var start = Instant.now();
        try (var ex = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < VICTIMS; i++) ex.submit(() -> sleep(1));
        }
        long ms = Duration.between(start, Instant.now()).toMillis();

        loadPool.shutdownNow();
        loadPool.close();
        return ms;
    }

    static void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }
}
