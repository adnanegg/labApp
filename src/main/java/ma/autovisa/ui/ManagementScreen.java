package ma.autovisa.ui;

import static ma.autovisa.ui.Forms.badgeColumn;
import static ma.autovisa.ui.Forms.button;
import static ma.autovisa.ui.Forms.card;
import static ma.autovisa.ui.Forms.column;
import static ma.autovisa.ui.Forms.fields;
import static ma.autovisa.ui.Forms.fill;
import static ma.autovisa.ui.Forms.line;
import static ma.autovisa.ui.Forms.note;
import static ma.autovisa.ui.Forms.table;
import static ma.autovisa.ui.Forms.title;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;
import javafx.scene.Node;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ChoiceDialog;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;
import ma.autovisa.device.DriverProvider;
import ma.autovisa.domain.CentreRules;
import ma.autovisa.domain.Certification;
import ma.autovisa.domain.Device;
import ma.autovisa.domain.Inspector;
import ma.autovisa.error.InvalidInputException;
import ma.autovisa.persistence.EventLogDao.Entry;
import ma.autovisa.persistence.EventLogDao.Kind;
import ma.autovisa.persistence.InspectionSummary;
import ma.autovisa.persistence.StatisticsDao;
import ma.autovisa.service.ManagementService;
import ma.autovisa.service.MonthlyStatement;

/** Centre manager's office: one tab per responsibility. */
class ManagementScreen implements RoleScreen {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy"), INSTANT = DateTimeFormatter.ofPattern("dd/MM HH:mm:ss");

    private final MainWindow window;
    private final ManagementService service;
    private final TabPane root = new TabPane();
    private final DailyList list;
    private final TableView<InspectionSummary> retests = table("No retest pending.");
    private final TableView<Inspector> inspectors = table("No inspectors.");
    private final TableView<Certification> certifications = table("Choose an inspector, or add a certification.");
    private final TableView<Device> devices = table("The inventory is empty.");
    private final TableView<Entry> log = table("Nothing to report.");
    private final ComboBox<Object> kind = new ComboBox<>();
    private final TableView<StatisticsDao.Row> statistics = table("No inspection was closed that month.");
    private final ComboBox<YearMonth> month = new ComboBox<>();
    private final Label total = new Label("—"), rate = new Label("—");
    private MonthlyStatement statement;

    ManagementScreen(MainWindow window) {
        this.window = window;
        this.service = window.session().management();
        this.list = new DailyList(window, "Today's inspections", r -> true);
        list.addAction("_Reassign…", () -> list.selected().ifPresent(r -> chooseInspector("Reassign inspection no. " + r.number(),
                i -> act(() -> service.reassign(r.number(), i.id()), "Inspection no. " + r.number() + " reassigned to " + i + "."))));
        root.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        root.getTabs().addAll(tab("Today's inspections", list.root()), tab("Retests", retestsTab()),
                tab("Inspectors and certifications", inspectorsTab()), tab("Devices", devicesTab()),
                tab("Event log", eventLogTab()), tab("Statistics", statisticsTab()));
        root.getSelectionModel().selectedIndexProperty().addListener((o, a, b) -> refresh());
    }

    @Override public Node root() { return root; }

    /** Only the visible tab is reloaded. */
    @Override public void refresh() {
        switch (root.getSelectionModel().getSelectedIndex()) {
            case 0 -> list.refresh();
            case 1 -> window.execute(service::pendingRetests, l -> fill(retests, l, InspectionSummary::number));
            case 2 -> window.execute(service::inspectors, l -> { fill(inspectors, l, Inspector::id); showCertifications(); });
            case 3 -> window.execute(service::devices, l -> fill(devices, l, Device::id));
            case 4 -> {
                Kind n = kind.getValue() instanceof Kind x ? x : null;
                window.execute(() -> service.log(n), l -> fill(log, l, e -> e));
            }
            default -> {
                YearMonth m = month.getValue();
                window.execute(() -> service.monthlyStatement(m), this::showStatement);
            }
        }
    }

    private static Tab tab(String name, Node content) {
        VBox v = new VBox(content);
        VBox.setVgrow(content, Priority.ALWAYS);
        v.getStyleClass().add("page");
        return new Tab(name, v);
    }

    // ----- tabs

