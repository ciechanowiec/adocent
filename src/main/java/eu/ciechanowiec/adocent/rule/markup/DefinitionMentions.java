package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.document.CrossReference;
import eu.ciechanowiec.adocent.facts.Language;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Target-bound canonical names and uses whose naming role the author expressly states.
 *
 * @param terms    recognized local definitions
 * @param targets  the existing local target resolver
 * @param language the language of explicit naming phrases
 */
record DefinitionMentions(List<DefinitionTerm> terms, ReferenceTargets targets, Language language) {

    private static final String BOUNDARY = "(?![\\p{L}\\p{M}\\p{N}_])";

    DefinitionMentions {
        terms = List.copyOf(terms);
    }

    List<DefinitionMention> in(DefinitionPassage passage) {
        Stream<DefinitionMention> linked = passage.paragraph().references().stream()
            .filter(reference -> passage.live(reference.start(), reference.end()))
            .flatMap(reference -> this.linked(passage, reference).stream());
        Stream<DefinitionMention> bare = this.terms().stream().filter(term -> this.named(term.name()).isPresent())
            .flatMap(term -> this.bare(passage, term));
        return Stream.concat(linked, bare).sorted(Comparator.comparingInt(DefinitionMention::start)).toList();
    }

    boolean linkedBefore(DefinitionPassage passage, DefinitionMention mention) {
        return passage.paragraph().references().stream().filter(reference -> reference.start() < mention.start())
            .filter(reference -> passage.live(reference.start(), reference.end()))
            .flatMap(reference -> this.targets().resolve(reference).stream()).filter(ReferenceTarget::local)
            .anyMatch(target -> target.identifier().equals(mention.term().identifier()));
    }

    private Optional<DefinitionMention> linked(DefinitionPassage passage, CrossReference reference) {
        String name = reference.supplied().map(ReferenceWords::plain).orElse("");
        boolean local = reference.local() || this.targets().resolve(reference).filter(ReferenceTarget::local)
            .isPresent();
        if (!local) {
            return Optional.empty();
        }
        Pattern explicit = Pattern.compile(this.prefix() + "$", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
        Optional<DefinitionTerm> named = explicit.matcher(passage.raw().substring(0, reference.start())).find()
            ? this.named(name) : Optional.empty();
        Optional<DefinitionTerm> bound = this.targets().resolve(reference).filter(ReferenceTarget::local)
            .flatMap(
                target -> this.terms().stream().filter(term -> term.identifier().equals(target.identifier()))
                    .findFirst()
            )
            .filter(term -> term.name().equalsIgnoreCase(name));
        return named.or(() -> bound).map(
            term -> new DefinitionMention(term, name, Optional.of(reference), reference.start())
        );
    }

    private Stream<DefinitionMention> bare(DefinitionPassage passage, DefinitionTerm term) {
        String name = Stream.of(term.name().split("\\s+")).map(Pattern::quote).collect(Collectors.joining("\\s+"));
        Pattern explicit = Pattern.compile(
            this.prefix() + "_?(" + name + ")_?" + BOUNDARY, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
        );
        return explicit.matcher(passage.raw()).results()
            .filter(match -> passage.live(match.start(), match.end()))
            .filter(
                match -> passage.paragraph().references().stream().noneMatch(
                    reference -> reference.start() <= match.start() && match.start() < reference.end()
                )
            )
            .map(
                match -> new DefinitionMention(
                    term, ReferenceWords.plain(match.group(1)), Optional.empty(), match.start(1)
                )
            );
    }

    private String prefix() {
        return this.language() == Language.ENGLISH ? "(?<![\\p{L}\\p{M}\\p{N}_])the\\s+defined\\s+term\\s+"
            : "(?<![\\p{L}\\p{M}\\p{N}_])zdefiniowany\\s+termin\\s+";
    }

    private Optional<DefinitionTerm> named(String name) {
        List<DefinitionTerm> matching = this.terms().stream().filter(term -> term.name().equalsIgnoreCase(name))
            .toList();
        return matching.size() == 1 ? Optional.of(matching.getFirst()) : Optional.empty();
    }
}
