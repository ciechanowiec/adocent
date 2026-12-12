package eu.ciechanowiec.adocent.convert.docx.numbering;

import eu.ciechanowiec.adocent.convert.docx.wordml.DocxArchive;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Embedded companion faces that Word Online can also reach when drawing automatic numbering.
 *
 * <p>Word Online registers an embedded text face with an {@code _EmbeddedFont} suffix, but omits that
 * name from the font choices of list markers. A companion face with that name makes the same glyphs
 * available to desktop readers too. Only companions actually embedded by the reference are selected.
 * An ordinary custom reference keeps its own font declarations.
 *
 * @param archive the document carrying the font table and theme
 */
record FontAliases(DocxArchive archive) {

    private static final List<String> SCRIPTS = List.of("ascii", "hAnsi", "eastAsia", "cs");

    private static final Pattern THEME = Pattern.compile("^(major|minor)(Ascii|HAnsi|EastAsia|Bidi)$");

    private static final Map<String, String> THEME_SCRIPTS = Map.of("EastAsia", "ea", "Bidi", "cs");

    private static final int NAME_LIMIT = 31;

    /**
     * Selects embedded companion faces for the script declarations that have them.
     *
     * @param fonts the run-font element
     * @return the element with supported aliases, or the unchanged original
     */
    String applied(String fonts) {
        String result = fonts;
        for (String script : SCRIPTS) {
            result = this.script(result, script);
        }
        return result;
    }

    private String script(String fonts, String script) {
        String theme = "cs".equals(script) ? "cstheme" : script + "Theme";
        Optional<String> reference = attribute(fonts, theme);
        Optional<String> family = reference.isPresent()
            ? reference.flatMap(this::themed) : attribute(fonts, script);
        return family.flatMap(this::embedded)
            .map(alias -> replaced(fonts, script, theme, alias)).orElse(fonts);
    }

    private Optional<String> themed(String reference) {
        return THEME.matcher(reference).results().findFirst().flatMap(this::face);
    }

    private Optional<String> face(MatchResult reference) {
        String group = reference.group(1);
        String kind = THEME_SCRIPTS.getOrDefault(reference.group(2), "latin");
        Pattern section = Pattern.compile(
            "(?U)<a:%sFont\\b[^>]*>(.*?)</a:%sFont>".formatted(group, group),
            Pattern.DOTALL
        );
        Pattern face = Pattern.compile("(?U)<a:%s\\b[^>]*typeface=\"([^\"]+)\"".formatted(kind));
        return section.matcher(this.archive().text("word/theme/theme1.xml")).results()
            .flatMap(match -> face.matcher(match.group(1)).results())
            .map(match -> match.group(1)).findFirst();
    }

    private Optional<String> embedded(String family) {
        String alias = family + "_EmbeddedFont";
        Pattern font = Pattern.compile(
            "(?U)<w:font\\b[^>]*w:name=\"" + Pattern.quote(alias) + "\"[^>]*>(.*?)</w:font>",
            Pattern.DOTALL
        );
        return font.matcher(this.archive().text("word/fontTable.xml")).results()
            .filter(match -> alias.length() <= NAME_LIMIT && match.group(1).contains("<w:embed"))
            .map(_ -> alias).findFirst();
    }

    private static Optional<String> attribute(String fonts, String name) {
        return Pattern.compile("(?U)\\bw:" + name + "=\"([^\"]*)\"").matcher(fonts).results()
            .map(match -> match.group(1)).findFirst();
    }

    private static String replaced(String fonts, String script, String theme, String alias) {
        String stripped = fonts.replaceAll("\\s+w:" + script + "=\"[^\"]*\"", "")
            .replaceAll("\\s+w:" + theme + "=\"[^\"]*\"", "");
        return stripped.replaceFirst("\\s*/>$", Matcher.quoteReplacement(" w:" + script + "=\"" + alias + "\" />"));
    }
}
