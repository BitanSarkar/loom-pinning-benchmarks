import java.time.*;
import java.util.concurrent.*;

/** How each strategy scales as concurrency grows. Blocking held constant at 50ms. */
public class Curve {
    static final int BLOCK_MS = 50;
    static final int[] LEVELS = {100, 250, 500, 1000, 2000, 4000};

    public static void main(String[] args) throws Exception {
        System.out.printf("cores=%d block=%dms%n", Runtime.getRuntime().availableProcessors(), BLOCK_MS);
        System.out.printf("%-8s %12s %12s %12s%n", "tasks", "pool200_ms", "virtual_ms", "pinned_ms");
        warm();
        for (int n : LEVELS) {
            long pool    = time(() -> runPool(200, n));
            long virt    = time(() -> runVirtual(n, false));
            long pinned  = time(() -> runVirtual(n, true));
            System.out.printf("%-8d %12d %12d %12d%n", n, pool, virt, pinned);
        }
    }

    static void warm() throws Exception { runVirtual(300, false); runVirtual(64, true); }

    static void runPool(int size, int n) {
        try (var ex = Executors.newFixedThreadPool(size)) {
            for (int i = 0; i < n; i++) ex.submit(Curve::block);
        }
    }

    static void runVirtual(int n, boolean pinned) {
        try (var ex = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < n; i++) {
                if (pinned) {
                    final Object lock = new Object();
                    ex.submit(() -> { synchronized (lock) { block(); } });
                } else {
                    ex.submit(Curve::block);
                }
            }
        }
    }

    static void block() {
        try { Thread.sleep(BLOCK_MS); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    static long time(Runnable r) {
        var s = Instant.now(); r.run(); return Duration.between(s, Instant.now()).toMillis();
    }
}
