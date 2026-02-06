package sel2in.comp.busybee;

import java.io.IOException;
import java.math.BigInteger;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.Executors;

public class RemoteTask implements Runnable {
    private static final HttpClient client = HttpClient.newBuilder()
            .executor(Executors.newVirtualThreadPerTaskExecutor())
            .build();
    
    private final String basePath;
    private volatile String lastResponse = "";
    private volatile int lastStatusCode = 0;
    private volatile long runCount = 0;

    public RemoteTask(String basePath) {
        this.basePath = basePath;
    }
    
    public String getLastResponse() {
        return lastResponse;
    }
    
    public int getLastStatusCode() {
        return lastStatusCode;
    }
    
    public long getRunCount() {
        return runCount;
    }

    @Override
    public void run() {
        String fileName = "remote_" + Thread.currentThread().getId() + "_" + UUID.randomUUID().toString() + ".txt";
        Random random = new Random();

        while (!BusyBeeApplication.STOP_FLAG.get()) {
            try {
                // HTTP GET
                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create("https://sel2in.com/up6.php"))
                        .GET()
                        .build();

                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
                
                lastStatusCode = response.statusCode();
                lastResponse = response.body();
                runCount++;
                
                // Write response to file (append)
                Files.writeString(Paths.get(basePath, fileName), 
                                 response.body() + "\n", 
                                 StandardOpenOption.CREATE, StandardOpenOption.APPEND);

                // Sleep for 1ms or something? "sleeps for 1" - usually means 1 second in these contexts, but could mean 1ms. 
                // Let's assume 1 second as it says "sleeps for 1 does some random math".
                Thread.sleep(1000);

                // Random math - 100 iterations with big random numbers
                for (int i = 0; i < 100; i++) {
                    BigInteger b1 = new BigInteger(512, random);
                    BigInteger b2 = new BigInteger(512, random);
                    BigInteger result = b1.multiply(b2).divide(b1.add(BigInteger.ONE)).pow(2);
                }

            } catch (IOException | InterruptedException e) {
                if (e instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
                lastStatusCode = 0;
                lastResponse = "Error: " + e.getMessage();
            }
        }
    }

    public void stop() {
        // Compliance
    }
}
