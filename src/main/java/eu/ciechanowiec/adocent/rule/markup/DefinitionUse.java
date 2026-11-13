package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Checks case and first definition links only for author-established name uses.
 *
 * @param vocabulary the effective document vocabulary
 */
record DefinitionUse(Vocabulary vocabulary) implements BuiltInCheck {

    @Override
    public RuleId id() {
        return MarkupReading.rule("DefinitionUse");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Document document = parsed.document();
        DefinitionInventory inventory = new DefinitionInventory(parsed, this.vocabulary());
        ReferenceTargets targets = new ReferenceTargets(parsed);
        List<DefinitionTerm> written = inventory.terms();
        List<DefinitionTerm> terms = written.stream().anyMatch(DefinitionTerm::sentenceInitial)
            ? settled(written, inventory.passages(), new DefinitionMentions(written, targets, document.language()))
            : written;
        DefinitionMentions mentions = new DefinitionMentions(terms, targets, document.language());
        return inventory.passages().stream().flatMap(passage -> findings(passage, mentions, targets)).toList();
    }

    private static Stream<Finding> findings(
        DefinitionPassage passage, DefinitionMentions mentions, ReferenceTargets targets
    ) {
        Set<String> used = new HashSet<>();
        return mentions.in(passage).stream().flatMap(
            mention -> {
                boolean first = used.add(mention.term().identifier()) && !mentions.linkedBefore(passage, mention);
                return checked(passage, mention, targets, first);
            }
        );
    }

    private static Stream<Finding> checked(
        DefinitionPassage passage, DefinitionMention mention, ReferenceTargets targets, boolean first
    ) {
        boolean requiredFirst = first && !passage.equals(mention.term().passage());
        boolean required = mention.reference().isPresent() || requiredFirst;
        Optional<String> link = required ? link(mention, targets) : Optional.empty();
        Optional<String> casing = mention.cased(passage) ? Optional.empty()
            : Optional.of("Use the defined capitalization '%s'".formatted(mention.term().name()));
        return Stream.of(link, casing).flatMap(Optional::stream)
            .map(message -> new Finding(passage.span(mention.start()), message, Optional.empty()));
    }

    private static Optional<String> link(DefinitionMention mention, ReferenceTargets targets) {
        boolean correct = mention.reference().flatMap(targets::resolve)
            .filter(ReferenceTarget::local).filter(target -> target.identifier().equals(mention.term().identifier()))
            .isPresent();
        String message = mention.reference().isPresent()
            ? "Explicit name '%s' must target its definition xref:#%s"
            : "First explicit use of defined term '%s' in this paragraph needs xref:#%s with that definition's name";
        return correct ? Optional.empty()
            : Optional.of(message.formatted(mention.term().name(), mention.term().identifier()));
    }

    /*
     * A definition opening its sentence leaves the case of its first letter to the uses of its name
     * inside sentences, where no position dictates the case.
     */
    private static List<DefinitionTerm> settled(
        List<DefinitionTerm> written, List<DefinitionPassage> passages, DefinitionMentions mentions
    ) {
        List<DefinitionMention> inside = passages.stream().flatMap(
            passage -> mentions.in(passage).stream().filter(mention -> !passage.initial(mention.start()))
        ).toList();
        return written.stream().map(
            term -> term.settled(
                inside.stream().filter(mention -> mention.term().equals(term)).map(DefinitionMention::name).toList()
            )
        ).toList();
    }
}
