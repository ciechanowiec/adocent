package eu.ciechanowiec.adocent.rule.markup.block;

import eu.ciechanowiec.adocent.document.inline.FootnoteMarkup;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.Paragraph;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.Sentence;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.TableCell;
import eu.ciechanowiec.adocent.facts.message.MarkupTextMessage;
import eu.ciechanowiec.adocent.facts.parse.MarkupCell;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Rejects a paragraph of prose written over more than one source line.
 *
 * <p>AsciiDoc joins consecutive lines into one paragraph, so a line break after each sentence or at
 * a fixed width changes nothing a reader sees, while the source stops looking like the prose it is
 * and the author edits lines rather than paragraphs. A hard line break does change the output, but
 * it builds a structure out of a paragraph, and content whose lines stand apart is written as a
 * list, a table or a verse. A paragraph, the text of a list item, a paragraph attached by a list
 * continuation and an admonition paragraph are therefore each written on one source line.
 *
 * <p>A verse keeps its lines, because they are what it renders. The text of a plain table cell is
 * table syntax rather than a paragraph, and a block title is a title, so neither is read here. A
 * paragraph written in an AsciiDoc cell is a paragraph like any other.
 */
record ParagraphLineBreak() implements BuiltInCheck {

    private static final int RUN = 2;

    private static final Pattern ENDING = Pattern.compile("[.?!][\"')\\]_*]*\\s*$");

    private static final Pattern HARD_BREAK = Pattern.compile("\\s\\+$");

    @Override
    public RuleId id() {
        return MarkupReading.rule("ParagraphLineBreak");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Set<TableCell> markupCells = parsed.facts().structure().cells().stream()
            .map(MarkupCell::cell).collect(Collectors.toUnmodifiableSet());
        List<SourceLine> source = parsed.document().source().lines();
        return parsed.document().body().paragraphs().stream()
            .filter(Paragraph::prose)
            .filter(paragraph -> paragraph.cell().map(markupCells::contains).orElse(true))
            .filter(paragraph -> paragraph.location().lineCount() > 1)
            .map(paragraph -> found(paragraph, source, parsed.document().language()))
            .toList();
    }

    private static Finding found(Paragraph paragraph, List<SourceLine> source, Language language) {
        return Finding.at(paragraph, message(paragraph, lines(paragraph, source), language));
    }

    private static List<String> lines(Paragraph paragraph, List<SourceLine> source) {
        int first = paragraph.location().position();
        int last = Math.min(first + paragraph.location().lineCount() - 1, source.size());
        return source.subList(Math.max(first - 1, 0), last).stream().map(SourceLine::text).toList();
    }

    private static String message(Paragraph paragraph, List<String> lines, Language language) {
        boolean broken = lines.subList(0, Math.max(lines.size() - 1, 0)).stream()
            .anyMatch(line -> HARD_BREAK.matcher(line).find());
        WordingCatalog catalog = WordingCatalog.carried();
        if (broken) {
            return catalog.text(MarkupTextMessage.HARD_BREAK, language);
        }
        return separated(paragraph)
            ? catalog.text(MarkupTextMessage.SENTENCE_PER_LINE, language)
            : catalog.formatted(MarkupTextMessage.SPREAD_PARAGRAPH, language, paragraph.location().lineCount());
    }

    private static boolean separated(Paragraph paragraph) {
        List<Sentence> sentences = paragraph.sentences();
        return sentences.size() >= RUN
            && paragraph.location().lineCount() == sentences.size()
            && lineEach(paragraph, sentences);
    }

    /*
     * Each sentence stands on a line of its own in the paragraph's own file.
     */
    private static boolean lineEach(Paragraph paragraph, List<Sentence> sentences) {
        return sentences.stream().allMatch(
            sentence -> sentence.span().path().equals(paragraph.span().path()) && singleLine(sentence)
        ) && sentences.stream().map(sentence -> sentence.span().startLine()).distinct().count() == sentences.size();
    }

    private static boolean singleLine(Sentence sentence) {
        return sentence.span().startLine() == sentence.span().endLine()
            && ENDING.matcher(FootnoteMarkup.blanked(sentence.text())).find();
    }
}