    private Node retestsTab() {
        column(retests, "Inspection", 70, InspectionSummary::number);
        column(retests, "Plate number", 140, InspectionSummary::plateNumber);
        column(retests, "Cat.", 50, InspectionSummary::category);
        column(retests, "Inspector", 160, InspectionSummary::inspector);
        column(retests, "Inspection closed on", 140, r -> DATE.format(r.visitClosedAt()));
        column(retests, "Return before", 160, r -> DATE.format(limit(r)));
        badgeColumn(retests, "Days left", 110, r -> ChronoUnit.DAYS.between(LocalDate.now(), limit(r)),
                j -> List.of("badge", j <= 7 ? "bad" : j <= 20 ? "waiting" : "good"));
        return card(title("Pending retests"),
                note("An inspection can be reopened only once, within " + CentreRules.RETEST_DEADLINE_DAYS + " days. After that it lapses and leaves this list."),
                retests, line(button("_Reopen for retest…", () -> selected(retests, "an inspection").ifPresent(r ->
                        chooseInspector("Reopen inspection no. " + r.number(),
                                i -> act(() -> service.reopen(r.number(), i.id()), "Inspection no. " + r.number() + " reopened and assigned to " + i + "."))), "primary")));
    }

    private static LocalDate limit(InspectionSummary r) { return r.visitClosedAt().toLocalDate().plusDays(CentreRules.RETEST_DEADLINE_DAYS); }

    private Node inspectorsTab() {
        column(inspectors, "Name", 180, Inspector::fullName);
        column(inspectors, "Username", 110, Inspector::username);
        column(inspectors, "Inspections", 80, Inspector::inspectionCount);
        inspectors.getSelectionModel().selectedItemProperty().addListener((o, a, b) -> showCertifications());
        column(certifications, "Device", 180, c -> c.device().description());
        column(certifications, "Obtained on", 100, c -> DATE.format(c.obtainedOn()));
        column(certifications, "Expires on", 100, c -> DATE.format(c.expiresOn()));
        badgeColumn(certifications, "Status", 90, c -> c.isValid(LocalDate.now()) ? "Valid" : "Expired", ManagementScreen::validityStyles);
        VBox left = card(title("Inspectors"), inspectors, line(button("_Add…", this::addInspector, "primary"),
                button("Re_move", () -> selected(inspectors, "an inspector").ifPresent(i -> {
                    if (Forms.confirm("Remove " + i + "?", "The account will be deactivated. Past inspections can still be viewed."))
                        act(() -> service.removeInspector(i), i + " removed.");
                }))));
        VBox right = card(title("Certifications"), certifications, line(button("_Certify or renew…", this::certify, "primary"),
                button("Re_voke", () -> selected(certifications, "a certification").ifPresent(c ->
                        act(() -> service.removeCertification(c), "Certification revoked.")))));
        HBox.setHgrow(left, Priority.ALWAYS);
        HBox.setHgrow(right, Priority.ALWAYS);
        return new HBox(16, left, right);
    }

    private static List<String> validityStyles(String s) { return List.of("badge", s.startsWith("Valid") ? "good" : "bad"); }

    private void showCertifications() {
        Inspector i = inspectors.getSelectionModel().getSelectedItem();
        fill(certifications, i == null ? List.of() : i.certifications(), c -> c.device().id());
    }

    private Node devicesTab() {
        column(devices, "Description", 220, Device::description);
        column(devices, "Serial no.", 120, Device::serialNumber);
        column(devices, "Driver", 120, Device::driverCode);
        column(devices, "Calibrated until", 140, d -> DATE.format(d.calibratedUntil()));
        badgeColumn(devices, "Calibration", 110, d -> d.calibrationValid(LocalDate.now()) ? "Valid" : "Expired", ManagementScreen::validityStyles);
        return card(title("Device inventory"), devices, line(button("_Add…", this::addDevice, "primary"),
                button("Ca_libration…", this::calibrate),
                button("Re_move", () -> selected(devices, "a device").ifPresent(device -> {
                    if (Forms.confirm("Remove “" + device + "”?", "It leaves the inventory. Past reports still mention it."))
                        act(() -> service.removeDevice(device), device + " removed from the inventory.");
                }))));
    }

    private Node eventLogTab() {
        kind.getItems().add("All");
        kind.getItems().addAll((Object[]) Kind.values());
        kind.setValue("All");
        kind.setOnAction(e -> refresh());
        column(log, "Date", 120, e -> INSTANT.format(e.recordedAt()));
        badgeColumn(log, "Kind", 130, Entry::kind,
                n -> List.of("badge", switch (n) { case FAILURE -> "bad"; case RULE -> "waiting"; case ACTION -> "neutral"; }));
        column(log, "User", 140, Entry::user);
        column(log, "Operation", 230, Entry::operation);
        column(log, "Detail", 460, Entry::detail);
        return card(line(title("Event log"), Forms.spacer(), new Label("Show"), kind), log);
    }

