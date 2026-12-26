package eu.ciechanowiec.adocent.rule.markup.anchor;

import eu.ciechanowiec.adocent.document.inline.CrossReference;
import eu.ciechanowiec.adocent.facts.Anchor;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.facts.parse.ParsedHeading;
import eu.ciechanowiec.adocent.facts.parse.ReferenceDocument;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/**
 * The two independently established targets of a declaration about applying the writing guideline.
 *
 * @param parsed  the current input with its assessed local reference documents
 * @param targets the existing resolver and current-input facts
 */
record EditingTargets(ParsedDocument parsed, ReferenceTargets targets) {

    private static final Path GUIDE = Path.of("README-guideline-writing.adoc");

    EditingTargets(ParsedDocument parsed) {
        this(parsed, new ReferenceTargets(parsed));
    }

    /**
     * Requires a unique explicit section belonging to the actual input.
     *
     * @param reference the section being edited
     * @return whether its native heading owns the sole explicit declaration
     */
    boolean current(CrossReference reference) {
        return this.targets().resolve(reference).filter(ReferenceTarget::local)
            .flatMap(target -> unique(this.targets().current(), target.identifier()))
            .filter(heading -> ReferenceWords.plain(heading.rendered()).equals(ReferenceWords.plain(reference.text())))
            .filter(heading -> heading.position() > 1)
            .filter(
                heading -> this.document().source().at(heading.position() - 1).text()
                    .equals("[[%s]]".formatted(heading.identifier().orElseThrow()))
            ).isPresent();
    }

    /**
     * Requires the actual controlled guide, independently of the words shown by its reference.
     *
     * <p>The controlled guide has no includes. Its physical anchor line and native heading position
     * therefore share one coordinate space. This assumption is not made for arbitrary foreign files.
     *
     * @param reference the guideline being applied
     * @return whether a unique explicit guide section owns its anchor
     */
    boolean guideline(CrossReference reference) {
        List<ReferenceDocument> guides = this.parsed().facts().structure().references().documents().stream()
            .filter(target -> target.input().equals(GUIDE)).toList();
        return guides.size() == 1 && this.guidePath(reference)
            && this.targets().resolve(reference).filter(target -> !target.local())
                .flatMap(target -> unique(guides.getFirst(), target.identifier()))
                .filter(heading -> attached(guides.getFirst(), heading)).isPresent();
    }

    private boolean guidePath(CrossReference reference) {
        String[] parts = reference.target().split("#", -1);
        return parts.length == 2
            && this.document().input().resolveSibling(parts[0]).normalize().equals(GUIDE);
    }

    private static Optional<ParsedHeading> unique(ReferenceDocument target, String identifier) {
        List<ParsedHeading> headings = target.headings().stream()
            .filter(heading -> heading.identifier().filter(identifier::equals).isPresent()).toList();
        long anchors = target.anchors().stream().filter(anchor -> anchor.id().equals(identifier)).count();
        return headings.size() == 1 && anchors == 1 ? Optional.of(headings.getFirst()) : Optional.empty();
    }

    private static boolean attached(ReferenceDocument guide, ParsedHeading heading) {
        Anchor anchor = guide.anchors().stream()
            .filter(value -> heading.identifier().filter(value.id()::equals).isPresent()).findFirst().orElseThrow();
        return anchor.span().path().equals(GUIDE) && anchor.span().startLine() + 1 == heading.position();
    }

    private Document document() {
        return this.parsed().document();
    }
}
