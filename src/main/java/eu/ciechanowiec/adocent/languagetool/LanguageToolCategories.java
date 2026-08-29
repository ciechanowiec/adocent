package eu.ciechanowiec.adocent.languagetool;

import java.util.Set;

/**
 * The LanguageTool categories adocent exposes rules from.
 *
 * <p>These are every category the embedded LanguageTool release files a rule under, so that every
 * rule the release ships reaches a document. The set is stated here and again in the configuration
 * schema, which offers one switch per category, and the two statements have to agree. A category
 * the schema cannot switch would hold rules that could be switched off by their own identifiers and
 * by nothing else, which is not a switch the reader of a configuration file has any way to reach.
 *
 * <p>LanguageTool files the rules of each language under that language's own category names rather
 * than under one set the languages share, so this set is the union of two. English keeps its grammar
 * under {@code GRAMMAR} and Polish keeps its under {@code SYNTAX}. English keeps its spelling rules
 * under {@code TYPOS} and Polish keeps its under {@code SPELLING}. A category that names no rule of
 * one of the languages is nothing this set has to answer for, because the configuration refuses an
 * entry that can never affect a document of the language it is written under.
 */
public record LanguageToolCategories() {

    private static final Set<String> NAMES = Set.of(
        "AMERICAN_ENGLISH_STYLE",
        "BRITISH_ENGLISH",
        "CASING",
        "COLLOCATIONS",
        "COMPOUNDING",
        "CONFUSED_WORDS",
        "CREATIVE_WRITING",
        "GENDER",
        "GRAMMAR",
        "MISC",
        "MULTITOKEN_SPELLING",
        "NONSTANDARD_PHRASES",
        "NUMBERS",
        "PHONETICS",
        "PLAIN_ENGLISH",
        "PRAWDOPODOBNE_LITEROWKI",
        "PROPER_NOUNS",
        "PUNCTUATION",
        "REDUNDANCY",
        "REPETITIONS_STYLE",
        "SEMANTICS",
        "SPELLING",
        "STYLE",
        "SYNTAX",
        "TEXT_ANALYSIS",
        "TON_ACADEMIC",
        "TYPOGRAPHY",
        "TYPOS",
        "WIKIPEDIA",
        "WORD_ORDER"
    );

    /**
     * Gives every category adocent exposes rules from.
     *
     * @return the category names, as LanguageTool spells them
     */
    public Set<String> names() {
        return NAMES;
    }

    /**
     * Says whether a category is one adocent exposes rules from.
     *
     * @param category the category name as LanguageTool spells it
     * @return whether rules of that category reach a run
     */
    public boolean holds(String category) {
        return NAMES.contains(category);
    }
}
