package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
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
 * does, so it stays allowed. A byte order mark opening the file is not text, so it is not reported.
 * The rule reads every source line, a listing included, and reports a line once, at its first such
 * character.
 */
record NoBreakSpace() implements BuiltInCheck {

    /*
     * Named by code point because a source file here carries no character outside ASCII and writes
     * no escape for one either. A space is replaced by an ordinary space, and a character with no
     * width of its own is deleted.
     */
    private static final Map<Integer, Hidden> HIDDEN = Map.of(
        0xA0, new Hidden("no-break space", true),
        0x202F, new Hidden("narrow no-break space", true),
        0x2009, new Hidden("thin space", true),
        0x2007, new Hidden("figure space", true),
        0x200B, new Hidden("zero-width space", false),
        0x200C, new Hidden("zero-width non-joiner", false),
        0x200D, new Hidden("zero-width joiner", false),
        0x2060, new Hidden("word joiner", false),
        0xFEFF, new Hidden("byte order mark", false),
        0xAD, new Hidden("soft hyphen", false)
    );

    private static final int BYTE_ORDER_MARK = 0xFEFF;

    @Override
    public RuleId id() {
        return MarkupReading.rule("NoBreakSpace");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return parsed.document().source().lines().stream().flatMap(NoBreakSpace::on).toList();
    }

    private static Stream<Finding> on(SourceLine line) {
        String text = line.text();
        return IntStream.range(0, text.length())
            .filter(index -> !opensFile(line, index, text.charAt(index)))
            .boxed()
            .flatMap(index -> hidden(text.charAt(index)).map(found -> found.found(line, index)).stream())
            .limit(1);
    }

    private static Optional<Hidden> hidden(char character) {
        return Optional.ofNullable(HIDDEN.get((int) character));
    }

    private static boolean opensFile(SourceLine line, int index, char character) {
        return character == BYTE_ORDER_MARK && line.number() == 1 && index == 0;
    }

    /**
     * One character the source doesn't show.
     *
     * @param name  what the character is called
     * @param space whether the character stands for a space rather than for nothing
     */
    private record Hidden(String name, boolean space) {

        Finding found(SourceLine line, int index) {
            String advice = this.space()
                ? "type an ordinary space, or write '{nbsp}' where the line must not break, as in '200{nbsp}nm'"
                : "delete it";
            return new Finding(
                new SourceSpan(line.path(), line.number(), index + 1, line.number(), index + 1),
                "Raw %s, which the source doesn't show; %s".formatted(this.name(), advice),
                Optional.of(this.space() ? " " : "")
            );
        }
    }
}
