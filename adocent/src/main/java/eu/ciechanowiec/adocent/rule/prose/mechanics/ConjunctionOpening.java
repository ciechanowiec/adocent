package eu.ciechanowiec.adocent.rule.prose.mechanics;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.ProseSentenceMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.lexicon.LexicalCorpus;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.prose.corpus.ProseCorpus;
import eu.ciechanowiec.adocent.rule.prose.reading.ProseAddress;
import eu.ciechanowiec.adocent.rule.prose.reading.ProseLine;
import eu.ciechanowiec.adocent.rule.prose.reading.ProseReading;
import eu.ciechanowiec.adocent.rule.wording.Bilingual;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Rejects a paragraph that opens with a conjunction joining it to the paragraph before it.
 *
 * <p>A paragraph that opens with and, but or so, or with ale, więc or a, continues the paragraph
 * before it: the qualification or the consequence it states belongs in the paragraph it qualifies,
 * and the paragraph cannot be read without the one before it. The same word inside a paragraph joins
 * two sentences the reader reads together, so only the first word of a paragraph is read.
 *
 * <p>Every paragraph of body prose is read, including a numbered paragraph, the text of a list item,
 * a paragraph attached by a list continuation and an admonition. A table cell, a block title and a
 * verse are not paragraphs a reader reads in sequence, so none of them is read. The word is reported
 * only when it is written with a capital, which is what keeps a genuine-list item, opening with a
 * lowercase letter, out of the reading. Only whitespace, emphasis marks and inline anchors may stand
 * before it on its line: a quotation, a code span or a parenthesis before the word makes the word part
 * of what follows them. A word followed by a period, a hyphen, an apostrophe or a closing parenthesis
 * is an initial, an enumeration label or part of a longer word, as in A. Nowak, I. or So-called, and is
 * not read as a conjunction. The English word list leaves out so where it opens so far, so much, so
 * many or so long as.
 *
 * <p>An English paragraph that opens with so that or so as to states the purpose of what follows
 * rather than a consequence of the paragraph before it, yet until the next word, a reader takes the
 * opening so for a consequence. Such an opening is still reported, with a message that names the
 * purpose and asks for the action first or for an opening with to. So that followed by a form of be,
 * have or do, a modal verb, means or leaves, as in so that is the plan or so that's why, opens with
 * the demonstrative that, and the so before it is the conjunction the paragraph opens with. Polish
 * opens a purpose with aby or żeby, which are not conjunctions joining paragraphs, so a Polish
 * document is read with its word list alone.
 */
record ConjunctionOpening() implements BuiltInCheck {

    /*
     * The characters after which a listed word is an initial, an enumeration label or part of a
     * longer word rather than a conjunction.
     */
    private static final String SHAPE = "(?:%s)(?![\\p{L}\\p{N}.'\\x{2019})-])";

    private static final Bilingual<Pattern> OPENERS = Bilingual.of(
        language -> ProseCorpus.shaped(SHAPE, ProseCorpus.of("conjunction-opening", language))
    );

    private static final Pattern PURPOSE = Pattern.compile(
        ProseCorpus.CASELESS + SHAPE.formatted(String.join("|", new LexicalCorpus("english/purpose-opening").strings()))
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("ConjunctionOpening");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        ProseReading reading = new ProseReading(parsed);
        Language language = parsed.document().language();
        Opener conjunction = new Opener(
            OPENERS.in(parsed), WordingCatalog.carried().text(ProseSentenceMessage.CONJUNCTION_OPENING, language)
        );
        List<Opener> openers = language == Language.ENGLISH
            ? List.of(
                new Opener(PURPOSE, WordingCatalog.carried().text(ProseSentenceMessage.CONJUNCTION_PURPOSE, language)),
                conjunction
            ) : List.of(conjunction);
        Map<ProseAddress, ProseLine> lines = ParagraphOpening.indexed(reading.lines());
        return reading.paragraphs().stream()
            .filter(paragraph -> paragraph.cell().isEmpty() && paragraph.prose())
            .map(paragraph -> ParagraphOpening.of(paragraph, lines))
            .flatMap(Optional::stream)
            .map(opening -> reported(opening, openers))
            .flatMap(Optional::stream)
            .distinct()
            .toList();
    }

    private static Optional<Finding> reported(ParagraphOpening opening, List<Opener> openers) {
        return openers.stream().map(opener -> opener.found(opening)).flatMap(Optional::stream).findFirst();
    }

    /*
     * One reading of the opening and the message it is reported with. The readings are tried in order,
     * and the first that matches is reported.
     */
    private record Opener(Pattern expression, String message) {

        Optional<Finding> found(ParagraphOpening opening) {
            return opening.matched(this.expression()).map(match -> opening.found(match, this.message()));
        }
    }
}
