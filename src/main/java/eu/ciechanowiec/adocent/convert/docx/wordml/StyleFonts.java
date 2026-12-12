package eu.ciechanowiec.adocent.convert.docx.wordml;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * The effective fonts a reference document assigns to a paragraph style.
 *
 * <p>Numbering symbols have their own run properties. Copying the effective font declaration there
 * avoids relying on a reader to inherit the heading font for a symbol. Theme references remain
 * references to the document's theme, and each script follows the nearest declaration in the style
 * chain, so a custom reference document retains its own fonts.
 *
 * @param xml the styles part
 */
public record StyleFonts(String xml) {

    private static final Pattern STYLES = Pattern.compile(
        "(?U)<w:style\\b[^>]*w:styleId=\"([^\"]+)\"[^>]*>(.*?)</w:style>", Pattern.DOTALL
    );

    private static final Pattern PARENT = Pattern.compile("(?U)<w:basedOn\\b[^>]*w:val=\"([^\"]+)\"");

    private static final Pattern DEFAULTS = Pattern.compile("<w:docDefaults>.*?</w:docDefaults>", Pattern.DOTALL);

    private static final Pattern FONTS = Pattern.compile("(?U)<w:rFonts\\b[^>]*>");

    private static final List<String> SCRIPTS = List.of("ascii", "hAnsi", "eastAsia", "cs");

    /**
     * Gives the font declaration for one style, including inherited script choices.
     *
     * @param name the paragraph style identifier
     * @return the run-font element, or empty text when the reference declares no font
     */
    public String of(String name) {
        Map<String, String> styles = STYLES.matcher(this.xml()).results()
            .collect(Collectors.toMap(style -> style.group(1), style -> style.group(2), (_, last) -> last));
        String defaults = DEFAULTS.matcher(this.xml()).results().map(MatchResult::group).findFirst().orElse("");
        String cascade = inherited(name, styles, new HashSet<>()) + defaults;
        List<String> fonts = FONTS.matcher(cascade).results().map(MatchResult::group).toList();
        String attributes = SCRIPTS.stream().map(script -> declaration(script, fonts))
            .filter(attribute -> !attribute.isEmpty()).collect(Collectors.joining(" "));
        return attributes.isEmpty() ? "" : "<w:rFonts " + attributes + " />";
    }

    private static String declaration(String script, List<String> fonts) {
        String theme = "cs".equals(script) ? "cstheme" : script + "Theme";
        return fonts.stream()
            .map(font -> attribute(font, theme).or(() -> attribute(font, script)))
            .flatMap(Optional::stream).findFirst().orElse("");
    }

    private static Optional<String> attribute(String font, String name) {
        return Pattern.compile("(?U)\\bw:" + name + "=\"[^\"]*\"").matcher(font).results()
            .map(MatchResult::group).findFirst();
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
