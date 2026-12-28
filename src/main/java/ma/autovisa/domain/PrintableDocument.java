package ma.autovisa.domain;

import java.util.List;

/** Neutral content of a document: what it says, without deciding on its layout. */
public record PrintableDocument(String title, String reference, List<Field> header,
                                List<String> columns, List<List<String>> lines, List<Field> footer) {
    public record Field(String label, String value) { }
}
