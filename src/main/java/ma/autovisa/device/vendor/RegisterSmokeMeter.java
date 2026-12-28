package ma.autovisa.device.vendor;

import java.util.Random;

/**
 * Simulation of a smoke meter from another manufacturer: no frames, but numeric registers.
 * Writing 1 to COMMAND starts, 0 stops; STATE runs from 0 to 100; VALUE is in hundredths of m⁻¹.
 */
public class RegisterSmokeMeter {
    public static final int COMMAND = 0x10, STATE = 0x20, VALUE = 0x21;
    private final Random random = new Random();
    private long start;
    private boolean active;
    private int hundredths;

    public synchronized void write(int register, int value) {
        if (register != COMMAND) throw new IllegalArgumentException("Read-only register");
        active = value == 1;
        if (active) {
            start = System.nanoTime();
            hundredths = (int) Math.max(20, 110 + random.nextGaussian() * 45);
        }
    }

    public synchronized int read(int register) {
        return switch (register) {
            case STATE -> active ? (int) Math.min(100, (System.nanoTime() - start) / 40_000_000L) : -1; // 4 seconds
            case VALUE -> hundredths;
            default -> throw new IllegalArgumentException("Unknown register");
        };
    }
}
