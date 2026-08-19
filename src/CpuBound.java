import java.time.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

/** Virtual threads make waiting cheap. They do not make computing faster. */
public class CpuBound {
    static final int TASKS = 2000;
    static final AtomicLong SINK = new AtomicLong();   // keeps the JIT from deleting the work
    static int iters;

    public static void main(String[] args) throws Exception {
        int cores = Runtime.getRuntime().availableProcessors();
        for (int i = 0; i < 20; i++) SINK.addAndGet(burn(1_000_000));   // warm up JIT

        iters = calibrate(5);
        System.out.printf("cores=%d tasks=%d (each ~5ms of real CPU work, iters=%d)%n%n", cores, TASKS, iters);

        System.out.printf("platform pool of %-3d  %6d ms%n", cores, time(() -> pool(cores)));
        System.out.printf("platform pool of %-3d  %6d ms%n", 200,   time(() -> pool(200)));
        System.out.printf("virtual threads       %6d ms%n", time(CpuBound::virtual));
        if (SINK.get() == 42) System.out.println();   // ensure SINK is observable
    }

    /** Find an iteration count that costs roughly targetMs on one thread. */
    static int calibrate(int targetMs) {
        int n = 100_000;
        for (int attempt = 0; attempt < 40; attempt++) {
            long start = System.nanoTime();
            SINK.addAndGet(burn(n));
            double ms = (System.nanoTime() - start) / 1_000_000.0;
            if (ms >= targetMs * 0.9 && ms <= targetMs * 1.1) return n;
            n = (int) Math.max(1000, n * Math.min(4.0, Math.max(0.25, targetMs / Math.max(ms, 0.01))));
        }
        return n;
    }

    static void pool(int size) {
        try (var ex = Executors.newFixedThreadPool(size)) {
            for (int i = 0; i < TASKS; i++) ex.submit(() -> SINK.addAndGet(burn(iters)));
        }
    }

    static void virtual() {
        try (var ex = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < TASKS; i++) ex.submit(() -> SINK.addAndGet(burn(iters)));
        }
    }

    static long burn(int n) {
        long h = 1;
        for (int i = 0; i < n; i++) h = h * 31 + (i ^ (h >>> 7));
        return h;
    }

    static long time(Runnable r) {
        var s = Instant.now(); r.run(); return Duration.between(s, Instant.now()).toMillis();
    }
}
