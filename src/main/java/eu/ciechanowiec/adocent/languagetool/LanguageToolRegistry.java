package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.facts.Language;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.experimental.UtilityClass;

/**
 * Every LanguageTool rule this release exposes, taken across both languages at once.
 *
 * <p>The catalog of a language answers what that language declares, which is the question a
 * configuration entry and a running check ask. The effective registry asks a different one: which
 * rules exist at all. An identifier declared by both languages is one rule there, and this is where
 * the two catalogs are joined into that answer.
 */
@UtilityClass
public final class LanguageToolRegistry {

    /**
     * Gives every exposed rule, each identifier once, with the languages that declare it.
     *
     * @return the entries of the registry, in the order the languages declare them
     */
    public static List<LanguageToolEntry> entries() {
        return List.copyOf(
            Arrays.stream(Language.values())
                .flatMap(LanguageToolRegistry::declared)
                .collect(
                    Collectors.toMap(
                        entry -> entry.rule().upstreamId(),
                        Function.identity(),
                        LanguageToolEntry::joined,
                        LinkedHashMap::new
                    )
                ).values()
        );
    }

    private static Stream<LanguageToolEntry> declared(Language language) {
        return new LanguageToolCatalog(language).rules().stream()
            .map(rule -> new LanguageToolEntry(rule, Set.of(language)));
    }
}
