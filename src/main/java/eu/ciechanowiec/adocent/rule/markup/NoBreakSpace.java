package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Rejects a raw no-break space in the source.
 *
 * <p>A no-break space looks like an ordinary space in an editor, so nothing in the source shows it.
 * Most of them are left over from text copied out of a web page, and they join what the writer
 * meant to separate: the checks read two sentences as one, and a word beside the space as a part of
 * its neighbor. The narrow no-break space hides in the same way. The {@code {nbsp}} attribute
 * keeps a line from breaking and shows that it does, so it stays allowed. The rule reads every
 * source line, a listing included, and reports a line once, at its first raw no-break space.
 */
record NoBreakSpace() implements BuiltInCheck {

    /*
     * Named by code point because a source file here carries no character outside ASCII and writes
     * no escape for one either.
     */
    private static final int NO_BREAK = 0xA0;

    private static final int NARROW_NO_BREAK = 0x202F;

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
            .filter(index -> text.charAt(index) == NO_BREAK || text.charAt(index) == NARROW_NO_BREAK)
            .limit(1)
            .mapToObj(
                index -> new Finding(
                    new SourceSpan(line.path(), line.number(), index + 1, line.number(), index + 1),
                    "Raw %s, which the source doesn't show; type an ordinary space, or write '{nbsp}' where the "
                        .formatted(text.charAt(index) == NO_BREAK ? "no-break space" : "narrow no-break space")
                        + "line must not break, as in '200{nbsp}nm'",
                    Optional.of(" ")
                )
            );
    }
}
