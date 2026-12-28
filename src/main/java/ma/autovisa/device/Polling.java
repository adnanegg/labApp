package ma.autovisa.device;

import ma.autovisa.error.MeasurementInterruptedException;

/** Short pause between two polls of a device, alert to an interruption request. */
final class Polling {
    private Polling() { }

    static void pause(MeasurementMonitor monitor) {
        try {
            if (monitor.interruptionRequested()) throw new InterruptedException();
            Thread.sleep(100);
        } catch (InterruptedException e) {
            throw new MeasurementInterruptedException("Reading interrupted: no value was recorded.");
        }
    }
}
