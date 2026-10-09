package eu.ciechanowiec.adocent.rule.structure;

import eu.ciechanowiec.adocent.document.ClauseShape;
import eu.ciechanowiec.adocent.document.CrossReference;
import eu.ciechanowiec.adocent.document.CrossReferences;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.Paragraph;
import java.util.regex.Pattern;

/**
 * Main-clause evidence at the opening of an explanation, independent of its object's notation.
 *
 * @param language the dictionary used to establish a definite finite predicate
 */
record ExplanatoryClause(Language language) {

    private static final Pattern OPENING = Pattern.compile("^[\\p{L}\\p{M}'\\s-]+");

    private static final Pattern NAME = Pattern.compile(
        "\\p{Lu}[\\p{L}\\p{M}]*(?:\\s+\\p{Lu}[\\p{L}\\p{M}]*){1,3}"
    );

    /**
     * Recognizes a simple main clause or an explicit multiword reference label as its subject.
     *
     * @param paragraph the native item header
     * @param wording   its protected author wording
     * @return whether an opening subject and finite predicate are established
     */
    boolean matches(Paragraph paragraph, ListWording wording) {
        String text = wording.of(paragraph);
        return this.opening(text) || new CrossReferences(paragraph.text()).all().stream()
            .filter(reference -> this.subject(reference, text))
            .anyMatch(reference -> this.opening(this.pronoun() + text.substring(reference.end())));
    }

    private boolean subject(CrossReference reference, String text) {
        String before = text.substring(0, reference.start()).strip();
        boolean article = this.language() == Language.ENGLISH && "The".equals(before);
        boolean initial = before.isEmpty() || article;
        return initial && reference.supplied().filter(label -> NAME.matcher(label).matches())
            .filter(label -> text.substring(reference.start(), reference.end()).strip().equals(label)).isPresent();
    }

    private String pronoun() {
        return this.language() == Language.ENGLISH ? "It " : "On ";
    }

    private boolean opening(String text) {
        return OPENING.matcher(text).results().findFirst()
            .filter(match -> new ClauseShape(this.language()).finite(match.group())).isPresent();
    }
}
