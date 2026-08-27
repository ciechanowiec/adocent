package eu.ciechanowiec.adocent.rule.citation;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Rejects a citation footnote written outside the reference, locator, and quote form.
 *
 * <p>One item of a citation carries one source: the reference, the locator after a comma, and the
 * quote after a colon, with several items separated by a semicolon and a space. The form is what
 * lets a citation be resolved against the bibliography and checked against the archived source, so
 * an item outside it leaves its claim unverifiable however carefully the claim was written.
 *
 * <p>A footnote is reported at its first malformed item only. The items of one footnote are one
 * citation, and an author who wrote the separators the wrong way wrote them the wrong way once.
 */
record FootnoteFormat() implements BuiltInCheck {

    private static final String MESSAGE
        = "The source item is not written as \"<<id>>, LOCATOR: quote\", with the items separated by "
            + "\"; \" and a \"]\" inside a quote escaped as \"\\]\"";

    @Override
    public RuleId id() {
        return CitationReading.rule("FootnoteFormat");
    }

    @Override
    public List<Finding> findings(Document document) {
        Collection<String> defined = new HashSet<>();
        return new CitationReading(document)
            .citations()
            .stream()
            .filter(footnote -> !footnote.reuse())
            .flatMap(footnote -> Stream.concat(declared(footnote, defined), malformed(footnote).stream()))
            .toList();
    }

    /*
     * A citation footnote defines the number every later reuse of it renders under, so an identifier
     * written twice defines one number twice and the reuse cites whichever came first.
     */
    private static Stream<Finding> declared(CitedFootnote footnote, Collection<String> defined) {
        return Stream.of(footnote.identifier())
            .filter(identifier -> !identifier.isBlank())
            .filter(identifier -> !defined.add(identifier))
            .map(
                identifier -> footnote.found(
                    ("The citation footnote \"%s\" is defined a second time, where a later citation of it "
                        + "is written \"footnote:%s[]\" with empty brackets").formatted(identifier, identifier)
                )
            );
    }

    /*
     * The locator alone carries a source whose support is visual, so an item written without a quote
     * is a form of its own rather than a malformed one, and the delimiter rule reads the quotes.
     */
    private static Optional<Finding> malformed(CitedFootnote footnote) {
        return footnote.items()
            .stream()
            .filter(item -> !item.formed())
            .findFirst()
            .map(item -> footnote.found(MESSAGE, item.offset(), item.written().length()));
    }
}
