package sel2in.comp.busybee;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import jakarta.annotation.PreDestroy;

import java.io.*;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@SpringBootApplication
public class BusyBeeApplication implements CommandLineRunner {

    public static final AtomicBoolean STOP_FLAG = new AtomicBoolean(false);
    private final List<Object> tasks = new CopyOnWriteArrayList<>();
    private final ThreadPoolManager threadPoolManager;
    private final ApplicationContext context;
    private double stopAtMaxTemp = 100.0;
    private final AtomicReference<Double> maxTempOverall = new AtomicReference<>(-100.0);
    private String basePath;
    private Thread statsThread;

    @Autowired
    public BusyBeeApplication(ThreadPoolManager threadPoolManager, ApplicationContext context) {
        this.threadPoolManager = threadPoolManager;
        this.context = context;
    }

    public static void main(String[] args) {
        SpringApplication.run(BusyBeeApplication.class, args);
    }

    @Override
    public void run(String... args) throws Exception {
        if (args.length < 1) {
            System.err.println("Usage: java -jar app.jar <path_to_property_file>");
            return;
        }

        Properties props = loadProperties(args[0]);
        int cpuOnlyCount = Integer.parseInt(props.getProperty("cpuOnly", "0"));
        int fileCount = Integer.parseInt(props.getProperty("file", "0"));
        int remoteCount = Integer.parseInt(props.getProperty("cpuRemote", "0"));
        basePath = props.getProperty("basePath", "/tmp/busybee/");
        String statsCmd = props.getProperty("stats", "/b/cpuget");
        int stopAfterMinutes = Integer.parseInt(props.getProperty("stopAfter", "7"));
        stopAtMaxTemp = Double.parseDouble(props.getProperty("stopAtMaxTemp", "100.0"));

        Files.createDirectories(Paths.get(basePath));

        // Start tasks using virtual threads
        for (int i = 0; i < cpuOnlyCount; i++) {
            CpuTask task = new CpuTask();
            tasks.add(task);
            threadPoolManager.submitTask(task, "CPU-Task-" + i);
        }
        for (int i = 0; i < fileCount; i++) {
            FileTask task = new FileTask(basePath);
            tasks.add(task);
            threadPoolManager.submitTask(task, "File-Task-" + i);
        }
        for (int i = 0; i < remoteCount; i++) {
            RemoteTask task = new RemoteTask(basePath);
            tasks.add(task);
            threadPoolManager.submitTask(task, "Remote-Task-" + i);
        }

        // Stats scheduler using virtual thread
        statsThread = Thread.startVirtualThread(() -> {
            while (!STOP_FLAG.get()) {
                runStats(statsCmd, basePath);
                try {
                    Thread.sleep(15000);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        });

        // Stop timer - This thread will wait until timed out or interrupted
        try {
            TimeUnit.MINUTES.sleep(stopAfterMinutes);
            System.out.println("Stop timer reached (" + stopAfterMinutes + " min)");
        } catch (InterruptedException e) {
            // Likely stopped by max temp
            System.out.println("Main thread interrupted");
        }

        stopApplication();
    }

    @PreDestroy
    public synchronized void stopApplication() {
        if (STOP_FLAG.getAndSet(true)) return;
        
        System.out.println("Stopping application processes...");
        
        // Interrupt stats thread
        if (statsThread != null) {
            statsThread.interrupt();
        }

        // Call stop on each task
        for (Object task : tasks) {
            if (task instanceof CpuTask) ((CpuTask)task).stop();
            if (task instanceof FileTask) ((FileTask)task).stop();
            if (task instanceof RemoteTask) ((RemoteTask)task).stop();
        }
        
        sleep(2000);

        // Write final high temp
        writeHighTemp(basePath);
        sleep(150);
        System.out.println("Shutdown complete. Final Max Temp: " + maxTempOverall.get() + "°C");
        
        // Trigger Spring shutdown
        SpringApplication.exit(context, () -> 0);
    }

    private void sleep(int millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private Properties loadProperties(String path) throws IOException {
        Properties props = new Properties();
        try (InputStream input = new FileInputStream(path)) {
            props.load(input);
        }
        return props;
    }

    private void runStats(String cmd, String basePath) {
        try {
            ProcessBuilder pb = new ProcessBuilder("bash", "-c", cmd);
            pb.redirectErrorStream(true);
            Process process = pb.start();
            
            StringBuilder output = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    output.append(line).append("\n");
                }
            }
            process.waitFor();

            String outputStr = output.toString();
            Files.writeString(Paths.get(basePath, "stats.txt"), 
                             "--- " + LocalDateTime.now() + " ---\n" + outputStr + "\n", 
                             StandardOpenOption.CREATE, StandardOpenOption.APPEND);

            double currentHighTemp = parseAndTrackTemp(outputStr);
            printStatusSummary(currentHighTemp);

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private double parseAndTrackTemp(String output) {
        double currentHighTemp = -100.0;
        // temp1:        +63.0°C or edge:         +54.0°C
        Pattern pattern = Pattern.compile("([^\\s:]+):\\s+\\+?(-?\\d+\\.?\\d*)°C");
        Matcher matcher = pattern.matcher(output);
        while (matcher.find()) {
            try {
                double temp = Double.parseDouble(matcher.group(2));
                if (temp > currentHighTemp) {
                    currentHighTemp = temp;
                }
                maxTempOverall.updateAndGet(current -> Math.max(current, temp));
                
                if (temp >= stopAtMaxTemp) {
                    System.out.println("⚠️ CRITICAL: Temperature " + temp + "°C reached stop limit " + stopAtMaxTemp + "°C");
                    stopApplication();
                }
            } catch (NumberFormatException ignored) {}
        }
        return currentHighTemp;
    }
    
    private void printStatusSummary(double currentHighTemp) {
        // Line 1: Last line of remote task with non-20x response, or any remote task
        String remoteLine = "No remote tasks";
        RemoteTask non20xTask = null;
        RemoteTask anyTask = null;
        
        for (Object task : tasks) {
            if (task instanceof RemoteTask) {
                RemoteTask rt = (RemoteTask) task;
                anyTask = rt;
                int status = rt.getLastStatusCode();
                if (status < 200 || status >= 300) {
                    non20xTask = rt;
                    break;
                }
            }
        }
        
        RemoteTask selectedTask = non20xTask != null ? non20xTask : anyTask;
        if (selectedTask != null) {
            String lastResp = selectedTask.getLastResponse();
            if (lastResp.length() > 80) {
                lastResp = lastResp.substring(lastResp.length() - 80);
            }
            remoteLine = "Remote[" + selectedTask.getLastStatusCode() + "]: " + lastResp;
        }
        
        // Line 2: Task counts and run counts
        int cpuCount = 0, fileCount = 0, remoteCount = 0;
        long cpuRuns = 0, fileRuns = 0, remoteRuns = 0;
        
        for (Object task : tasks) {
            if (task instanceof CpuTask) {
                cpuCount++;
                cpuRuns += ((CpuTask) task).getRunCount();
            } else if (task instanceof FileTask) {
                fileCount++;
                fileRuns += ((FileTask) task).getRunCount();
            } else if (task instanceof RemoteTask) {
                remoteCount++;
                remoteRuns += ((RemoteTask) task).getRunCount();
            }
        }
        
        String tasksLine = String.format("Tasks: CPU=%d(%d) File=%d(%d) Remote=%d(%d)", 
                                        cpuCount, cpuRuns, fileCount, fileRuns, remoteCount, remoteRuns);
        
        // Line 3: Current time, current high temp, and all-time high temp
        String tempLine = String.format("%s | CurrentHigh=%.1f°C | AllTimeHigh=%.1f°C", 
                                       LocalDateTime.now(), currentHighTemp, maxTempOverall.get());
        
        // Print all three lines
        System.out.println(remoteLine);
        System.out.println(tasksLine);
        System.out.println(tempLine);
    }

    private void writeHighTemp(String basePath) {
        try {
            String log = LocalDateTime.now() + " - Max Temp: " + maxTempOverall.get() + "°C\n";
            Files.writeString(Paths.get(basePath, "hightemp.txt"), log, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            System.out.println("Highest temp recorded: " + maxTempOverall.get());
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}
