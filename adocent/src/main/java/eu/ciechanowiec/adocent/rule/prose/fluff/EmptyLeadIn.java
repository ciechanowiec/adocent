package eu.ciechanowiec.adocent.rule.prose.fluff;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.ProseMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.prose.corpus.ProseCorpus;
import eu.ciechanowiec.adocent.rule.prose.corpus.TokenSweep;
import eu.ciechanowiec.adocent.rule.prose.reading.ProseReading;
import eu.ciechanowiec.adocent.rule.wording.Bilingual;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * Rejects a phrase that announces a statement instead of making it.
 *
 * <p>A phrase such as note that, in other words or warto zauważyć, że tells the reader that a
 * statement follows, and the statement after it says the same without it. The phrase is reported
 * where it opens a sentence or a clause: at the start of the prose of a line, or after terminal
 * punctuation, a colon, a semicolon or a comma, with any opening quotation mark, parenthesis or
 * emphasis between the two. Inside a clause the same words do other work, as the note in a note that
 * the server sends names a thing. A phrase that is a clause of its own, such as it is important to
 * note that, we should point out that or zauważyć należy, że, says nothing but that a statement
 * follows wherever it stands, so it is reported anywhere. A command that uses the same verb, such as
 * point out the damaged area or należy zaznaczyć pole wyboru, announces nothing and is not listed.
 *
 * <p>A phrase inside a quotation is the wording of someone else, and a capital in the middle of a
 * sentence makes the phrase part of a name, so neither is reported. An ordinary footnote is read on its
 * own, as a paragraph is, and a footnote citing a source record is not read.
 */
public record EmptyLeadIn() implements BuiltInCheck {

    private static final Pattern OPENING = Pattern.compile("(?:^|[.!?:;,])[\\s\"'`(*_\\u201E\\u201C]*$");

    /*
     * The phrases that are a clause of their own open with a subject or an impersonal verb, as it is
     * worth noting that, we should point out that, należy zaznaczyć, że and zauważyć należy, że do.
     */
    private static final Pattern CLAUSE = Pattern.compile("(?iu)(?:it|we|warto|należy|zauważyć)(?![\\p{L}\\p{N}_]).*");

    private static final Bilingual<TokenSweep> SWEEP = Bilingual.of(
        language -> new TokenSweep(
            ProseCorpus.words(ProseCorpus.of("empty-lead-in", language)),
            WordingCatalog.carried().text(ProseMessage.EMPTY_LEAD_IN, language),
            (line, match) -> line.unquoted(match)
                && (CLAUSE.matcher(match.group()).matches() || opening(line.unmarked(), match))
        )
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("EmptyLeadIn");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.in(parsed).foundWithNotes(parsed);
    }

    /*
     * A capital after a comma or inside a clause marks a name, while a capital after terminal
     * punctuation, a colon or a semicolon only opens the sentence or the clause.
     */
    private static boolean opening(String text, MatchResult match) {
        String before = text.substring(0, match.start());
        return OPENING.matcher(before).find()
            && (Character.isLowerCase(match.group().codePointAt(0)) || !before.strip().endsWith(","));
    }
}
