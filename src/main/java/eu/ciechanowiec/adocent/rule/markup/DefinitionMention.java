package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.document.CrossReference;
import java.util.Optional;

/**
 * One author-established definition-name use, with its original paragraph offset.
 *
 * @param term      the definition establishing the name
 * @param name      the actual displayed or explicitly named wording
 * @param reference the supplied link, absent for an explicitly named bare occurrence
 * @param start     the opening source offset
 */
record DefinitionMention(DefinitionTerm term, String name, Optional<CrossReference> reference, int start) {

    boolean cased(DefinitionPassage passage) {
        String canonical = this.term().name();
        boolean initial = Character.isLowerCase(canonical.codePointAt(0))
            && this.name().equals(
                new String(Character.toChars(Character.toUpperCase(canonical.codePointAt(0))))
                    + canonical.substring(Character.charCount(canonical.codePointAt(0)))
            );
        boolean permittedInitial = initial && passage.initial(this.start());
        boolean permittedAmbiguity = this.term().ambiguousInitial() && this.name().equals(
            DefinedName.lowered(canonical)
        );
        return this.name().equals(canonical) || permittedInitial || permittedAmbiguity;
    }
}