    private Node statisticsTab() {
        for (int i = 0; i < 24; i++) month.getItems().add(YearMonth.now().minusMonths(i));
        month.setValue(YearMonth.now());
        month.setConverter(new StringConverter<>() {
            private final DateTimeFormatter f = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.UK);
            @Override public String toString(YearMonth m) { return m == null ? "" : f.format(m); }
            @Override public YearMonth fromString(String s) { return null; }
        });
        month.setOnAction(e -> refresh());
        column(statistics, "Category", 110, StatisticsDao.Row::category);
        column(statistics, "Inspector", 220, StatisticsDao.Row::inspector);
        column(statistics, "Inspections", 100, StatisticsDao.Row::inspections);
        column(statistics, "Retests ordered", 200, StatisticsDao.Row::retestsOrdered);
        column(statistics, "Rate", 100, l -> MonthlyStatement.percentage(l.retestsOrdered() / (double) l.inspections()));
        total.getStyleClass().add("figure");
        rate.getStyleClass().add("figure");
        return card(line(title("Monthly statement"), Forms.spacer(), new Label("Month"), month,
                        button("Prin_t…", () -> { if (statement != null) window.print(statement); })),
                new HBox(40, new VBox(total, note("inspections closed")), new VBox(rate, note("retest rate"))), statistics);
    }

    private void showStatement(MonthlyStatement r) {
        statement = r;
        total.setText(String.valueOf(r.totalInspections()));
        rate.setText(MonthlyStatement.percentage(r.retestRate()));
        statistics.getItems().setAll(r.lines());
    }

    // ----- dialogs

    private void addInspector() {
        TextField firstName = new TextField(), lastName = new TextField(), username = new TextField();
        PasswordField pwd = new PasswordField();
        if (form("New inspector", "_First name", firstName, "_Last name", lastName, "_Username", username, "_Password", pwd))
            act(() -> service.addInspector(username.getText(), pwd.getText(), lastName.getText(), firstName.getText()), "Inspector added.");
    }

    private void certify() {
        selected(inspectors, "an inspector").ifPresent(i -> window.execute(service::devices, l -> {
            ComboBox<Device> device = new ComboBox<>();
            device.getItems().setAll(l);
            DatePicker start = new DatePicker(LocalDate.now()), end = new DatePicker(LocalDate.now().plusYears(1));
            if (form("Certify " + i, "_Device", device, "_Obtained on", start, "_Expires on", end))
                act(() -> service.certify(i.id(), device.getValue(), start.getValue(), end.getValue()), "Certification saved.");
        }));
    }

    private void addDevice() {
        TextField serial = new TextField(), description = new TextField();
        ComboBox<DriverProvider> driver = new ComboBox<>();
        driver.getItems().setAll(new ArrayList<>(window.centre().drivers().all()));
        driver.setConverter(new StringConverter<>() {
            @Override public String toString(DriverProvider f) { return f == null ? "" : f.label(); }
            @Override public DriverProvider fromString(String s) { return null; }
        });
        driver.getSelectionModel().selectFirst();
        DatePicker end = new DatePicker(LocalDate.now().plusYears(1));
        if (form("New device", "_Description", description, "_Serial no.", serial, "Dri_ver", driver, "_Calibrated until", end))
            act(() -> service.addDevice(serial.getText(), description.getText(), driver.getValue().code(), end.getValue()), "Device added.");
    }

    private void calibrate() {
        selected(devices, "a device").ifPresent(device -> {
            DatePicker end = new DatePicker(LocalDate.now().plusYears(1));
            if (form("Calibration of “" + device + "”", "_Valid until", end)) act(() -> service.updateCalibration(device, end.getValue()), "Calibration updated.");
        });
    }

    private void chooseInspector(String title, Consumer<Inspector> followUp) {
        window.execute(service::inspectors, l -> {
            ChoiceDialog<Inspector> d = new ChoiceDialog<>(l.isEmpty() ? null : l.get(0), l);
            d.setTitle("AUTO-VISA");
            d.setHeaderText(title);
            d.setContentText("Inspector:");
            d.showAndWait().ifPresent(followUp);
        });
    }

    private static boolean form(String title, Object... pairs) {
        Dialog<ButtonType> d = new Dialog<>();
        d.setTitle("AUTO-VISA");
        d.setHeaderText(title);
        d.getDialogPane().setContent(fields(pairs));
        d.getDialogPane().setMinWidth(420);
        d.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        MainWindow.later(((Node) pairs[1])::requestFocus);
        return d.showAndWait().filter(b -> b == ButtonType.OK).isPresent();
    }

    private void act(Runnable action, String success) {
        window.execute(() -> { action.run(); return null; }, x -> { window.success(success); refresh(); });
    }

    private <T> Optional<T> selected(TableView<T> t, String what) {
        T x = t.getSelectionModel().getSelectedItem();
        if (x == null) window.error(new InvalidInputException("First choose " + what + "."));
        return Optional.ofNullable(x);
    }
}
