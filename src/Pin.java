import java.util.concurrent.Executors;

public class Pin {
    public static void main(String[] args) throws Exception {
        try (var ex = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 3; i++) {
                final Object lock = new Object();
                ex.submit(() -> { synchronized (lock) { Thread.sleep(50); } return null; });
            }
        }
    }
}
