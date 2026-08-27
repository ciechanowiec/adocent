package eu.ciechanowiec.adocent.convert;

import eu.ciechanowiec.adocent.api.BibliographyEntry;
import eu.ciechanowiec.adocent.api.SourceLine;
import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Every reference a citation line makes, rewritten to carry the label it renders as.
 *
 * <p>A bare reference reads as whatever the backend resolves the anchor to, and the DocBook route to
 * DOCX resolves it to the anchor identifier rather than to the reference label the bibliography entry
 * declares. Writing the label into the reference itself leaves no backend anything to resolve, so the
 * DOCX output reads the labels the document was written to read.
 *
 * <p>Only a line carrying a citation footnote is rewritten, which is where the apparatus of the
 * document points at its bibliography. A reference written in ordinary prose keeps the reference text
 * the document gave it.
 *
 * @param labels the label each bibliography entry renders as, keyed by the anchor it declares
 * @param lines  the lines carrying a citation footnote, which are the lines to rewrite
 */
record LabelledReferences(Map<String, String> labels, Set<SourceLine> lines) {

    private static final String OPENING = "<<";

    private static final String CLOSING = ">>";

    private static final String SEPARATOR = ",";

    /**
     * Copies the labels and the lines so that the rewriting stays the rewriting it was built as.
     */
    LabelledReferences {
        labels = Map.copyOf(labels);
        lines = Set.copyOf(lines);
    }

    @Override
    public Map<String, String> labels() {
        return Map.copyOf(this.labels);
    }

    @Override
    public Set<SourceLine> lines() {
        return Set.copyOf(this.lines);
    }

    /**
     * Works out the rewriting one bibliography asks for.
     *
     * @param bibliography the entries of the document, each declaring an anchor and a label
     * @param cited        the lines carrying a citation footnote
     * @return the rewriting of every reference those lines make
     */
    static LabelledReferences of(Collection<BibliographyEntry> bibliography, Set<SourceLine> cited) {
        return new LabelledReferences(
            bibliography.stream()
                .collect(
                    Collectors.toUnmodifiableMap(
                        entry -> entry.anchor().id(), LabelledReferences::label, (_, later) -> later
                    )
                ),
            cited
        );
    }

    /**
     * Gives one line as the conversion is to read it.
     *
     * @param line    the line as the document writes it
     * @param written the text of that line as far as it has been rewritten
     * @return the text with every reference labelled where the line carries a citation, as given otherwise
     */
    String in(SourceLine line, String written) {
        if (!this.lines().contains(line)) {
            return written;
        }
        String labelled = written;
        for (Map.Entry<String, String> entry : this.labels().entrySet()) {
            labelled = labelled.replace(
                OPENING + entry.getKey() + CLOSING,
                OPENING + entry.getKey() + SEPARATOR + entry.getValue() + CLOSING
            );
        }
        return labelled;
    }

    /*
     * An entry that declares no label renders as its own anchor identifier, so that is the label such
     * an entry is written into a reference with.
     */
    private static String label(BibliographyEntry entry) {
        return entry.label().isEmpty() ? entry.anchor().id() : entry.label();
    }
}
