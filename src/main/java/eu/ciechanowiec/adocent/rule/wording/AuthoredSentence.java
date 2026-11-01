package eu.ciechanowiec.adocent.rule.wording;

import eu.ciechanowiec.adocent.document.AuthorWording;
import eu.ciechanowiec.adocent.document.SourceFragment;
import eu.ciechanowiec.adocent.facts.BodyParagraph;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.languagetool.Languages;

/**
 * A complete native sentence whose original wording contains no protected passage.
 *
 * <p>A rule that also reads sentences holding a protected passage reads them through
 * {@link #worded(ParsedDocument)}, which locates them the same way.
 *
 * <p>The original sentence decides its extent. Removing protected text must not join the remaining
 * words into another assertion. The sentences are split the way the document language splits them. The expanded
 * fragment keeps each include occurrence and places a
 * matched word at its physical source location even when the sentence wraps or crosses files.
 *
 * @param source the full native paragraph occurrence
 * @param text   the original sentence
 * @param offset where the sentence starts in the paragraph
 */
public record AuthoredSentence(SourceFragment source, String text, int offset) {

    /**
     * Reads the unprotected sentences of each native body occurrence.
     *
     * @param parsed the document to read
     * @return complete original sentences in source order
     */
    public static List<AuthoredSentence> of(ParsedDocument parsed) {
        DocumentSource masked = new AuthorWording(parsed).masked();
        return read(parsed, masked, masked).stream()
            .filter(WordedSentence::authored).map(WordedSentence::sentence).toList();
    }

    /**
     * Reads every sentence of each native body occurrence beside the wording its author wrote in it.
     *
     * <p>A sentence that holds a protected passage, such as a link, a monospaced span or a quotation,
     * is read too. Its wording blanks that passage, and the words of every quotation in AsciiDoc
     * quotation marks, column for column, so a rule can tell which of its words the author wrote.
     *
     * @param parsed the document to read
     * @return every complete original sentence in source order, with its wording
     */
    public static List<WordedSentence> worded(ParsedDocument parsed) {
        AuthorWording wording = new AuthorWording(parsed);
        return read(parsed, wording.masked(), wording.maskedWithoutQuotations());
    }

    /**
     * Reads every sentence of one stretch of authored wording read apart from the body, such as an
     * ordinary footnote, beside the wording its author wrote in it.
     *
     * @param written  the stretch as written, located in the expanded sources
     * @param masked   its same-length wording with every protected passage blanked
     * @param worded   its same-length wording with the words of every quotation blanked as well
     * @param language the language that splits the sentences
     * @return every complete original sentence of the stretch in source order, with its wording
     */
    public static List<WordedSentence> worded(
        SourceFragment written, String masked, String worded, Language language
    ) {
        return in(written, masked, worded, language);
    }

    /**
     * Reports a matched word without proposing a source edit.
     *
     * @param start   the first offset in the sentence
     * @param end     the offset after the last matched character
     * @param message the wording advice
     * @return a finding at the original physical position
     */
    public Finding found(int start, int end, String message) {
        return new Finding(this.source().spanOf(this.offset() + start, this.offset() + end), message, Optional.empty());
    }

    private static SourceFragment fragment(DocumentSource source, BodyParagraph body) {
        return new SourceFragment(
            source, body.position(), body.paragraph().span().startColumn(), body.lineCount(), body.lastColumn()
        );
    }

    /*
     * The masked view decides whether a sentence is authored, and the worded view gives the wording a
     * rule reads in it. Both are the sources column for column, so one offset locates a sentence in all
     * three.
     */
    private static List<WordedSentence> read(ParsedDocument parsed, DocumentSource masked, DocumentSource worded) {
        Document document = parsed.document();
        return parsed.facts().structure().references().paragraphs().stream().flatMap(
            body -> in(
                fragment(document.source(), body), fragment(masked, body).raw(), fragment(worded, body).raw(),
                document.language()
            ).stream()
        ).toList();
    }

    private static List<WordedSentence> in(
        SourceFragment written, String masked, String worded, Language language
    ) {
        List<WordedSentence> sentences = new ArrayList<>();
        int start = 0;
        for (
            String sentence : Languages.getLanguageForShortCode(language.label()).getSentenceTokenizer().tokenize(
                written.raw()
            )
        ) {
            int end = start + sentence.length();
            sentences.add(
                new WordedSentence(
                    new AuthoredSentence(written, sentence, start), worded.substring(start, end),
                    sentence.equals(masked.substring(start, end))
                )
            );
            start += sentence.length();
        }
        return List.copyOf(sentences);
    }
}
