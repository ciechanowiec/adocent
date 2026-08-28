package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.Sentence;
import eu.ciechanowiec.adocent.api.SourceSpan;
import eu.ciechanowiec.adocent.document.SpanText;
import eu.ciechanowiec.adocent.document.WordedSpan;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.io.IOException;
import java.util.List;
import org.languagetool.JLanguageTool;
import org.languagetool.rules.RuleMatch;
import org.languagetool.rules.spelling.SpellingCheckRule;

/**
 * One document checked against every LanguageTool rule of its language.
 *
 * <p>The check runs sentence by sentence rather than over the whole document at once. A sentence is
 * the largest piece of prose whose place in the sources adocent knows, so checking one at a time is
 * what lets a finding point at the line it belongs to instead of at the top of the file.
 *
 * <p>A sentence is given to the engine as it was written, and the author-written wording view decides
 * afterwards which of the matches to keep. Both halves of that are needed. These rules judge the
 * author's own wording, so the specification has them leave out comments, attributes, macros and
 * everything shown in monospaced type, and a match landing on any of those objects to markup nobody
 * wrote as wording. Handing the engine the masked view instead would leave the blanks where those
 * words stood, and a grammar checker reads a hole where a noun belongs as a fault of the sentence
 * around it, so masking the input trades findings about markup for findings about the gaps left by
 * removing it. Reading the sentence whole and dropping what lands on markup answers both.
 *
 * <p>The vocabulary is applied the same way and for the same reason it always was. The engine is
 * shared by every document of a language, so a vocabulary written into it would follow one document
 * into the next. A finding dropped afterwards reaches nothing but the document it was raised about,
 * and reaches no rule but the spelling rule.
 *
 * @param document   the parsed document to check
 * @param vocabulary the spellings the document's spelling rule accepts
 */
public record LanguageToolCheck(Document document, Vocabulary vocabulary) {

    private static final String OPENED = "<suggestion>";

    private static final String CLOSED = "</suggestion>";

    private static final String QUOTED = "\"";

    /**
     * Runs the rules over the document.
     *
     * @return the findings the rules raised, in the order the sentences are written
     * @throws FailedRunException when the engine cannot read a sentence
     */
    public List<LanguageToolFinding> raised() {
        JLanguageTool engine = new LanguageToolEngine().startedFor(this.document().language());
        LanguageToolCatalog catalog = new LanguageToolCatalog(this.document().language());
        SentenceReadings readings = new SentenceReadings(
            new SpanText(this.document().source()), WordedSpan.of(this.document())
        );
        return this.document().sentences().stream()
            .flatMap(sentence -> this.raised(engine, catalog, readings, sentence).stream())
            .toList();
    }

    private List<LanguageToolFinding> raised(
        JLanguageTool engine, LanguageToolCatalog catalog, SentenceReadings readings, Sentence sentence
    ) {
        String written = readings.written(sentence);
        String worded = readings.worded(sentence);
        return matched(engine, sentence, written).stream()
            .filter(match -> objecting(worded, match))
            .filter(match -> this.objected(written, match))
            .flatMap(
                match -> catalog.rule(match.getRule().getId())
                    .map(rule -> new LanguageToolFinding(rule.id(), finding(sentence, match)))
                    .stream()
            )
            .toList();
    }

    /*
     * A match objects to the author's wording only where the wording view still holds something at
     * the place it landed on. The two readings are the same length, so the offsets of the match
     * address the same characters in both, and a stretch the view has blanked away is a stretch the
     * author wrote as markup rather than as wording.
     */
    private static boolean objecting(String worded, RuleMatch match) {
        return !worded.substring(
            Math.min(match.getFromPos(), worded.length()), Math.min(match.getToPos(), worded.length())
        ).isBlank();
    }

    /*
     * Only the spelling rule is asked about the vocabulary, because the specification says the
     * vocabulary affects that rule and no other. A word the vocabulary accepts is therefore still
     * capitalized, hyphenated and repeated at the document's peril.
     */
    private boolean objected(String written, RuleMatch match) {
        return !(match.getRule() instanceof SpellingCheckRule)
            || !this.vocabulary().accepts(covered(written, match));
    }

    private static String covered(String written, RuleMatch match) {
        return written.substring(match.getFromPos(), match.getToPos());
    }

    private static Finding finding(Sentence sentence, RuleMatch match) {
        return new Finding(
            span(sentence, match),
            match.getMessage().replace(OPENED, QUOTED).replace(CLOSED, QUOTED),
            match.getSuggestedReplacements().stream().findFirst()
        );
    }

    /*
     * A match is placed by an offset into the sentence as written, whose line breaks are folded to
     * single spaces. Folding keeps every column of the line it folded, so the offset is a column
     * wherever no fold stands before it, which is what the guard tests: one line, and an end that
     * still falls inside the sentence. Anywhere else the whole sentence is the narrowest place the
     * finding can honestly be put.
     */
    private static SourceSpan span(Sentence sentence, RuleMatch match) {
        SourceSpan whole = sentence.span();
        int ended = whole.startColumn() + match.getToPos() - 1;
        return whole.startLine() == whole.endLine() && ended <= whole.endColumn()
            ? new SourceSpan(
                whole.path(), whole.startLine(),
                whole.startColumn() + match.getFromPos(), whole.endLine(), ended
            )
            : whole;
    }

    private static List<RuleMatch> matched(JLanguageTool engine, Sentence sentence, String written) {
        try {
            return engine.check(written);
        } catch (IOException exception) {
            throw new FailedRunException(
                "LanguageTool cannot read the sentence at line %d of %s".formatted(
                    sentence.span().startLine(), sentence.span().path()
                ),
                exception
            );
        }
    }
}
