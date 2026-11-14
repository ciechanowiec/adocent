package eu.ciechanowiec.adocent.rule.terminology;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.notation.EstablishedAct;
import eu.ciechanowiec.adocent.notation.PolishLegalNotation;
import eu.ciechanowiec.adocent.rule.wording.WordingCorpus;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.Collection;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The acronyms a document writes without an expansion, by the language it is written in and the
 * terms its project accepts.
 *
 * <p>An acronym better known than its expansion is never expanded. In a Polish document the
 * acronyms of the tax and register identifiers are such acronyms too, written only in capitals, and
 * an established act name such as {@code RODO} is introduced after the act's full title, which
 * {@code Polish.ActAbbreviation} checks instead of the letters.
 *
 * @param language    the language of the checked text
 * @param established the established act names the language introduces after the act's title
 * @param capitals    the acronyms written only in capitals
 * @param unexpanded  the acronyms that are never expanded
 * @param familiar    every acronym a use needs no expansion of
 */
record AcronymLexicon(
    Language language, Set<String> established, Set<String> capitals, Set<String> unexpanded, Set<String> familiar
) {

    private static final String FAMILIAR = "terminology/acronyms";

    private static final String CAPITALS = "terminology/acronyms-pl";

    /**
     * Copies the sets so that the lexicon stays the one it was read as.
     */
    AcronymLexicon {
        established = Set.copyOf(established);
        capitals = Set.copyOf(capitals);
        unexpanded = Set.copyOf(unexpanded);
        familiar = Set.copyOf(familiar);
    }

    /**
     * Reads the lexicon of a document.
     *
     * @param language   the language of the checked text
     * @param vocabulary the project-declared familiar terms
     * @return the lexicon of that language and project
     */
    static AcronymLexicon of(Language language, Vocabulary vocabulary) {
        Set<String> established = established(language);
        Set<String> capitals = capitals(language);
        Set<String> unexpanded = Stream.concat(new WordingCorpus(FAMILIAR).entries().stream(), capitals.stream())
            .collect(Collectors.toUnmodifiableSet());
        Set<String> familiar = Stream.of(unexpanded, vocabulary.accepted(), established)
            .flatMap(Collection::stream).collect(Collectors.toUnmodifiableSet());
        return new AcronymLexicon(language, established, capitals, unexpanded, familiar);
    }

    /**
     * Tells whether an expanded acronym is one whose expansion the acronym rules read.
     *
     * @param term the expanded acronym
     * @return whether the acronym is not an established act name
     */
    boolean expandable(String term) {
        return !this.established().contains(term);
    }

    /**
     * Tells whether a use of an acronym needs an expansion before it.
     *
     * @param use the acronym as written, possibly with a plural ending
     * @return whether neither the acronym nor its singular is familiar
     */
    boolean unfamiliar(MatchResult use) {
        return !this.familiar().contains(use.group().replaceFirst("s$", "")) && !this.familiar().contains(use.group());
    }

    /*
     * In a Polish document an established act name such as RODO is introduced after the act's full
     * title, and Polish.ActAbbreviation checks that introduction instead of the letters.
     */
    private static Set<String> established(Language language) {
        return language == Language.POLISH ? PolishLegalNotation.establishedActs().stream()
            .filter(EstablishedAct::introduced).map(EstablishedAct::name).collect(Collectors.toUnmodifiableSet())
            : Set.of();
    }

    /*
     * In a Polish document, the acronyms of the Polish tax and register identifiers, such as NIP, are
     * better known than their expansions and have one spelling, in capitals.
     */
    private static Set<String> capitals(Language language) {
        return language == Language.POLISH ? Set.copyOf(new WordingCorpus(CAPITALS).entries()) : Set.of();
    }
}
