package eu.ciechanowiec.adocent.rule.structure.list;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.StructureProseMessage;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;

/**
 * The wording of the findings on a genuine list, in the language of the checked text.
 *
 * @param language the language of the checked text
 */
record GenuineListMessages(Language language) {

    /**
     * Words the one finding on the introduction of a list whose items are sentences.
     *
     * @param completes whether the items complete the sentence of the introduction
     * @return the message, which asks for fragments when the items complete the introduction
     */
    String introduction(boolean completes) {
        return this.text(
            completes ? StructureProseMessage.COMPLETE_INTRODUCTION : StructureProseMessage.END_INTRODUCTION
        );
    }

    /**
     * Words the issue of a fragment list that no colon-ended sentence or phrase introduces.
     *
     * @return the issue
     */
    String colonIntroduction() {
        return this.text(StructureProseMessage.COLON_INTRODUCTION);
    }

    /**
     * Words the issue of an item that explains rather than names.
     *
     * @return the issue
     */
    String explanation() {
        return this.text(StructureProseMessage.EXPLANATION);
    }

    /**
     * Words the issue of a fragment that lacks the punctuation its place in the list asks for.
     *
     * @param closing whether the fragment closes the list together with every fragment list around it
     * @return the issue
     */
    String fragment(boolean closing) {
        return this.text(closing ? StructureProseMessage.FINAL_FRAGMENT : StructureProseMessage.NONFINAL_FRAGMENT);
    }

    /**
     * Words the issue of an item opening with a common word written with a capital.
     *
     * @param word the opening word
     * @return the issue
     */
    String lowercaseOpening(String word) {
        return WordingCatalog.carried().formatted(StructureProseMessage.LOWERCASE_OPENING, this.language(), word);
    }

    /**
     * Words the one finding on an item from its issues.
     *
     * @param issues the issues of the item, at least one
     * @return the message naming every issue
     */
    String item(List<String> issues) {
        return WordingCatalog.carried()
            .formatted(StructureProseMessage.GENUINE_LIST, this.language(), String.join("; ", issues));
    }

    private String text(StructureProseMessage message) {
        return WordingCatalog.carried().text(message, this.language());
    }
}
