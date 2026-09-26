package eu.ciechanowiec.adocent.rule.citation;

import eu.ciechanowiec.adocent.document.CitedItem;
import eu.ciechanowiec.adocent.facts.BibliographyEntry;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Rejects a citation and a listed source that do not answer each other.
 *
 * <p>The source list is closed in both directions. A citation that resolves to no entry leaves its
 * claim attributed to nothing, and an entry no citation points at is a source the document does not
 * rest on and therefore does not list. Both halves are one rule, because both are the same defect
 * read from its two ends: the list and the text have drifted apart.
 */
record ClosedSourceList() implements BuiltInCheck {

    /*
     * The two angle brackets that open a reference and the two that close it, which the reference
     * itself does not carry but the written item does.
     */
    private static final int MARKS = 4;

    @Override
    public RuleId id() {
        return CitationReading.rule("ClosedSourceList");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Document document = parsed.document();
        List<BibliographyEntry> listed = document.markup().bibliography();
        Set<String> anchors = listed.stream()
            .map(entry -> entry.anchor().id())
            .collect(Collectors.toUnmodifiableSet());
        Set<String> cited = cited(parsed);
        return Stream.concat(
            unresolved(parsed, anchors),
            listed.stream().filter(entry -> !cited.contains(entry.anchor().id())).map(ClosedSourceList::unused)
        )
            .toList();
    }

    private static Set<String> cited(ParsedDocument parsed) {
        return new CitationReading(parsed)
            .citations()
            .stream()
            .flatMap(footnote -> footnote.items().stream())
            .flatMap(item -> item.reference().stream())
            .collect(Collectors.toUnmodifiableSet());
    }

    private static Stream<Finding> unresolved(ParsedDocument parsed, Set<String> anchors) {
        return new CitationReading(parsed)
            .citations()
            .stream()
            .flatMap(
                footnote -> footnote.items()
                    .stream()
                    .filter(item -> item.reference().filter(anchors::contains).isEmpty())
                    .flatMap(item -> item.reference().stream().map(reference -> missing(footnote, item, reference)))
            );
    }

    private static Finding missing(CitedFootnote footnote, CitedItem item, String reference) {
        return footnote.found(
            "The citation points at \"%s\", which is no entry of the bibliography".formatted(reference),
            item.offset(),
            reference.length() + MARKS
        );
    }

    private static Finding unused(BibliographyEntry entry) {
        return Finding.at(
            entry,
            "The listed source \"%s\" is cited by no claim, so the document does not rest on it"
                .formatted(entry.anchor().id())
        );
    }
}
