package sel2in.comp.busybee;

import org.springframework.stereotype.Component;
import jakarta.annotation.PreDestroy;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

@Component
public class ThreadPoolManager {
    private final ExecutorService virtualThreadExecutor;
    
    public ThreadPoolManager() {
        this.virtualThreadExecutor = Executors.newVirtualThreadPerTaskExecutor();
    }
    
    public void submitTask(Runnable task, String taskName) {
        virtualThreadExecutor.submit(() -> {
            Thread.currentThread().setName(taskName);
            try {
                task.run();
            } catch (Exception e) {
                System.err.println("Exception in thread " + taskName + ":");
                e.printStackTrace();
            }
        });
    }
    
    @PreDestroy
    public void shutdown() {
        System.out.println("Shutting down ThreadPoolManager...");
        virtualThreadExecutor.shutdown();
        try {
            if (!virtualThreadExecutor.awaitTermination(10, TimeUnit.SECONDS)) {
                virtualThreadExecutor.shutdownNow();
            }
        } catch (InterruptedException e) {
            virtualThreadExecutor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
