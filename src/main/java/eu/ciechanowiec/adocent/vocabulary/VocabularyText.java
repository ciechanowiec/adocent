package eu.ciechanowiec.adocent.vocabulary;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

/**
 * The written text of one vocabulary file, read into terms.
 *
 * <p>A blank line and a comment carry no term and are passed over. Anything else is a term or it is
 * a mistake, and a mistake stops the run naming the file and the line it was written on, because a
 * vocabulary that quietly dropped what it could not read would leave an author believing a word was
 * accepted when nothing accepts it.
 *
 * @param origin the name of the file the text was read from, for the diagnostic
 * @param text   the whole text of the file
 */
public record VocabularyText(String origin, String text) {

    private static final String COMMENT = "#";

    private static final String LINES = "\n";

    /**
     * Reads the terms the text writes, in the order it writes them.
     *
     * @return the terms of the file
     * @throws FailedRunException when a line is neither blank, nor a comment, nor a term
     */
    public List<VocabularyTerm> terms() {
        String[] lines = this.text().split(LINES, -1);
        return IntStream.range(0, lines.length)
            .mapToObj(index -> this.term(lines[index], index + 1))
            .flatMap(Optional::stream)
            .toList();
    }

    private Optional<VocabularyTerm> term(String line, int number) {
        String written = line.strip();
        return written.isEmpty() || written.startsWith(COMMENT)
            ? Optional.empty()
            : Optional.of(this.checked(written, number));
    }

    private VocabularyTerm checked(String written, int number) {
        if (!new VocabularySyntax().accepts(written)) {
            throw new FailedRunException(
                "Line %d of the vocabulary %s writes %s, which is not a term".formatted(
                    number, this.origin(), written
                )
            );
        }
        return new VocabularyTerm(written);
    }
}
