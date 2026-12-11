package eu.ciechanowiec.adocent.rule.markup.anchor;

import eu.ciechanowiec.adocent.document.wording.ReferenceNaming;
import eu.ciechanowiec.adocent.facts.Sentence;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import java.util.List;

/**
 * One native paragraph with both whole-source and whole-paragraph wording protection.
 *
 * @param paragraph its full expanded source extent and live references
 * @param authored  the source-level authored wording at unchanged offsets
 * @param inline    the paragraph-level wording at unchanged offsets
 * @param sentences the existing native paragraph's sentence boundaries
 */
record DefinitionPassage(ReferenceParagraph paragraph, String authored, String inline, List<Sentence> sentences) {

    DefinitionPassage {
        sentences = List.copyOf(sentences);
    }

    String raw() {
        return this.paragraph().fragment().raw();
    }

    boolean live(int first, int last) {
        return this.authored().substring(first, last).codePoints().anyMatch(Character::isLetter)
            && this.inline().substring(first, last).codePoints().anyMatch(Character::isLetter);
    }

    SourceSpan span(int start) {
        return this.paragraph().fragment().spanOf(start, start + 1);
    }

    boolean initial(int start) {
        String written = this.raw().replace('\n', ' ');
        int cursor = 0;
        for (Sentence sentence : this.sentences()) {
            int opening = written.indexOf(sentence.text(), cursor);
            int closing = opening + sentence.text().length();
            if (finished(opening, closing, start)) {
                return unpreceded(written, opening, start);
            }
            cursor = closing;
        }
        return true;
    }

    private static boolean finished(int opening, int closing, int start) {
        return opening < 0 || start < closing;
    }

    private static boolean unpreceded(String written, int opening, int start) {
        return opening < 0 || new ReferenceNaming(written.substring(Math.min(opening, start), start))
            .shown().codePoints().noneMatch(Character::isLetter);
    }
}
