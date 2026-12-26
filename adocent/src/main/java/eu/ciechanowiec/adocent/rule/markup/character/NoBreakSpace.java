package eu.ciechanowiec.adocent.rule.markup.character;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.message.MarkupCharacterMessage;
import eu.ciechanowiec.adocent.facts.message.MarkupSpaceMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Rejects a raw no-break space, and every other character the source doesn't show, in the source.
 *
 * <p>A no-break space looks like an ordinary space in an editor, so nothing in the source shows it.
 * Most of them are left over from text copied out of a web page, and they join what the writer
 * meant to separate: the checks read two sentences as one, and a word beside the space as a part of
 * its neighbor. The narrow no-break space, the thin space and the figure space hide in the same way.
 * A zero-width space, a zero-width joiner or non-joiner, a word joiner, a byte order mark inside the
 * text and a soft hyphen show nothing at all, yet they split or join the word they stand in for every
 * check and every search. The {@code {nbsp}} attribute keeps a line from breaking and shows that it
 * does, so it stays allowed. A byte order mark opening a file is taken off when the file is read, so
 * the rule never meets it. The rule reads every source line, a listing included, and reports a line
 * once, at its first such character.
 */
record NoBreakSpace() implements BuiltInCheck {

    /*
     * Named by code point because a source file here carries no character outside ASCII and writes
     * no escape for one either. A space is replaced by an ordinary space, and a character with no
     * width of its own is deleted.
     */
    private static final Map<Integer, Hidden> HIDDEN = Map.of(
        0xA0, new Hidden(MarkupSpaceMessage.NO_BREAK_SPACE, true),
        0x202F, new Hidden(MarkupSpaceMessage.NARROW_NO_BREAK_SPACE, true),
        0x2009, new Hidden(MarkupSpaceMessage.THIN_SPACE, true),
        0x2007, new Hidden(MarkupSpaceMessage.FIGURE_SPACE, true),
        0x200B, new Hidden(MarkupSpaceMessage.ZERO_WIDTH_SPACE, false),
        0x200C, new Hidden(MarkupSpaceMessage.ZERO_WIDTH_NON_JOINER, false),
        0x200D, new Hidden(MarkupSpaceMessage.ZERO_WIDTH_JOINER, false),
        0x2060, new Hidden(MarkupSpaceMessage.WORD_JOINER, false),
        0xFEFF, new Hidden(MarkupSpaceMessage.BYTE_ORDER_MARK, false),
        0xAD, new Hidden(MarkupSpaceMessage.SOFT_HYPHEN, false)
    );

    @Override
    public RuleId id() {
        return MarkupReading.rule("NoBreakSpace");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Language language = parsed.document().language();
        return parsed.document().source().lines().stream().flatMap(line -> on(line, language)).toList();
    }

    private static Stream<Finding> on(SourceLine line, Language language) {
        String text = line.text();
        return IntStream.range(0, text.length())
            .boxed()
            .flatMap(index -> hidden(text.charAt(index)).map(found -> found.found(line, index, language)).stream())
            .limit(1);
    }

    private static Optional<Hidden> hidden(char character) {
        return Optional.ofNullable(HIDDEN.get((int) character));
    }

    /**
     * One character the source doesn't show.
     *
     * @param name  what the character is called
     * @param space whether the character stands for a space rather than for nothing
     */
    private record Hidden(MarkupSpaceMessage name, boolean space) {

        Finding found(SourceLine line, int index, Language language) {
            WordingCatalog catalog = WordingCatalog.carried();
            String advice = catalog.text(
                this.space() ? MarkupCharacterMessage.TYPE_SPACE : MarkupCharacterMessage.DELETE, language
            );
            return new Finding(
                new SourceSpan(line.path(), line.number(), index + 1, line.number(), index + 1),
                catalog.formatted(MarkupCharacterMessage.HIDDEN, language, catalog.text(this.name(), language), advice),
                Optional.of(this.space() ? " " : "")
            );
        }
    }
}
