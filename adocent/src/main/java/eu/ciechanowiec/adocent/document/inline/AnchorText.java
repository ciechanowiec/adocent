package eu.ciechanowiec.adocent.document.inline;

import eu.ciechanowiec.adocent.facts.Document;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The words a cross reference showing none of its own is shown as.
 *
 * <p>A cross reference written with empty brackets shows a reader not the address it carries but the
 * words the place it names supplies. Two kinds of place supply them. A section supplies its heading,
 * and an anchor supplies the reference text it declares beside its identifier. An anchor declaring no
 * reference text supplies nothing, and neither does a bibliography entry, whose reference renders as
 * the bracketed key rather than as wording. A reference naming any of those, or naming a place written
 * in another document, is read here as a reference whose words are not to be had.
 *
 * <p>Where a section carries an anchor that declares reference text of its own, that text is what a
 * reader is shown, because an author who writes it writes it to be read in place of the heading.
 *
 * @param shown the words each identifier supplies, by identifier
 */
public record AnchorText(Map<String, String> shown) {

    /**
     * Copies the mapping so that the reading stays the reading it was built as.
     */
    public AnchorText {
        shown = Map.copyOf(shown);
    }

    /**
     * Reads the words every place of one document supplies.
     *
     * @param document the parsed document to read
     * @return the reading, ready to answer for any identifier that document declares
     */
    public static AnchorText of(Document document) {
        return new AnchorText(
            Stream.concat(named(document), declared(document))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (_, declared) -> declared))
        );
    }

    /**
     * Reads the words every place of one document supplies, with every heading read as one name.
     *
     * <p>A heading is a title rather than a phrase of the sentence that refers to it, and a grammar
     * checker reading its words there weighs them as part of that sentence: a heading that is a clause
     * reads as a clause lacking the comma before it. A reference to a section is read as one name
     * instead, which is how a reader reads a title quoted in a sentence. Reference text an anchor
     * declares is still read as the words it is.
     *
     * @param document the parsed document to read
     * @param name     the one name every heading is read as
     * @return the reading, ready to answer for any identifier that document declares
     */
    public static AnchorText of(Document document, String name) {
        return new AnchorText(
            Stream.concat(named(document).map(entry -> Map.entry(entry.getKey(), name)), declared(document))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (_, declared) -> declared))
        );
    }

    /**
     * Reads the words of no document at all.
     *
     * @return the reading a caller with no document at hand answers every identifier from
     */
    public static AnchorText none() {
        return new AnchorText(Map.of());
    }

    @Override
    public Map<String, String> shown() {
        return Map.copyOf(this.shown);
    }

    /**
     * Gives the words one identifier supplies.
     *
     * @param identifier the identifier a cross reference carries
     * @return the words a reader is shown of a reference to it, or nothing when it supplies none
     */
    public Optional<String> at(String identifier) {
        return Optional.ofNullable(this.shown().get(identifier));
    }

    /*
     * A section supplies the heading it is named by, which is what AsciiDoc shows a reference to it
     * that shows no wording of its own.
     */
    private static Stream<Map.Entry<String, String>> named(Document document) {
        return document.sections()
            .stream()
            .flatMap(
                section -> section.anchor().map(anchor -> Map.entry(anchor.id(), section.heading())).stream()
            );
    }

    /*
     * An anchor is read after the sections are, because reference text an author writes on an anchor
     * is written to be read in place of whatever the place it stands at would otherwise supply.
     */
    private static Stream<Map.Entry<String, String>> declared(Document document) {
        return document.markup()
            .anchors()
            .stream()
            .flatMap(anchor -> anchor.referenceText().map(text -> Map.entry(anchor.id(), text)).stream());
    }
}
