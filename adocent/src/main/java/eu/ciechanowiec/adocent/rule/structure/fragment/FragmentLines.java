package eu.ciechanowiec.adocent.rule.structure.fragment;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import java.util.List;

/**
 * One required document fragment read as the lines it is written as.
 *
 * <p>A fragment is configured as one text, and a rule matches it line for line, so the split is made
 * here once. Trailing whitespace is removed from every line, because it is removed from the lines of
 * the document the fragment is matched against, and a match must compare like with like.
 *
 * @param configuration the effective configuration of the run, which carries the fragments
 */
record FragmentLines(EffectiveConfiguration configuration) {

    /**
     * Gives one configured fragment as its lines.
     *
     * @param key the name the configuration carries the fragment under
     * @return the lines of the fragment, or no lines when the configuration blanks it out
     */
    List<String> of(String key) {
        return this.configuration()
            .fragment(key)
            .filter(text -> !text.isBlank())
            .map(text -> text.lines().map(String::stripTrailing).toList())
            .orElseGet(List::of);
    }
}
