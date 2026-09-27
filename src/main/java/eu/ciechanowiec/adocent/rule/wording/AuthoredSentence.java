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
        Document document = parsed.document();
        DocumentSource masked = new AuthorWording(parsed).masked();
        return parsed.facts().structure().references().paragraphs().stream()
            .flatMap(
                body -> in(fragment(document.source(), body), fragment(masked, body), document.language()).stream()
            )
            .toList();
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

    private static List<AuthoredSentence> in(SourceFragment written, SourceFragment masked, Language language) {
        List<AuthoredSentence> sentences = new ArrayList<>();
        String wording = masked.raw();
        int start = 0;
        for (
            String sentence : Languages.getLanguageForShortCode(language.label()).getSentenceTokenizer().tokenize(
                written.raw()
            )
        ) {
            if (sentence.equals(wording.substring(start, start + sentence.length()))) {
                sentences.add(new AuthoredSentence(written, sentence, start));
            }
            start += sentence.length();
        }
        return List.copyOf(sentences);
    }
}
