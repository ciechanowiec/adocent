package eu.ciechanowiec.adocent.rule.markup.anchor;

import eu.ciechanowiec.adocent.document.inline.CrossReference;
import eu.ciechanowiec.adocent.facts.Anchor;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.MarkupMessage;
import eu.ciechanowiec.adocent.facts.parse.ListGroup;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Keeps explicit directional links inside one native paragraph or same-parent sibling group.
 */
record ReferenceLocality() implements BuiltInCheck {

    private static final Pattern DIRECTION = Pattern.compile(
        "(?iu)(?:(?:the )?(?:section|paragraph|table|figure|item|definition) )?(?:above|below|powyżej|poniżej)"
    );

    @Override
    public RuleId id() {
        return MarkupReading.rule("ReferenceLocality");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Document document = parsed.document();
        ReferenceParagraphs contexts = new ReferenceParagraphs(parsed);
        ReferenceTargets targets = new ReferenceTargets(parsed);
        List<ReferenceParagraph> paragraphs = contexts.all();
        return paragraphs.stream().flatMap(
            paragraph -> paragraph.references().stream()

                .filter(
                    reference -> targets.resolve(reference)
                        .filter(target -> directional(reference, target))
                        .filter(target -> !local(document, contexts, paragraph, target)).isPresent()
                ).map(reference -> finding(paragraph, reference, document.language()))
        ).toList();
    }

    private static boolean directional(CrossReference reference, ReferenceTarget target) {
        String text = reference.supplied().map(ReferenceWords::plain).orElse("");
        boolean named = target.identifier().equalsIgnoreCase(text)
            || target.heading().filter(heading -> ReferenceWords.plain(heading.rendered()).equalsIgnoreCase(text))
                .isPresent()
            || target.label().filter(label -> ReferenceWords.plain(label).equalsIgnoreCase(text)).isPresent();
        return !named && DIRECTION.matcher(text).matches();
    }

    private static boolean local(
        Document document, ReferenceParagraphs contexts, ReferenceParagraph paragraph, ReferenceTarget target
    ) {
        boolean same = document.markup().anchors().stream().filter(anchor -> anchor.id().equals(target.identifier()))
            .anyMatch(anchor -> paragraph.contains(anchor.span()) || sameList(contexts, paragraph, anchor));
        return target.local() && same;
    }

    private static boolean sameList(ReferenceParagraphs contexts, ReferenceParagraph paragraph, Anchor anchor) {
        Optional<ListGroup> origin = contexts.group(paragraph);
        return origin.isPresent() && contexts.all().stream().filter(context -> context.contains(anchor.span()))
            .anyMatch(context -> contexts.group(context).equals(origin));
    }

    private static Finding finding(ReferenceParagraph paragraph, CrossReference reference, Language language) {
        return new Finding(
            paragraph.span(reference),
            WordingCatalog.carried().formatted(MarkupMessage.DIRECTIONAL, language, reference.identifier()),
            Optional.empty()
        );
    }
}
