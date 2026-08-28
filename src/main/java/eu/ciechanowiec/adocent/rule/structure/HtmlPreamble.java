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
 * <p>The body begins after the attribute list, and a conditional whose brackets hold an attribute
 * entry declares an attribute rather than opening the body. A preamble rendered under a condition
 * has to stand below the line defining the attribute that condition reads, so counting that line as
 * wording would place the preamble in the body it introduces.
 *
 * @param configuration the effective configuration of the run, which carries the fragment
 */
record HtmlPreamble(EffectiveConfiguration configuration) implements BuiltInCheck {

    private static final String KEY = "htmlPreamble";

    private static final String COMMENT = "//";

    private static final int TITLE = 1;

    private static final Pattern ATTRIBUTE = Pattern.compile("^:!?[\\p{Alnum}_][^:]*:");

    private static final Pattern CONDITIONAL_ATTRIBUTE
        = Pattern.compile("^ifn?def::[^\\[]*\\[:[^\\[\\]]*]$");

    private static final Pattern BLOCK_ATTRIBUTES = Pattern.compile("^\\[.*]$");

    private static final int NO_TITLE = -1;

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
        int title = title(lines);
        return IntStream.range(0, lines.size())
            .filter(at -> !above(lines.get(at), at <= title))
            .findFirst()
            .orElse(lines.size());
    }

    /*
     * A line stands above the body when it says nothing on its own account, when it is the title, or
     * when it is an attribute list styling that title. The header is read for what it holds rather
     * than for what it lacks, so each kind of line is named once.
     */
    private static boolean above(StructureLine line, boolean styling) {
        return preface(line.token())
            || styles(line.token(), styling)
            || line.heading().filter(level -> level == TITLE).isPresent();
    }

    /*
     * Only an attribute list written above the title styles that title, so the answer rests on where
     * the list stands as much as on what it says.
     */
    private static boolean styles(String token, boolean above) {
        return above && BLOCK_ATTRIBUTES.matcher(token).matches();
    }

    /*
     * A blank line, a comment, an attribute entry and a conditional declaring one all stand in the
     * document without saying anything the document reads as wording.
     */
    private static boolean preface(String token) {
        return token.isEmpty()
            || token.startsWith(COMMENT)
            || ATTRIBUTE.matcher(token).find()
            || CONDITIONAL_ATTRIBUTE.matcher(token).matches();
    }

    /*
     * An attribute list standing above the title styles the title rather than opening the body,
     * which a list standing below the header does. Where the title is written is what tells the two
     * apart, so a document with no title keeps every attribute list it writes in its body.
     */
    private static int title(List<StructureLine> lines) {
        return IntStream.range(0, lines.size())
            .filter(at -> lines.get(at).heading().filter(level -> level == TITLE).isPresent())
            .findFirst()
            .orElse(NO_TITLE);
    }
}
