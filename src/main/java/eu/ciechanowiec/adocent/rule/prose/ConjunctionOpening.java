package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.ProseSentenceMessage;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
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

    @Override
    public RuleId id() {
        return ProseReading.rule("ConjunctionOpening");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        ProseReading reading = new ProseReading(parsed);
        Pattern openers = OPENERS.in(parsed);
        String message = WordingCatalog.carried().text(
            ProseSentenceMessage.CONJUNCTION_OPENING, parsed.document().language()
        );
        Map<ProseAddress, ProseLine> lines = ParagraphOpening.indexed(reading.lines());
        return reading.paragraphs().stream()
            .filter(paragraph -> paragraph.cell().isEmpty() && paragraph.prose())
            .map(paragraph -> ParagraphOpening.of(paragraph, lines))
            .flatMap(Optional::stream)
            .flatMap(opening -> opening.matched(openers).map(match -> opening.found(match, message)).stream())
            .distinct()
            .toList();
    }
}
