package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.Sentence;
import eu.ciechanowiec.adocent.api.SourceSpan;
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
 * <p>The vocabulary is applied by dropping the spelling findings it accepts rather than by adding
 * words to the engine's own dictionary. The engine is shared by every document of a language, so a
 * vocabulary written into it would follow one document into the next. A finding dropped afterwards
 * reaches nothing but the document it was raised about, and reaches no rule but the spelling rule.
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
        return this.document().sentences().stream()
            .flatMap(sentence -> this.raised(engine, catalog, sentence).stream())
            .toList();
    }

    private List<LanguageToolFinding> raised(
        JLanguageTool engine, LanguageToolCatalog catalog, Sentence sentence
    ) {
        return matched(engine, sentence).stream()
            .filter(match -> this.objected(sentence, match))
            .flatMap(
                match -> catalog.rule(match.getRule().getId())
                    .map(rule -> new LanguageToolFinding(rule.id(), finding(sentence, match)))
                    .stream()
            )
            .toList();
    }

    /*
     * Only the spelling rule is asked about the vocabulary, because the specification says the
     * vocabulary affects that rule and no other. A word the vocabulary accepts is therefore still
     * capitalized, hyphenated and repeated at the document's peril.
     */
    private boolean objected(Sentence sentence, RuleMatch match) {
        return !(match.getRule() instanceof SpellingCheckRule)
            || !this.vocabulary().accepts(covered(sentence, match));
    }

    private static String covered(Sentence sentence, RuleMatch match) {
        return sentence.text().substring(match.getFromPos(), match.getToPos());
    }

    private static Finding finding(Sentence sentence, RuleMatch match) {
        return new Finding(
            span(sentence, match),
            match.getMessage().replace(OPENED, QUOTED).replace(CLOSED, QUOTED),
            match.getSuggestedReplacements().stream().findFirst()
        );
    }

    /*
     * A match is placed by an offset into the wording a reader meets, and that wording is the
     * source with its line breaks folded and its attribute references filled in. The offset is
     * therefore a column only where neither of those happened, which is what the guard tests: one
     * line, and an end that still falls inside the sentence. Anywhere else the whole sentence is
     * the narrowest place the finding can honestly be put.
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

    private static List<RuleMatch> matched(JLanguageTool engine, Sentence sentence) {
        try {
            return engine.check(sentence.text());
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
