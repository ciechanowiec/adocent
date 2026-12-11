package eu.ciechanowiec.adocent.rule.markup.anchor;

import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.MarkupMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupReading;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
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
        Linking linking = new Linking(targets, document.language());
        return inventory.passages().stream().flatMap(passage -> findings(passage, mentions, linking)).toList();
    }

    private static Stream<Finding> findings(DefinitionPassage passage, DefinitionMentions mentions, Linking linking) {
        Set<String> used = new HashSet<>();
        return mentions.in(passage).stream().flatMap(
            mention -> {
                boolean first = used.add(mention.term().identifier()) && !mentions.linkedBefore(passage, mention);
                return checked(passage, mention, linking, first);
            }
        );
    }

    private static Stream<Finding> checked(
        DefinitionPassage passage, DefinitionMention mention, Linking linking, boolean first
    ) {
        boolean requiredFirst = first && !passage.equals(mention.term().passage());
        boolean required = mention.reference().isPresent() || requiredFirst;
        Optional<String> link = required ? linking.missing(mention) : Optional.empty();
        Optional<String> casing = mention.cased(passage) ? Optional.empty() : Optional.of(
            WordingCatalog.carried().formatted(MarkupMessage.DEFINITION_CASE, linking.language(), mention.term().name())
        );
        return Stream.of(link, casing).flatMap(Optional::stream)
            .map(message -> new Finding(passage.span(mention.start()), message, Optional.empty()));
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

    /**
     * The links a defined name needs, and the language that names them.
     *
     * @param targets  the existing local target resolver
     * @param language the language of the checked text
     */
    private record Linking(ReferenceTargets targets, Language language) {

        private Optional<String> missing(DefinitionMention mention) {
            String identifier = mention.term().identifier();
            boolean correct = mention.reference().flatMap(this.targets()::resolve)
                .filter(ReferenceTarget::local).filter(target -> target.identifier().equals(identifier))
                .isPresent();
            MarkupMessage message = mention.reference().isPresent() ? MarkupMessage.DEFINITION_TARGET
                : MarkupMessage.DEFINITION_FIRST_USE;
            return correct ? Optional.empty() : Optional.of(
                WordingCatalog.carried().formatted(message, this.language(), mention.term().name(), identifier)
            );
        }
    }
}
