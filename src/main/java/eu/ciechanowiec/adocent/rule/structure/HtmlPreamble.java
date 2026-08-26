package eu.ciechanowiec.adocent.rule.structure;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.api.SourceLine;
import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/**
 * Rejects a document that does not open its body with the required HTML preamble.
 *
 * <p>The preamble carries the stylesheet the rendered document is read with, so it belongs at the
 * first block of the body, before any wording, and it belongs there once. A document that writes it
 * lower down, or twice, renders its opening pages unstyled, which is why a copy standing anywhere
 * else is a defect of its own rather than a second complaint about the same one.
 *
 * @param configuration the effective configuration of the run, which carries the fragment
 */
record HtmlPreamble(EffectiveConfiguration configuration) implements BuiltInCheck {

    private static final String KEY = "htmlPreamble";

    private static final String COMMENT = "//";

    private static final int TITLE = 1;

    private static final Pattern ATTRIBUTE = Pattern.compile("^:!?[\\p{Alnum}_][^:]*:");

    @Override
    public RuleId id() {
        return StructureReading.rule("HTMLPreamble");
    }

    @Override
    public List<Finding> findings(Document document) {
        List<String> fragment = new FragmentLines(this.configuration()).of(KEY);
        List<StructureLine> lines = new StructureReading(document).lines();
        FragmentBlock block = new FragmentBlock(document.source(), fragment);
        int start = body(lines);
        return fragment.isEmpty()
            ? List.of()
            : new RequiredFragment(block, KEY).defects(start, opening(lines, block, start));
    }

    private static SourceLine opening(List<StructureLine> lines, FragmentBlock block, int start) {
        return start >= 0 && start < lines.size() ? lines.get(start).written() : block.last();
    }

    private static int body(List<StructureLine> lines) {
        return IntStream.range(0, lines.size())
            .filter(at -> !lines.get(at).token().isEmpty())
            .filter(at -> !lines.get(at).token().startsWith(COMMENT))
            .filter(at -> !ATTRIBUTE.matcher(lines.get(at).token()).find())
            .filter(at -> lines.get(at).heading().filter(level -> level == TITLE).isEmpty())
            .findFirst()
            .orElse(lines.size());
    }
}
