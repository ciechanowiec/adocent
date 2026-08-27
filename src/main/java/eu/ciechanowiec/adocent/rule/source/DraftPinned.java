package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.api.BibliographyEntry;
import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.citation.CitationReading;
import eu.ciechanowiec.adocent.rule.citation.CitedFootnote;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Rejects a claim about a settled fact that rests on a source marked as a draft.
 *
 * <p>A draft proposed what the final instrument settled, so a claim stating a settled fact on the
 * authority of a draft asserts more standing than its source has: the wording it cites may have been
 * struck before anything was agreed. The claim is not wrong to cite the draft, it is wrong to cite
 * it silently, so the rule is satisfied by a claim that says what it is resting on.
 *
 * <p>The acknowledgement is read as wording rather than matched as a phrase, so any form of it
 * counts, and the dictionary form of the words is what says whether it is there. The finding is
 * placed at the reference that reaches the draft, because that is the part of the claim to change or
 * to own.
 *
 * @param repository the project the entries are read in
 */
record DraftPinned(ProjectRepository repository) implements BuiltInCheck {

    private static final String DRAFT = "draft";

    @Override
    public RuleId id() {
        return SourceReading.rule("DraftPinned");
    }

    @Override
    public List<Finding> findings(Document document) {
        Set<String> drafts = drafted(new SourceReading(document, this.repository()));
        ClaimLemmas lemmas = new ClaimLemmas(document.language());
        return new CitationReading(document)
            .citations()
            .stream()
            .flatMap(footnote -> reported(footnote, drafts, lemmas))
            .toList();
    }

    /*
     * The claim is read only where a draft is cited at all, because reading it costs a pass of the
     * language engine and most claims cite nothing of the kind.
     */
    private static Stream<Finding> reported(
        CitedFootnote footnote, Set<String> drafts, ClaimLemmas lemmas
    ) {
        List<Finding> found = footnote.items()
            .stream()
            .flatMap(
                item -> item.reference()
                    .stream()
                    .filter(drafts::contains)
                    .map(anchor -> SourceReading.found(footnote, item, message(anchor)))
            )
            .toList();
        return found.isEmpty() || lemmas.acknowledged(footnote.claim()) ? Stream.of() : found.stream();
    }

    private static Set<String> drafted(SourceReading reading) {
        return reading.entries()
            .stream()
            .filter(DraftPinned::drafting)
            .map(entry -> entry.anchor().id())
            .collect(Collectors.toSet());
    }

    private static boolean drafting(BibliographyEntry entry) {
        return entry.status()
            .map(status -> status.strip().toLowerCase(Locale.ROOT).startsWith(DRAFT))
            .orElse(false);
    }

    private static String message(String anchor) {
        return ("The claim rests on \"%s\", whose \"Status\" marks it as a draft, without saying "
            + "that the source is a draft").formatted(anchor);
    }
}
