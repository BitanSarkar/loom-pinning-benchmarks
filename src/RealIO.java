import java.io.*;
import java.net.*;
import java.time.*;
import java.util.concurrent.*;

/**
 * Same comparison as Bench, but the blocking is a real TCP round-trip against a
 * local server that delays before replying — actual socket reads, not Thread.sleep.
 */
public class RealIO {
    static final int TASKS = 1000, DELAY_MS = 100, POOL = 200;
    static volatile int port;

    public static void main(String[] args) throws Exception {
        var server = new ServerSocket(0);
        port = server.getLocalPort();
        Thread.ofPlatform().daemon().start(() -> serve(server));

        System.out.printf("java %s | cores %d | tasks %d | server delay %dms | REAL SOCKET I/O%n%n",
                System.getProperty("java.version"), Runtime.getRuntime().availableProcessors(), TASKS, DELAY_MS);

        try (var ex = Executors.newVirtualThreadPerTaskExecutor()) {   // warmup
            for (int i = 0; i < 200; i++) ex.submit(() -> { call(); return null; });
        }

        time("platform pool of " + POOL + ", socket read", () -> {
            try (var ex = Executors.newFixedThreadPool(POOL)) {
                for (int i = 0; i < TASKS; i++) ex.submit(() -> { call(); return null; });
            }
        });
        time("virtual threads, socket read", () -> {
            try (var ex = Executors.newVirtualThreadPerTaskExecutor()) {
                for (int i = 0; i < TASKS; i++) ex.submit(() -> { call(); return null; });
            }
        });
        time("virtual threads, socket read in synchronized", () -> {
            try (var ex = Executors.newVirtualThreadPerTaskExecutor()) {
                for (int i = 0; i < TASKS; i++) {
                    final Object lock = new Object();
                    ex.submit(() -> { synchronized (lock) { call(); } return null; });
                }
            }
        });
        server.close();
    }

    static void serve(ServerSocket server) {
        try (var ex = Executors.newThreadPerTaskExecutor(Thread.ofPlatform().factory())) {
            while (!server.isClosed()) {
                Socket s = server.accept();
                ex.submit(() -> {
                    try (s; var in = s.getInputStream(); var out = s.getOutputStream()) {
                        in.read();
                        Thread.sleep(DELAY_MS);          // server-side latency
                        out.write(1); out.flush();
                    } catch (Exception ignored) {}
                    return null;
                });
            }
        } catch (IOException ignored) {}
    }

    /** One real request/response over TCP: connect, write a byte, block on read. */
    static void call() {
        try (var s = new Socket("127.0.0.1", port);
             var out = s.getOutputStream(); var in = s.getInputStream()) {
            out.write(1); out.flush();
            in.read();                                   // this is the blocking point
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }

    static void time(String label, ThrowingRunnable body) throws Exception {
        var start = Instant.now();
        body.run();
        long ms = Duration.between(start, Instant.now()).toMillis();
        System.out.printf("%-48s %6d ms   %8.0f req/s%n", label, ms, TASKS / (ms / 1000.0));
    }
    interface ThrowingRunnable { void run() throws Exception; }
}
