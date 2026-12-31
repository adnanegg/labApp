# AUTO-VISA

Management software for a vehicle inspection centre. Java 17, JavaFX, MySQL or MariaDB (PostgreSQL too).

## Installing on Windows

You need **Java 17 or later** (`java -version`) and **MySQL or MariaDB** (XAMPP is fine).

**1. Start the database** (XAMPP: *Start* button next to MySQL).

**2. Create the database.** In the `cmd` command prompt (not PowerShell, which rejects `<`), from the project folder:

```
set M=C:\xampp\mysql\bin\mysql --default-character-set=utf8mb4 -u root
%M% < sql\schema-mysql.sql
%M% autovisa < sql\demo-data.sql
%M% < sql\app-account.sql
```

If `root` has a password, add `-p` to the first line. With MySQL alone, replace the path with the one to your `mysql.exe`.

**3. Configure.** Copy `autovisa.properties.example` as `autovisa.properties`, in the same place. It holds the database address, the account and the password; it is never delivered with the code.

**4. Run it**, whichever way you prefer, always from the folder that contains `autovisa.properties`:

- `java -jar auto-visa-windows.jar` (the jar is not in the repository: see below to build it)
- with Maven: `mvn javafx:run`
- in IntelliJ: open `pom.xml`, then run the class `ma.autovisa.ui.Launcher`

To build the Windows jar: `mvn package -Pwindows` (the result is in `target`; copy it next to `autovisa.properties`).

## Demo accounts

Password of every account: `demo1234`

| Username | Position |
|---|---|
| `salma`, `karim` | Reception |
| `yassine`, `hajar`, `mehdi`, `nadia`, `omar`, `sara` | Inspectors |
| `manager` | Centre manager |

Inspections open at the start: 40 (light vehicle, yassine), 41 (heavy vehicle, hajar), 42 (mehdi, whose smoke meter certification has expired).

## Starting again from scratch

The demo dates are computed on the day of loading: **reload the database on the morning of the defence.** To do so, repeat step 2. The first script deletes the existing `autovisa` database and creates it again.

## Organisation

| Folder | Content |
|---|---|
| `src/main/java/ma/autovisa/domain` | Business rules, with no interface or database |
| `.../device` | Common interface and simulated drivers |
| `.../service` | Rights, transactions, event log, PDF |
| `.../persistence` | DAO interfaces; `jdbc` holds all the SQL |
| `.../ui` | JavaFX screens |
| `sql` | Schemas, data, demo scripts |
| `uml` | Diagrams (PlantUML sources and images) |
| `report` | Project report: LaTeX source, figures and PDF |
| `presentation` | Defence slides (PowerPoint and PDF), speaker notes, LaTeX source |

The PDFs produced go to `documents`, the local log to `log`.

## Tests

`mvn test` runs the 13 domain tests. The 14 integration tests need a **separate database** (they write to it), loaded with the schema and the demo data, and three environment variables: `AUTOVISA_TEST_URL`, `AUTOVISA_TEST_USER`, `AUTOVISA_TEST_PASSWORD`. Without them, they are skipped.

## Report

The source is `report/AUTO-VISA-Report.tex`; the cover details (logo, names, teacher) are at the top of the file. To rebuild the PDF, run this from the `report` folder:

```
latexmk -pdf AUTO-VISA-Report.tex
```

Without LaTeX installed, upload the `report` folder to Overleaf and compile with pdfLaTeX. The diagrams in `report/figures` are PDF exports of those in `uml`: a changed diagram must be exported again.

## Slides

From the `presentation` folder: `latexmk -pdf AUTO-VISA-Slides.tex` for the slides, `latexmk -pdf AUTO-VISA-Notes.tex` for the speaker notes. They use the figures of `report/figures`, so keep both folders side by side.

`AUTO-VISA-Slides.pptx` is a separate, editable PowerPoint version of the same slides, with the notes in the notes pane. A change made in one version must be repeated in the other.
