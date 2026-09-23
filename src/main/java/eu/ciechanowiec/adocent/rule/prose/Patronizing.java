package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.api.BodyParagraph;
import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.DocumentSource;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.document.AuthorWording;
import eu.ciechanowiec.adocent.document.SourceFragment;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import org.languagetool.Languages;

/**
 * Rejects a label telling the reader a task is undemanding.
 *
 * <p>The complete affirmative construction supplies the task relation. Native paragraph occurrences
 * retain the complement across wrapping and includes. A diagnostic span alone can be clipped before
 * the words that decide whether the adjective evaluates effort. Protected wording must not disappear
 * into whitespace that joins a new assertion.
 */
record Patronizing() implements BuiltInCheck {

    @Override
    public RuleId id() {
        return ProseReading.rule("Patronizing");
    }

    @Override
    public List<Finding> findings(Document document) {
        DocumentSource masked = new AuthorWording(document).masked();
        return document.markup().structure().stream()
            .flatMap(structure -> structure.references().paragraphs().stream())
            .flatMap(body -> in(fragment(document.source(), body), fragment(masked, body)).stream())
            .toList();
    }

    private static SourceFragment fragment(DocumentSource source, BodyParagraph body) {
        return new SourceFragment(
            source, body.position(), body.paragraph().span().startColumn(), body.lineCount(), body.lastColumn()
        );
    }

    private static List<Finding> in(SourceFragment written, SourceFragment masked) {
        List<Finding> findings = new ArrayList<>();
        String wording = masked.raw();
        int start = 0;
        for (String sentence : Languages.getLanguageForShortCode("en").getSentenceTokenizer().tokenize(written.raw())) {
            if (sentence.equals(wording.substring(start, start + sentence.length()))) {
                finding(written, sentence, start).ifPresent(findings::add);
            }
            start += sentence.length();
        }
        return List.copyOf(findings);
    }

    private static Optional<Finding> finding(SourceFragment written, String sentence, int offset) {
        return new TaskEvaluation(sentence).label().map(match -> finding(written, match, offset));
    }

    private static Finding finding(SourceFragment written, MatchResult match, int offset) {
        return new Finding(
            written.spanOf(offset + match.start("label"), offset + match.end("label")),
            "'%s' tells the reader the task is undemanding instead of stating the steps".formatted(
                match.group("label")
            ),
            Optional.empty()
        );
    }
}
