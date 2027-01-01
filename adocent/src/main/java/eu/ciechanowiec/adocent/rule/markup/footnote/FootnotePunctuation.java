package eu.ciechanowiec.adocent.rule.markup.footnote;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.MarkupTextMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.citation.CitationReading;
import eu.ciechanowiec.adocent.rule.citation.CitedFootnote;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * Checks the final punctuation of citation and ordinary footnotes.
 *
 * <p>A citation ends with a period after its final source item. Ordinary text may instead end with
 * a question mark or an exclamation mark, followed by closing quotes or inline formatting. The
 * grammatical form of the final sentence is judged only where it is unambiguous: an ordinary note
 * whose final sentence opens as a direct question and ends with a period is reported, whatever the
 * citation rules say about periods. Such a sentence opens with <em>Does</em>, <em>Did</em>,
 * <em>Is</em>, <em>Are</em> or <em>Was</em> followed by a determiner or a subject pronoun, with
 * <em>Do</em> followed by <em>I</em>, <em>you</em>, <em>we</em> or <em>they</em>, or with the
 * Polish particle <em>Czy</em>, and holds no comma and no dash, either of which would admit a
 * conditional, concessive or appended reading. Empty reuses and unclosed macros remain outside the punctuation check.
 */
record FootnotePunctuation() implements BuiltInCheck {

    private static final String PERIOD = ".";

    private static final Pattern BOUNDARY = Pattern.compile("[.!?]\\s+");

    private static final Pattern QUESTION = Pattern.compile(
        "(?:(?:Does|Did|Is|Are|Was)\\s+(?:the|this|that|these|those|any|each|every|our|your|their|its|his|her|my|a|an"
            + "|I|you|he|she|it|we|they)|Do\\s+(?:I|you|we|they)|Czy)\\s(?:(?!\\s-\\s)[^,.!?\\u2013\\u2014])*\\."
    );

    private static final Pattern SENTENCE_END = Pattern.compile(
        "[.!?](?:[\"'\\u2019\\u201D\\u00BB)*_`+#^~\\]]|\\\\])*+$"
    );

    @Override
    public RuleId id() {
        return MarkupReading.rule("FootnotePunctuation");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Language language = parsed.document().language();
        return new CitationReading(parsed).footnotes().stream()
            .filter(footnote -> !footnote.body().isEmpty())
            .flatMap(footnote -> violation(footnote).stream().map(message -> said(footnote, message, language)))
            .toList();
    }

    private static Finding said(CitedFootnote footnote, MarkupTextMessage message, Language language) {
        return footnote.found(WordingCatalog.carried().text(message, language));
    }

    private static Optional<MarkupTextMessage> violation(CitedFootnote footnote) {
        String text = footnote.body().stripTrailing();
        if (footnote.citation()) {
            return text.endsWith(PERIOD)
                ? Optional.empty()
                : Optional.of(MarkupTextMessage.CITATION_FOOTNOTE_END);
        }
        return SENTENCE_END.matcher(text).find()
            ? question(text)
            : Optional.of(MarkupTextMessage.FOOTNOTE_END);
    }

    private static Optional<MarkupTextMessage> question(String text) {
        int start = BOUNDARY.matcher(text).results()
            .filter(boundary -> boundary.end() < text.length())
            .mapToInt(MatchResult::end)
            .max()
            .orElse(0);
        return QUESTION.matcher(text.substring(start)).matches()
            ? Optional.of(MarkupTextMessage.FOOTNOTE_QUESTION)
            : Optional.empty();
    }
}
