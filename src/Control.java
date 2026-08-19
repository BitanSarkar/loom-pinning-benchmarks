import java.time.*;
import java.util.concurrent.*;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Separates two things that look identical from the outside:
 *   contention — tasks genuinely waiting for each other (a shared lock)
 *   pinning    — tasks not waiting for anything, but holding a carrier hostage
 * Crossing lock type against sharing isolates which one costs what.
 */
public class Control {
    static final int TASKS = 400, BLOCK_MS = 50;
    static final Object SHARED_MONITOR = new Object();
    static final ReentrantLock SHARED_LOCK = new ReentrantLock();

    public static void main(String[] args) throws Exception {
        System.out.printf("cores=%d tasks=%d block=%dms%n%n",
                Runtime.getRuntime().availableProcessors(), TASKS, BLOCK_MS);
        run("synchronized, private monitor  (pinning, no contention)", () -> {
            final Object lock = new Object();
            synchronized (lock) { block(); }
        });
        run("ReentrantLock, private lock    (neither)               ", () -> {
            final ReentrantLock l = new ReentrantLock();
            l.lock(); try { block(); } finally { l.unlock(); }
        });
        run("synchronized, shared monitor   (pinning + contention)  ", () -> {
            synchronized (SHARED_MONITOR) { block(); }
        });
        run("ReentrantLock, shared lock     (contention only)       ", () -> {
            SHARED_LOCK.lock(); try { block(); } finally { SHARED_LOCK.unlock(); }
        });
    }

    static void run(String label, Runnable task) throws Exception {
        var start = Instant.now();
        try (var ex = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < TASKS; i++) ex.submit(task);
        }
        System.out.printf("%s %7d ms%n", label, Duration.between(start, Instant.now()).toMillis());
    }

    static void block() {
        try { Thread.sleep(BLOCK_MS); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }
}
