package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.api.DocumentSource;
import eu.ciechanowiec.adocent.api.Placement;
import eu.ciechanowiec.adocent.api.Sentence;
import eu.ciechanowiec.adocent.api.Word;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * The author wording of the prose the model is built of, read through {@link AuthorWording}.
 *
 * <p>A sentence of the model carries both the text its author wrote and the wording a reader reads,
 * and the second is read off the author-wording view the built-in wording rules read, so a custom
 * rule and a built-in one agree about which characters are wording. That view keeps every line and
 * column of the sources it masks, so an offset into a stretch of the sources addresses the same
 * character in the masked stretch and a word read off the one is placed by the other.
 *
 * <p>The body of a footnote is blanked out whole in that view, because a footnote interrupts the
 * sentence it is attached to. It is read through the inline masking of the same view instead, which
 * blanks the notation inside the body and leaves the wording of the note.
 *
 * @param author       the author-wording view of the document
 * @param masked       the masked sources of that view, read once
 * @param bibliography the expanded line numbers the bibliography metadata is written on
 */
record ProseWording(AuthorWording author, DocumentSource masked, Set<Integer> bibliography) {

    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{N}]+(?:['\\u2019-][\\p{L}\\p{N}]+)*");

    private static final Pattern SPACES = Pattern.compile("\\s+");

    ProseWording {
        bibliography = Set.copyOf(bibliography);
    }

    /**
     * Reads the author wording of one document.
     *
     * @param author the author-wording view of the document
     * @return the reading, with the masked sources and the bibliography lines read once
     */
    static ProseWording of(AuthorWording author) {
        return new ProseWording(
            author, author.masked(),
            author.bibliographyLines().orElseGet(() -> new Bibliography(author.source()).lines())
        );
    }

    /**
     * Gives the author wording of one stretch of the sources, offset for offset its written text.
     *
     * @param fragment  the stretch as written
     * @param placement where the stretch is written, which decides how its wording is read
     * @return the masked text of the stretch, the same length as the written text
     */
    String of(SourceFragment fragment, Placement placement) {
        return placement == Placement.FOOTNOTE
            ? this.author().inline(fragment.raw())
            : new SourceFragment(
                this.masked(), fragment.firstLine(), fragment.firstColumn(), fragment.lineCount(),
                fragment.lastColumn()
            ).raw();
    }

    /**
     * Builds one sentence out of a stretch of written prose and its author wording.
     *
     * @param fragment  the prose as written
     * @param wording   the author wording of the prose, offset for offset its written text
     * @param written   where the sentence stands in the prose and what it reads
     * @param placement where the prose is written
     * @return the sentence, placed in the bibliography when it starts on a line of bibliography metadata
     */
    Sentence sentence(SourceFragment fragment, String wording, WrittenSentence written, Placement placement) {
        int start = Math.min(written.start(), wording.length());
        String covered = wording.substring(start, Math.clamp(written.end(), start, wording.length()));
        List<Word> words = WORD.matcher(covered).results()
            .map(
                match -> new Word(match.group(), fragment.spanOf(start + match.start(), start + match.end()))
            )
            .toList();
        int line = fragment.firstLine() + (int) fragment.raw().substring(0, start).chars()
            .filter(character -> character == '\n').count();
        return new Sentence(
            written.text(), SPACES.matcher(covered).replaceAll(" ").strip(), words,
            this.bibliography().contains(line) ? Placement.BIBLIOGRAPHY : placement,
            fragment.spanOf(written.start(), written.end())
        );
    }
}
