package sel2in.comp.busybee;

import java.util.Random;

public class CpuTask implements Runnable {
    private volatile long runCount = 0;
    
    public long getRunCount() {
        return runCount;
    }
    
    @Override
    public void run() {
        Random random = new Random();
        while (!BusyBeeApplication.STOP_FLAG.get()) {
            double a = random.nextDouble() * 1000;
            double b = random.nextDouble() * 1000;
            double result = 0;
            for (int i = 0; i < 1000000; i++) {
                if (BusyBeeApplication.STOP_FLAG.get()) break;
                result += Math.sin(a) * Math.cos(b) * Math.tan(a + b);
                result = Math.sqrt(Math.abs(result)) * Math.pow(a, 0.1);
            }
            runCount++;
        }
    }

    public void stop() {
        // Uses global flag, but method exists for compliance
    }
}
