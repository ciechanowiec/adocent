package eu.ciechanowiec.adocent.rule.source.locator;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.CommonMessage;
import eu.ciechanowiec.adocent.facts.term.DocumentTerm;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;

/**
 * What a finding about a source says, kept until the language it is said in is known.
 *
 * <p>The sources of a document are read and searched once, ahead of the rules that report on them, so
 * what a locator gets wrong is settled before a rule reads the language of the text it checks. The
 * wording waits for that language rather than the search asking for it.
 */
@FunctionalInterface
public interface Worded {

    /**
     * Words the finding in one language.
     *
     * @param language the language of the checked text
     * @return the wording in that language
     */
    String in(Language language);

    /**
     * Words a catalogued message, filling in its values, each of them worded in the same language
     * when it waits for a language too.
     *
     * @param message   the identity of the message
     * @param arguments the values the message names
     * @return the waiting wording
     */
    static Worded of(DocumentTerm message, Object... arguments) {
        List<Object> held = List.of(arguments);
        return language -> WordingCatalog.carried().formatted(
            message, language, held.stream().map(argument -> filled(argument, language)).toArray()
        );
    }

    /**
     * Keeps text that reads the same in every language, such as a name or an address.
     *
     * @param text the text
     * @return the waiting wording, which ignores the language
     */
    static Worded fixed(String text) {
        return _ -> text;
    }

    /**
     * Names places one after another, the last two joined by the word for "and" of the language.
     *
     * @param described the places, at least one
     * @return the waiting wording of the list
     */
    static Worded listed(List<? extends Worded> described) {
        List<Worded> held = List.copyOf(described);
        return language -> {
            List<String> said = held.stream().map(place -> place.in(language)).toList();
            String and = " %s ".formatted(WordingCatalog.carried().text(CommonMessage.AND, language));
            return said.size() == 1 ? said.getFirst()
                : String.join(", ", said.subList(0, said.size() - 1)) + and + said.getLast();
        };
    }

    private static Object filled(Object argument, Language language) {
        return argument instanceof Worded worded ? worded.in(language) : argument;
    }
}
