package eu.ciechanowiec.adocent.rule.prose.mechanics;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.ProseSentenceMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.prose.reading.NoteProse;
import eu.ciechanowiec.adocent.rule.prose.reading.ProseReading;
import eu.ciechanowiec.adocent.rule.wording.AuthoredSentence;
import eu.ciechanowiec.adocent.rule.wording.WordedSentence;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.Comparator;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.stream.Stream;

/**
 * Reports ordinary supplemental information that is enclosed in parentheses.
 *
 * <p>Two constructions establish such information: a complete relative clause, and an aside that
 * opens with a marker of an example, a restatement or another name. The guideline offers separate
 * sentences or omission according to importance. Recognizing the ordinary aside does not decide
 * which alternative retains the author's necessary information.
 *
 * <p>A relative clause is read from the structure of the whole sentence, so it is read only in a
 * sentence that holds no protected passage. A marked aside needs only its opening parenthesis and its
 * marker, so it is read in any sentence whose author wrote both: a link, a monospaced span or a
 * quotation elsewhere in the sentence, or inside the aside, leaves it an aside. A marker inside the
 * text of a link or inside a quotation is not the author's own wording and opens no aside.
 *
 * <p>An ordinary footnote is read on its own, sentence by sentence, as a paragraph is. A footnote that
 * cites a source record takes its wording from that record and is not read.
 */
public record ParentheticalInformation() implements BuiltInCheck {

    @Override
    public RuleId id() {
        return ProseReading.rule("ParentheticalInformation");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Language language = parsed.document().language();
        String message = WordingCatalog.carried().text(ProseSentenceMessage.PARENTHETICAL, language);
        return Stream.concat(
            AuthoredSentence.worded(parsed).stream(), new NoteProse(parsed).sentences().stream()
        ).flatMap(
            worded -> asides(worded, language).stream().map(
                aside -> worded.sentence().found(aside.start(), aside.end(), message)
            )
        ).toList();
    }

    private static List<Aside> asides(WordedSentence worded, Language language) {
        String text = worded.sentence().text();
        if (!worded.authored()) {
            return new MarkedAside(worded.wording(), language).information().stream()
                .filter(aside -> !linked(text, aside.start())).toList();
        }
        List<MatchResult> relative = language == Language.POLISH
            ? new PolishAside(text).information()
            : new RelativeAside(text).information().stream().toList();
        return Stream.concat(
            relative.stream().map(match -> new Aside(match.start("aside"), match.end("aside"))),
            new MarkedAside(text, language).information().stream()
        ).sorted(Comparator.comparingInt(Aside::start)).toList();
    }

    /*
     * The text of a link stays in the wording, so a marker inside it is told by the bracket the link
     * opens before it and has not closed yet.
     */
    private static boolean linked(String text, int start) {
        return text.lastIndexOf('[', start) > text.lastIndexOf(']', start);
    }
}
