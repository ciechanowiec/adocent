package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.api.Anchor;
import eu.ciechanowiec.adocent.api.Paragraph;
import eu.ciechanowiec.adocent.api.Section;
import eu.ciechanowiec.adocent.api.Sentence;
import eu.ciechanowiec.adocent.api.SourceSpan;
import java.util.Arrays;
import java.util.List;

/**
 * One stretch of prose a grammar check reads, and whether it stands as a sentence of its own.
 *
 * <p>A document says what it has to say in two places a grammar checker can read: the paragraphs of
 * its body and the headings that open its sections. Both are prose an author wrote and a reader
 * reads, so a misspelling is a misspelling in either. The two are read alike here so that the check
 * walks one kind of thing rather than two.
 *
 * <p>What differs between them is not the wording but the shape. A paragraph written on the line of a
 * list item or in a table cell continues the wording that introduces it, and a heading opens the
 * section below it: neither opens uppercase of necessity, ends with a period, or states a subject of
 * its own. Only the rules about the shape of a whole sentence are held back from prose of that kind,
 * and every rule about its wording reads it.
 *
 * @param sentences the sentences of the prose, in the order they are written
 * @param standing  whether the prose stands as a sentence of its own rather than continuing one
 */
record CheckedProse(List<Sentence> sentences, boolean standing) {

    private static final String OPENING = "[[";

    private static final String NAMING = ",";

    /**
     * Copies the sentences so that the prose stays the prose it was read as.
     */
    CheckedProse {
        sentences = List.copyOf(sentences);
    }

    /**
     * Reads one paragraph of the body.
     *
     * <p>A paragraph names the list item it is written in whether it is the wording on the item's own
     * line or a block attached below that line, and only the first of those continues the wording that
     * introduces it. The two are told apart by where they begin, because an item begins at the line
     * its marker is written on and anything attached to it begins lower down.
     *
     * @param paragraph the paragraph to read
     * @return the prose of that paragraph
     */
    static CheckedProse of(Paragraph paragraph) {
        boolean fragment = paragraph.cell().isPresent()
            || paragraph.listItem()
                .filter(item -> item.span().startLine() == paragraph.span().startLine())
                .isPresent();
        return new CheckedProse(paragraph.sentences(), !fragment);
    }

    /**
     * Reads the heading of one section.
     *
     * <p>The heading is read as the single sentence it is, spanning the wording the author wrote
     * without the equals signs marking its level, so a fault raised over it points at the words rather
     * than at the marking.
     *
     * @param section the section to read the heading of
     * @return the prose of that heading
     */
    static CheckedProse of(Section section) {
        String heading = section.heading();
        Sentence sentence = new Sentence(heading, words(heading), section.span());
        return new CheckedProse(List.of(sentence), false);
    }

    /**
     * Reads the reference text one anchor declares.
     *
     * <p>An anchor renders nothing at the place it is written at, so its reference text is read as
     * wording of its own rather than as part of the sentence it stands in. That wording is what every
     * cross-reference showing none of its own shows a reader, so a fault in it is a fault the document
     * shows as often as it is referenced and is raised here, once, where the author wrote it.
     *
     * <p>The prose spans the reference text alone rather than the whole anchor, so a fault raised over
     * it points at the words rather than at the identifier they are declared beside.
     *
     * @param anchor the anchor to read the reference text of
     * @param text   the reference text that anchor declares
     * @return the prose of that reference text
     */
    static CheckedProse of(Anchor anchor, String text) {
        SourceSpan whole = anchor.span();
        int opening = whole.startColumn() + OPENING.length() + anchor.id().length() + NAMING.length();
        SourceSpan where = new SourceSpan(
            whole.path(), whole.startLine(), opening, whole.startLine(), opening + text.length() - 1
        );
        return new CheckedProse(List.of(new Sentence(text, words(text), where)), false);
    }

    @Override
    public List<Sentence> sentences() {
        return List.copyOf(this.sentences);
    }

    private static List<String> words(String text) {
        return Arrays.stream(text.split("[^\\p{L}\\p{N}]+")).filter(word -> !word.isEmpty()).toList();
    }
}
