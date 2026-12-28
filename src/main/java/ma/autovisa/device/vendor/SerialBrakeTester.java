package ma.autovisa.device.vendor;

import java.util.Locale;
import java.util.Random;

/**
 * Simulation of the brake tester as its manufacturer delivers it: a dialogue in text frames.
 * "START" launches a cycle, "STAT" returns "RUN;progress" or "END;efficiency", "STOP" halts it.
 */
public class SerialBrakeTester {
    private final Random random = new Random();
    private long start;
    private long duration;
    private double efficiency;
    private boolean running;

    public synchronized String send(String frame) {
        switch (frame) {
            case "START" -> {
                start = System.nanoTime();
                duration = (8_000L + random.nextInt(12_001)) * 1_000_000L; // 8 to 20 seconds
                efficiency = Math.max(20, Math.min(80, 60 + random.nextGaussian() * 9));
                running = true;
                return "ACK";
            }
            case "STAT" -> {
                if (!running) return "ERR;IDLE";
                double share = (System.nanoTime() - start) / (double) duration;
                return share < 1 ? String.format(Locale.ROOT, "RUN;%.3f", share) : String.format(Locale.ROOT, "END;%.2f", efficiency);
            }
            case "STOP" -> { running = false; return "ACK"; }
            default -> { return "ERR;UNKNOWN"; }
        }
    }
}
