package ma.autovisa.device;

/** Link between a running measurement and whoever watches it: progress one way, interruption the other. */
public interface MeasurementMonitor {
    void progress(double fraction);
    boolean interruptionRequested();
}
