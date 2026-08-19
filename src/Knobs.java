import java.time.*;
import java.util.concurrent.Executors;

public class Knobs {
    public static void main(String[] args) throws Exception {
        int tasks = 2000;
        var start = Instant.now();
        try (var ex = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < tasks; i++) {
                final Object lock = new Object();
                ex.submit(() -> { synchronized (lock) { Thread.sleep(100); } return null; });
            }
        }
        long ms = Duration.between(start, Instant.now()).toMillis();
        System.out.printf("parallelism=%-12s maxPoolSize=%-12s %6d ms%n",
            System.getProperty("jdk.virtualThreadScheduler.parallelism", "default"),
            System.getProperty("jdk.virtualThreadScheduler.maxPoolSize", "default"), ms);
    }
}
