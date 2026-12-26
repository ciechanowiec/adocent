package eu.ciechanowiec.adocent.convert.docx.code;

import eu.ciechanowiec.adocent.convert.docx.wordml.WordRun;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * The effective font of uniformly styled DOCX code, resolved from the reference document.
 *
 * <p>The supported monospaced faces have fixed ASCII advances. Conservative advances avoid loading
 * host fonts, which could substitute different faces on the exporting machine. Unknown faces and
 * mixed sizes are left alone rather than measured using a font the document does not request.
 *
 * @param xml the styles part
 */
public record CodeStyles(String xml) {

    private static final Pattern STYLES = Pattern.compile(
        "(?U)<w:style\\b[^>]*w:styleId=\"([^\"]+)\"[^>]*>(.*?)</w:style>", Pattern.DOTALL
    );

    private static final Pattern PARENT = Pattern.compile("(?U)<w:basedOn\\b[^>]*w:val=\"([^\"]+)\"");

    private static final Pattern RUN_STYLE = Pattern.compile("(?U)<w:rStyle\\b[^>]*w:val=\"([^\"]+)\"");

    private static final Pattern SIZE = Pattern.compile("(?U)<w:sz\\b[^>]*w:val=\"(\\d+)\"");

    private static final Pattern FONT = Pattern.compile("(?U)<w:rFonts\\b[^>]*w:ascii=\"([^\"]+)\"");

    private static final Pattern DEFAULTS = Pattern.compile("<w:docDefaults>.*?</w:docDefaults>", Pattern.DOTALL);

    /*
     * Advances in thousandths of an em. Source Code Pro is the face the reference
     * document sets verbatim text in, and is measured from the carried font file
     * rather than estimated. The other three are kept because a document may be
     * exported against a reference document of its own that names one of them.
     */
    private static final Map<String, Integer> ADVANCES = Map.of(
        "Source Code Pro", 600, "Consolas", 560, "Courier New", 610, "Liberation Mono", 610
    );

    /**
     * Resolves the common font of all text runs of one code paragraph.
     *
     * @param paragraph the paragraph to measure
     * @return the common measurable font, or nothing when its layout is unsupported
     */
    Optional<CodeFont> font(String paragraph) {
        Map<String, String> styles = STYLES.matcher(this.xml()).results()
            .collect(Collectors.toMap(style -> style.group(1), style -> style.group(2), (_, last) -> last));
        String defaults = DEFAULTS.matcher(this.xml()).results().map(MatchResult::group).findFirst().orElse("");
        String base = inherited("SourceCode", styles, new HashSet<>()) + defaults;
        List<Optional<CodeFont>> fonts = WordRun.runs().matcher(paragraph).results()
            .filter(run -> run.group().contains("<w:t"))
            .map(run -> resolved(run.group(), base, styles)).toList();
        return fonts.isEmpty() || fonts.stream().distinct().count() != 1 ? Optional.empty() : fonts.getFirst();
    }

    private static Optional<CodeFont> resolved(String run, String base, Map<String, String> styles) {
        String character = RUN_STYLE.matcher(run).results().findFirst()
            .map(style -> inherited(style.group(1), styles, new HashSet<>())).orElse("");
        String cascade = run + character + base;
        Matcher size = SIZE.matcher(cascade);
        Matcher font = FONT.matcher(cascade);
        if (!size.find() || !font.find()) {
            return Optional.empty();
        }
        int halfPoints = Integer.parseInt(size.group(1));
        return Optional.ofNullable(ADVANCES.get(font.group(1))).filter(_ -> halfPoints > 0)
            .map(advance -> new CodeFont(font.group(1), halfPoints, advance));
    }

    private static String inherited(String name, Map<String, String> styles, Set<String> visited) {
        if (!visited.add(name)) {
            return "";
        }
        String style = styles.getOrDefault(name, "");
        return style + PARENT.matcher(style).results().findFirst()
            .map(parent -> inherited(parent.group(1), styles, visited)).orElse("");
    }
}
