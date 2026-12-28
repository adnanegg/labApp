package ma.autovisa.domain;

/** Anything the same "Print" button can produce, wherever it comes from. */
public interface Printable {
    String fileName();
    PrintableDocument toDocument();
}
