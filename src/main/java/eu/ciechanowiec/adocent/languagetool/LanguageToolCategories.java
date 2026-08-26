package eu.ciechanowiec.adocent.languagetool;

import java.util.Set;

/**
 * The LanguageTool categories adocent exposes rules from.
 *
 * <p>LanguageTool files its rules under more categories than these, and the extra ones are left out
 * rather than merely unnamed. The configuration schema states the category switches as a closed
 * list of exactly these eleven, so a rule filed outside them could be switched off by its own
 * identifier and by nothing else, which is not a category the reader of a configuration file has
 * any way to reach. Exposing only what the schema can switch keeps the two statements of the same
 * set from disagreeing.
 */
public record LanguageToolCategories() {

    private static final Set<String> NAMES = Set.of(
        "TYPOS",
        "GRAMMAR",
        "CASING",
        "PUNCTUATION",
        "TYPOGRAPHY",
        "CONFUSED_WORDS",
        "COLLOCATIONS",
        "STYLE",
        "REDUNDANCY",
        "SEMANTICS",
        "MISC"
    );

    /**
     * Gives every category adocent exposes rules from.
     *
     * @return the eleven category names, as LanguageTool spells them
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
