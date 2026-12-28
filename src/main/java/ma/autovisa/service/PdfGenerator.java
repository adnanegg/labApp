package ma.autovisa.service;

import java.awt.Color;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import ma.autovisa.domain.CentreRules;
import ma.autovisa.domain.Printable;
import ma.autovisa.domain.PrintableDocument;
import ma.autovisa.domain.PrintableDocument.Field;
import ma.autovisa.error.TechnicalFailureException;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;

/** Lays out any {@link Printable} as an A4 PDF, without knowing which document it is. */
public class PdfGenerator {
    private static final float MARGIN = 50, LINE_SPACING = 17, WIDTH = PDRectangle.A4.getWidth() - 2 * MARGIN;
    private static final Color INK = new Color(0x1B2A33), BLUE = new Color(0x0F5C7A), GREY = new Color(0x5E6E78), RULE_COLOUR = new Color(0xD5DDE2);
    private final Path directory;

    public PdfGenerator(Path directory) { this.directory = directory; }

    public Path generate(Printable printable) {
        try (PDDocument pdf = new PDDocument()) {
            new Page(pdf).draw(printable.toDocument());
            Files.createDirectories(directory);
            Path file = directory.resolve(printable.fileName() + ".pdf");
            pdf.save(file.toFile());
            return file;
        } catch (IOException e) {
            throw new TechnicalFailureException("The document could not be created. Close it if it is already open, then try again.", e);
        }
    }

    private static final class Page {
        private final PDDocument pdf;
        private final PDFont normal;
        private final PDFont bold;
        private PDPageContentStream stream;
        private float y;

        Page(PDDocument pdf) throws IOException {
            this.pdf = pdf;
            this.normal = font("DejaVuSans.ttf");
            this.bold = font("DejaVuSans-Bold.ttf");
        }

        private PDFont font(String name) throws IOException {
            try (InputStream in = PdfGenerator.class.getResourceAsStream("/fonts/" + name)) { return PDType0Font.load(pdf, in); }
        }

        void draw(PrintableDocument document) throws IOException {
            newPage();
            try {
                text(bold, 15, BLUE, MARGIN, "AUTO-VISA");
                String approval = "Approved centre no. " + CentreRules.APPROVAL_NUMBER;
                text(normal, 8, GREY, MARGIN + WIDTH - width(normal, 8, approval), approval);
                y -= 12;
                drawRule();
                y -= 32;
                text(bold, 17, INK, MARGIN, document.title());
                y -= 18;
                text(normal, 10, GREY, MARGIN, document.reference());
                y -= 28;
                for (Field c : document.header()) field(c, false);
                y -= 12;
                drawTable(document);
                y -= 14;
                for (Field c : document.footer()) field(c, true);
            } finally {
                stream.close();
            }
        }

        private void newPage() throws IOException {
            if (stream != null) stream.close();
            PDPage page = new PDPage(PDRectangle.A4);
            pdf.addPage(page);
            stream = new PDPageContentStream(pdf, page);
            y = PDRectangle.A4.getHeight() - 60;
        }

        private void field(Field c, boolean highlighted) throws IOException {
            text(normal, 9, GREY, MARGIN, c.label());
            for (String line : wrap(highlighted ? bold : normal, 10, c.value(), WIDTH - 150)) {
                text(highlighted ? bold : normal, 10, INK, MARGIN + 150, line);
                advance(LINE_SPACING);
            }
        }

        private void drawTable(PrintableDocument document) throws IOException {
            float[] x = positions(document.columns().size());
            headers(document, x);
            for (List<String> line : document.lines()) {
                List<List<String>> cells = new ArrayList<>();
                int height = 1;
                for (int i = 0; i < line.size(); i++) {
                    List<String> chunks = wrap(normal, 9, line.get(i), x[i + 1] - x[i] - 8);
                    cells.add(chunks);
                    height = Math.max(height, chunks.size());
                }
                if (y - height * 12 < 70) { newPage(); headers(document, x); }
                float top = y;
                for (int i = 0; i < cells.size(); i++) {
                    y = top;
                    for (String chunk : cells.get(i)) { text(normal, 9, INK, x[i], chunk); y -= 12; }
                }
                y = top - (height - 1) * 12 - 6;
                drawRule();
                y -= 14;
            }
        }

        private void headers(PrintableDocument document, float[] x) throws IOException {
            for (int i = 0; i < document.columns().size(); i++) text(bold, 9, BLUE, x[i], document.columns().get(i));
            y -= 6;
            drawRule();
            y -= 14;
        }

        /** First column twice as wide when there are few columns; even split otherwise. */
        private static float[] positions(int n) {
            float[] x = new float[n + 1];
            float share = WIDTH / (n + (n <= 3 ? 1 : 0.4f));
            x[0] = MARGIN;
            for (int i = 1; i <= n; i++) x[i] = x[i - 1] + (i == 1 ? share * (n <= 3 ? 2 : 1.4f) : share);
            return x;
        }

        private void advance(float step) throws IOException { y -= step; if (y < 60) newPage(); }

        private void drawRule() throws IOException {
            stream.setStrokingColor(RULE_COLOUR);
            stream.moveTo(MARGIN, y);
            stream.lineTo(MARGIN + WIDTH, y);
            stream.stroke();
        }

        private void text(PDFont font, float fontSize, Color colour, float x, String s) throws IOException {
            stream.beginText();
            stream.setNonStrokingColor(colour);
            stream.setFont(font, fontSize);
            stream.newLineAtOffset(x, y);
            stream.showText(printable(font, s));
            stream.endText();
        }

        private static List<String> wrap(PDFont font, float fontSize, String s, float maximum) throws IOException {
            List<String> lines = new ArrayList<>();
            StringBuilder current = new StringBuilder();
            for (String word : s.split("\\s+")) {
                String trial = current.isEmpty() ? word : current + " " + word;
                if (!current.isEmpty() && width(font, fontSize, trial) > maximum) {
                    lines.add(current.toString());
                    current = new StringBuilder(word);
                } else {
                    current = new StringBuilder(trial);
                }
            }
            lines.add(current.toString());
            return lines;
        }

        private static float width(PDFont font, float fontSize, String s) throws IOException {
            return font.getStringWidth(printable(font, s)) / 1000 * fontSize;
        }

        /** Replaces characters missing from the font: an exotic name must not prevent printing. */
        private static String printable(PDFont font, String s) {
            StringBuilder output = new StringBuilder();
            s.codePoints().forEach(c -> {
                String character = new String(Character.toChars(c));
                try {
                    font.encode(character);
                    output.append(character);
                } catch (IOException | IllegalArgumentException absent) {
                    output.append('?');
                }
            });
            return output.toString();
        }
    }
}
