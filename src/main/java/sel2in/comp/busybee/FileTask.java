package sel2in.comp.busybee;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Random;
import java.util.UUID;

public class FileTask implements Runnable {
    private final String basePath;
    private volatile long runCount = 0;

    public FileTask(String basePath) {
        this.basePath = basePath;
    }
    
    public long getRunCount() {
        return runCount;
    }

    @Override
    public void run() {
        String fileName = "file_" + Thread.currentThread().getId() + "_" + UUID.randomUUID().toString() + ".txt";
        Random random = new Random();
        byte[] data = new byte[1024 * 1024]; // 1MB buffer
        
        while (!BusyBeeApplication.STOP_FLAG.get()) {
            random.nextBytes(data);
            try {
                Files.write(Paths.get(basePath, fileName), data);
                runCount++;
                // Maybe sleep a bit to not saturate IO completely if needed, 
                // but the goal is to be a "busy bee".
                Thread.sleep(100);
            } catch (IOException | InterruptedException e) {
                if (e instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
            }
        }
    }

    public void stop() {
        // Compliance
    }
}
