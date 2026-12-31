# Defence sheet (20 minutes)

Rehearse at least once on the computer you will use on the day. Reload the database that morning (see README).

**English bonus:** the subject requires the presentation *and* the answers to be in English. Rehearse the answers below aloud, in your own words.

## Suggested plan

The slides are in `presentation/`; `AUTO-VISA-Notes.pdf` holds what to say on each one.

| Minutes | Slides | What | Speaker |
|---|---|---|---|
| 0–1 | 1–2 | The need: the two incidents | A |
| 1–4:30 | 3–5 | Use cases, inspection and report, categories and rules | A |
| 4:30–8 | 6–9 | Devices, states, closing, tables | B |
| 8–11 | 10, live | Normal visit, longest processing | B |
| 11–15:30 | live | One write fails, server stopped, forbidden operation | A |
| 15:30–16 | 11 | Limits, conclusion | A |
| 16–20 | backup if needed | Questions | both |

## The four demos

In the presentation, the order is 3, 2, 1, 4, after a normal visit.

Keep a `cmd` window open in the project folder, with the README's `M` variable set.

**1. Stopping the server.** Signed in as `hajar`, inspection 41, choose a point. Stop MySQL (XAMPP: *Stop*). Press `1`: "Failure" banner, red indicator, the screen stays open. Restart MySQL and enter the finding again: it goes through. The failure waits in that window and leaves with its next log entry: sign out there and sign in as `manager`, and it appears in the event log.

**2. One write fails.** Beforehand, as `yassine`: record every point of inspection 40 (opacity with the device, 4 s), without closing.
```
%M% < sql\demo\check.sql
%M% < sql\demo\invoice-failure.sql
```
Close: refused. Run `check.sql` again: same values as before. Then `%M% < sql\demo\end-failure.sql` and close: everything is recorded.

**3. The longest processing.** As `hajar`, inspection 41, *Air brakes*, start the reading (8 to 20 s). Meanwhile, open another inspection and sort the list. Show *Interrupt* as well.

**4. Forbidden operation.** As `yassine`, close inspection 40 a second time. As `manager`, *Event log* tab: a "Rule broken" line.

## Likely questions

**Why a composition between report and line, but not with the device?** The report creates the line, and the line disappears with it. The device exists beforehand and is used in other inspections.

**Composition or aggregation: how did you choose?** Two questions. Does destroying the whole destroy the part? Does the part belong to one whole only? Report and lines: yes twice, so composition. Driver catalogue and providers: no, so aggregation.

**Why is `Certification` a class?** Its two dates describe an inspector-device pair, not either of them alone.

**Why inheritance for vehicles and an interface for devices?** Vehicles share attributes and a common core of points. Devices share only three operations.

**Why is the measuring device an actor?** It is outside the system and exchanges data with it. It is a *secondary* actor: the system calls it, it never starts anything. The inspector is the primary actor.

**Which way do the include and extend arrows point?** Towards the case that is depended on. "Close" includes "Compute the verdict": the arrow goes from "Close" to "Compute". "Register a vehicle" extends "Search": the arrow goes from "Register" to "Search", with its condition.

**Why does "Sign in" have no include arrows?** It is a precondition: once per session, not once per service.

**Why is there no asynchronous message?** Every call waits for its answer, so all arrows have a filled head. The window stays usable because the whole call runs on a background thread, not because the message is asynchronous. No `signal` class is needed.

**What does the `critical` fragment mean?** The five writes form an indivisible block. The transaction guarantees it: all or nothing.

**Why a diamond in the state diagram?** The verdict is only known once `close()` has computed it. A choice point evaluates its guards at that moment. Exactly one of the three is always true.

**What triggers "Lapsed"?** A time event, `after(60 days)`. In the code, overdue inspections are marked before the operations that depend on it, and `reopen()` checks the deadline again.

**Where do you add a category?** A subclass of `Vehicle`, a `CategoryProvider`, one line in `META-INF/services`. See `Motorcycle` in the tests.

**How do you prevent a verdict from being changed?** There is no setter; `seal()` is visible only in the package and refuses a second call. An SQL trigger protects the recorded lines.

**What happens if the power fails during closing?** Nothing is final before the `COMMIT`: the server rolls back when it restarts.

**Where are connections opened and closed?** Only in `ConnectionSource`, with `try-with-resources`.

**Why lock with `FOR UPDATE`?** Two receptionists can both read "no inspection" at the same time, then each open one. With the lock, the second waits and sees the first one's inspection.

**SQL injection?** Every value goes through a `PreparedStatement` parameter, never through concatenation.

**What changes to move to PostgreSQL?** The URL in `autovisa.properties` and the creation script.

**How does interruption work?** The device checks `MeasurementMonitor.interruptionRequested()` during the measurement and stops by itself. The thread is never killed.

**`Comparator`, `HashMap`: where?** `InspectionSort` and `DailyInspections`.

**What did you assume?** See "Assumptions" in the report: immobilisation, opacity, scales, second failure.

## Classes to be able to explain line by line

`Inspection`, `Report`, `InspectionState`, `HeavyVehicleRule`, `InspectionService.close`, `ConnectionSource`, `DaoJdbc`, `BrakeTesterAdapter`, `MainWindow.execute`.
