package eu.ciechanowiec.adocent.rule.markup.character;

import eu.ciechanowiec.adocent.document.bibliography.SourceField;
import eu.ciechanowiec.adocent.document.wording.QuotationWording;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.message.CommonMessage;
import eu.ciechanowiec.adocent.facts.message.MarkupCharacterMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.source.AuthoredCharacters;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.stream.Stream;

/**
 * Authored AsciiDoc quotation marks and apostrophes, which the renderer prints as curly ones.
 *
 * <p>A quote character written beside a backtick, as in {@code "`word`"}, {@code '`word`'} or
 * {@code patients`'}, renders as a curly quotation mark or apostrophe, so the notation writes the
 * character the straight mark replaces. Each mark is read where {@link QuotationWording} pairs it,
 * and it is reported only where the author-written view keeps its quote character, which leaves
 * code, quote blocks, passthroughs and protected quotations alone, as for a typed curly mark. Both
 * quote characters of a quotation have to be visible, because a link target can hide one of them,
 * and a quotation whose opening quote character is escaped is not notation: the renderer prints its
 * quote characters, and its backticks then hold a monospaced span.
 *
 * @param vocabulary the exact declared names whose characters are preserved
 */
record CurlyNotation(Vocabulary vocabulary) {

    private static final String STRAIGHT_APOSTROPHE = "'";

    private static final char QUOTE = '\'';

    private static final char ESCAPE = '\\';

    private static final int WIDTH = 2;

    /**
     * Finds every AsciiDoc quotation mark and apostrophe the document writes as wording.
     *
     * @param parsed the document with its original source positions
     * @return one finding per mark, spanning its two source characters
     */
    List<Finding> found(ParsedDocument parsed) {
        Language language = parsed.document().language();
        return new AuthoredLines(parsed).findings(
            (line, authored) -> this.on(line, authored, language),
            (field, wording) -> this.owned(field, wording, language)
        );
    }

    private Stream<Finding> on(SourceLine line, String authored, Language language) {
        return this.marks(line.text(), authored, language).map(
            mark -> new Finding(
                new SourceSpan(line.path(), line.number(), mark.start() + 1, line.number(), mark.start() + WIDTH),
                mark.message(), Optional.of(mark.replacement())
            )
        );
    }

    private Stream<Finding> owned(SourceField field, AuthoredCharacters wording, Language language) {
        return this.marks(field.value(), wording.inline(field.value()), language).map(Mark::message).distinct()
            .map(
                message -> Finding.at(
                    field.line(), WordingCatalog.carried().formatted(
                        CommonMessage.FIELD, language, field.key(), message
                    )
                )
            );
    }

    private Stream<Mark> marks(String original, String authored, Language language) {
        String apostrophe = WordingCatalog.carried().text(MarkupCharacterMessage.NOTATION_APOSTROPHE, language);
        Stream<Mark> quoted = QuotationWording.quotations(original)
            .filter(quotation -> !escaped(original, quotation.start()))
            .filter(quotation -> both(authored, quotation))
            .flatMap(quotation -> pair(original, quotation, language));
        Stream<Mark> apostrophes = QuotationWording.apostrophes(original)
            .filter(written -> shown(authored, written.start(), QUOTE))
            .map(written -> new Mark(written.start(), apostrophe, STRAIGHT_APOSTROPHE));
        return Stream.concat(quoted, apostrophes)
            .filter(mark -> this.vocabulary().outsideName(original, mark.start(), mark.start() + WIDTH));
    }

    private static Stream<Mark> pair(String original, MatchResult quotation, Language language) {
        String straight = quotation.group(1);
        int closing = quotation.end() - WIDTH;
        return Stream.of(quotation.start(), closing).map(
            start -> new Mark(
                start, WordingCatalog.carried().formatted(
                    MarkupCharacterMessage.NOTATION_QUOTE, language, original.substring(start, start + WIDTH)
                ), straight
            )
        );
    }

    private static boolean both(String authored, MatchResult quotation) {
        char quote = quotation.group(1).charAt(0);
        return shown(authored, quotation.start(), quote) && shown(authored, quotation.end() - 1, quote);
    }

    /*
     * The author-written view keeps the quote character of an AsciiDoc quotation mark where it is
     * wording, and reads an apostrophe as one quote character in place of its backtick.
     */
    private static boolean shown(String authored, int at, char quote) {
        return at < authored.length() && authored.charAt(at) == quote;
    }

    private static boolean escaped(String original, int at) {
        return at > 0 && original.charAt(at - 1) == ESCAPE;
    }

    private record Mark(int start, String message, String replacement) {
    }
}
