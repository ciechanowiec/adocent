package eu.ciechanowiec.adocent.rule.structure.fragment;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.DocumentCheck;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureReading;
import java.util.List;
import java.util.stream.IntStream;

/**
 * Rejects a document that does not close with the required HTML footer.
 *
 * <p>The footer carries the script that builds the table of contents of the rendered document, and
 * it runs over the document it stands at the end of, so it belongs after the last section and it
 * belongs there once. Blank lines below it change nothing a reader sees, so the footer is matched
 * against the last written lines of the document rather than against its very last line.
 *
 * @param configuration the effective configuration of the run, which carries the fragment
 */
record HtmlFooter(EffectiveConfiguration configuration) implements DocumentCheck {

    private static final String KEY = "htmlFooter";

    private static final int ABSENT = -1;

    @Override
    public RuleId id() {
        return StructureReading.rule("HTMLFooter");
    }

    @Override
    public List<Finding> findings(Document document) {
        List<String> fragment = new FragmentLines(this.configuration()).of(KEY);
        FragmentBlock block = new FragmentBlock(document.source(), fragment);
        return fragment.isEmpty()
            ? List.of()
            : new RequiredFragment(block, KEY, document.language()).defects(tail(block), block.last());
    }

    private static int tail(FragmentBlock block) {
        List<String> written = block.written();
        int last = IntStream.range(0, written.size())
            .filter(at -> !written.get(at).isBlank())
            .max()
            .orElse(ABSENT);
        return last + 1 - block.lines().size();
    }
}
