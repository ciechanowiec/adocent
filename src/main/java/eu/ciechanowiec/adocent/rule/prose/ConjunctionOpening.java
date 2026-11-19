package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Paragraph;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.ProseSentenceMessage;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.Bilingual;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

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

    /*
     * What may stand before the opening word on its line without being read: whitespace, the marks of
     * emphasis and highlight, and an inline anchor.
     */
    private static final Pattern MARKUP = Pattern.compile("\\[\\[[^]]*]]|\\[#[^]]*]|[\\s*_#]");

    private static final Pattern LETTER = Pattern.compile("\\p{L}");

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
        Map<ProseAddress, ProseLine> lines = reading.lines().stream()
            .collect(
                Collectors.toMap(
                    line -> new ProseAddress(line.written().path(), line.written().number()),
                    Function.identity(),
                    (first, _) -> first
                )
            );
        return reading.paragraphs().stream()
            .filter(paragraph -> paragraph.cell().isEmpty() && paragraph.prose())
            .map(paragraph -> opening(paragraph, lines, openers, message))
            .flatMap(Optional::stream)
            .distinct()
            .toList();
    }

    /*
     * The opening word is read on the line the paragraph opens on. A paragraph whose first line holds
     * no wording opens with something a reader does not read as a word, such as a code span.
     */
    private static Optional<Finding> opening(
        Paragraph paragraph, Map<ProseAddress, ProseLine> lines, Pattern openers, String message
    ) {
        SourceSpan span = paragraph.span();
        return Optional.ofNullable(lines.get(new ProseAddress(span.path(), span.startLine())))
            .flatMap(line -> word(line, span.startColumn() - 1, openers))
            .map(found -> found.line().found(found.match(), message.formatted(found.line().matched(found.match()))));
    }

    private static Optional<Opening> word(ProseLine line, int from, Pattern openers) {
        String wording = line.wording();
        Matcher letter = LETTER.matcher(wording);
        if (from < 0 || from >= wording.length() || !letter.find(from)) {
            return Optional.empty();
        }
        int start = letter.start();
        String before = line.written().text().substring(from, Math.min(start, line.written().text().length()));
        Matcher opener = openers.matcher(wording).region(start, wording.length());
        boolean opens = MARKUP.matcher(before).replaceAll("").isEmpty()
            && Character.isUpperCase(wording.codePointAt(start))
            && opener.lookingAt();
        return opens ? Optional.of(new Opening(line, opener.toMatchResult())) : Optional.empty();
    }

    /*
     * The line a paragraph opens on with the match of the conjunction it opens with.
     */
    private record Opening(ProseLine line, MatchResult match) {
    }
}
