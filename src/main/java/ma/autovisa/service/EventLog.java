package ma.autovisa.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import ma.autovisa.error.AutoVisaException;
import ma.autovisa.error.BusinessRuleException;
import ma.autovisa.error.MeasurementInterruptedException;
import ma.autovisa.persistence.EventLogDao;
import ma.autovisa.persistence.EventLogDao.Entry;
import ma.autovisa.persistence.EventLogDao.Kind;

/**
 * The centre's event log. Each entry goes first to a local file, then to the database. If the database
 * is down, the entry waits in memory and leaves with the next one: a database failure therefore stays
 * visible in the centre manager's log. Writing has its own thread and its own connection, outside
 * the current transaction: rolling back an operation does not erase the trace of its failure.
 */
public class EventLog implements AutoCloseable {
    private static final int MAX_WAIT = 1000;
    private final EventLogDao dao;
    private final Path file;
    private final Clock clock;
    private final Deque<Entry> pending = new ArrayDeque<>();
    private final ExecutorService thread = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "log");
        t.setDaemon(true);
        return t;
    });

    public EventLog(EventLogDao dao, Path file, Clock clock) {
        this.dao = dao;
        this.file = file;
        this.clock = clock;
    }

    public void action(String user, String operation, String detail) { write(Kind.ACTION, user, operation, detail); }

    /** The exception type is enough to tell a broken rule from a failure. */
    public void failure(String user, String operation, Throwable e) {
        if (e instanceof MeasurementInterruptedException) { action(user, operation, e.getMessage()); return; }
        boolean rule = e instanceof BusinessRuleException;
        String detail = e instanceof AutoVisaException ? e.getMessage() : "Unexpected error: " + e;
        Throwable cause = e.getCause();
        if (!rule && cause != null) detail += " [" + String.valueOf(cause.getMessage()).lines().findFirst().orElse("") + "]";
        write(rule ? Kind.RULE : Kind.FAILURE, user, operation, detail);
    }

    public List<Entry> latest(Kind kind) { return dao.latest(kind, 500); }

    private void write(Kind kind, String user, String operation, String detail) {
        Entry e = new Entry(LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS), kind, user, operation, detail);
        thread.execute(() -> {
            toFile(e);
            if (pending.size() < MAX_WAIT) pending.add(e);
            toDatabase();
        });
    }

    private void toDatabase() {
        try {
            while (!pending.isEmpty()) {
                dao.insert(pending.peek());
                pending.remove();
            }
        } catch (RuntimeException databaseDown) {
            // Already written to the file; tried again with the next entry.
        }
    }

    private void toFile(Entry e) {
        String line = String.join("\t", e.recordedAt().toString(), e.kind().name(), e.user(), e.operation(),
                e.detail().replaceAll("\\s+", " ")) + System.lineSeparator();
        try {
            if (file.getParent() != null) Files.createDirectories(file.getParent());
            Files.writeString(file, line, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException disk) {
            System.err.print("Log not writable: " + line);
        }
    }

    /** Waits until the entries already submitted are written. */
    @Override public void close() {
        thread.shutdown();
        try {
            thread.awaitTermination(4, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
