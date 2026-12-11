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
 * Rejects a phrase a shorter equivalent of the same meaning replaces.
 *
 * <p>A long phrase and its short equivalent make the same claim, so the length is paid for nothing.
 * Every word a reader passes over is a word they had to read first.
 *
 * <p>Wording that belongs to a name is not the author's to shorten. A match whose every word is
 * capitalized and that follows a capitalized word, such as the "Assistance" of "Tuition Assistance
 * Top-Up", is read as part of that name, and so is one that opens a capitalized run inside a
 * sentence. A word that closes a sentence starts no run, and a sentence that opens with the match
 * keeps it ordinary prose even before a name, as in "Utilize Docker".
 *
 * <p>A quotation in the author's own words is read too, since the author chose its words. A
 * quotation a cited source holds exactly is not. An ordinary footnote is read on its own, as a
 * paragraph is, and a footnote citing a source record is not read.
 */
public record TooWordy() implements BuiltInCheck {

    private static final Pattern LOWER_WORD = Pattern.compile("(?<![\\p{L}\\p{N}])\\p{Ll}");

    private static final Pattern NAME_BEFORE = Pattern.compile(
        "(?<![\\p{L}\\p{N}])\\p{Lu}[\\p{L}\\p{N}'\\u2019-]*[\\p{L}\\p{N}] $"
    );

    private static final Pattern WITHIN_SENTENCE = Pattern.compile("[\\p{L}\\p{N},] $");

    private static final Pattern NAME_AFTER = Pattern.compile("^ \\p{Lu}");

    private static final Bilingual<TokenSweep> SWEEP = Bilingual.of(
        language -> new TokenSweep(
            ProseCorpus.words(ProseCorpus.of("too-wordy", language)),
            WordingCatalog.carried().text(ProseMessage.WORDY, language),
            (line, match) -> !named(line.unmarked(), match)
        )
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("TooWordy");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.in(parsed).foundWithQuotationsAndNotes(parsed);
    }

    private static boolean named(String text, MatchResult match) {
        String before = text.substring(0, match.start());
        boolean capitalized = !LOWER_WORD.matcher(match.group()).find();
        boolean opensName = WITHIN_SENTENCE.matcher(before).find()
            && NAME_AFTER.matcher(text.substring(match.end())).find();
        return capitalized && (NAME_BEFORE.matcher(before).find() || opensName);
    }
}
