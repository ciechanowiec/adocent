package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.host.resource.CarriedJson;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.experimental.UtilityClass;
import tools.jackson.databind.JsonNode;

/**
 * The LanguageTool categories adocent exposes rules from.
 *
 * <p>These are every category the embedded LanguageTool release files a rule under, so that every
 * rule the release ships reaches a document. The shared policy supplies the category names, and conformance checks hold
 * them to the configuration
 * schema, which offers one switch per category. A category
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
@UtilityClass
public final class LanguageToolCategories {

    private static final Set<String> NAMES = new CarriedJson("languagetool-policy").parsed()
        .get("categories").valueStream().map(JsonNode::asString).collect(Collectors.toUnmodifiableSet());

    /**
     * Gives every category adocent exposes rules from.
     *
     * @return the category names, as LanguageTool spells them
     */
    public static Set<String> names() {
        return Set.copyOf(NAMES);
    }

    /**
     * Says whether a category is one adocent exposes rules from.
     *
     * @param category the category name as LanguageTool spells it
     * @return whether rules of that category reach a run
     */
    public static boolean holds(String category) {
        return NAMES.contains(category);
    }
}
