package eu.ciechanowiec.adocent.wording;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.term.FixedWording;
import eu.ciechanowiec.adocent.facts.term.LocatorWord;
import eu.ciechanowiec.adocent.notation.LegalLocator;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Shared recognition grammar for locator language and archived-location checks.
 *
 * @param pattern  the compiled recognition grammar
 * @param keywords the concept identified by each keyword capture group
 */
public record LocatorForm(Pattern pattern, Map<String, FixedWording> keywords) {

    /**
     * One line or a range of lines.
     */
    public static final LocatorForm LINE = new LocatorForm(
        span(LocatorWord.LINE, LocatorWord.LINES), spanWords(LocatorWord.LINE, LocatorWord.LINES)
    );

    /**
     * One page or a range of pages.
     */
    public static final LocatorForm PAGE = new LocatorForm(
        span(LocatorWord.PAGE, LocatorWord.PAGES), spanWords(LocatorWord.PAGE, LocatorWord.PAGES)
    );

    /**
     * A section number or exact section name.
     */
    public static final LocatorForm SECTION = new LocatorForm(
        "^(?:(?<file>.+), )?(?<sectionWord>" + word(LocatorWord.SECTION) + ") (?<name>.+)$",
        Map.of("sectionWord", LocatorWord.SECTION)
    );

    /**
     * A worksheet followed by rows or a cell.
     */
    public static final LocatorForm SHEET = new LocatorForm(
        sheet(), Map.of(
            "sheetWord", LocatorWord.SHEET, "rowWord", LocatorWord.ROW,
            "rowsWord", LocatorWord.ROWS, "cellWord", LocatorWord.CELL
        )
    );

    private static final Pattern BARE_SECTION = Pattern.compile(
        "(?![\"'`\\p{Pi}\\p{Pf}\\p{Ps}\\p{Pe}\\s]).*(?<![\"'`\\p{Pi}\\p{Pf}\\p{Ps}\\p{Pe}\\s])", Pattern.DOTALL
    );

    /**
     * Copies the keyword identities so that the grammar remains immutable.
     */
    public LocatorForm {
        keywords = Map.copyOf(keywords);
    }

    private LocatorForm(String pattern, Map<String, FixedWording> keywords) {
        this(Pattern.compile(pattern), keywords);
    }

    /**
     * Gives the recognized locator families.
     *
     * @return all forms
     */
    public static List<LocatorForm> values() {
        return List.of(LINE, PAGE, SECTION, SHEET);
    }

    /**
     * Reads keywords only when one locator family determines their role.
     *
     * @param locator the original locator
     * @return the unambiguous keywords, preserving literal file and section names
     */
    public static List<LocatorToken> read(String locator) {
        Optional<LegalLocator> act = LegalLocator.read(locator);
        if (act.isPresent()) {
            return act.orElseThrow().units().stream().map(
                unit -> new LocatorToken(
                    new WrittenTerm(
                        WordingCatalog.carried().find(List.of(LocatorWord.values()), unit.unit().keyword())
                            .map(FixedWording.class::cast).orElseThrow(), unit.unit().keyword()
                    ), unit.match().start("label")
                )
            ).toList();
        }
        return ordinary(locator);
    }

    private static List<LocatorToken> ordinary(String locator) {
        List<LocatorToken> sheet = SHEET.tokens(locator);
        if (!sheet.isEmpty()) {
            return sheet;
        }
        List<List<LocatorToken>> matches = Stream.of(LINE, PAGE, SECTION).map(form -> form.tokens(locator))
            .filter(words -> !words.isEmpty()).toList();
        return matches.size() == 1 ? matches.getFirst() : List.of();
    }

    /**
     * Gives the shared exact grammar with the existing address capture groups.
     *
     * @return the compiled pattern
     */
    @Override
    public Pattern pattern() {
        return this.pattern;
    }

    /**
     * Reads only the controlled keywords of a complete recognized locator.
     *
     * @param locator the locator as written
     * @return its keywords and their original offsets
     */
    public List<LocatorToken> tokens(String locator) {
        String stripped = locator.strip();
        Matcher match = this.pattern.matcher(stripped);
        if (!match.matches()) {
            return List.of();
        }
        boolean invalidSection = this.equals(SECTION) && !bareSectionName(match.group("name"));
        return invalidSection ? List.of() : this.tokens(match, locator.indexOf(stripped));
    }

    private List<LocatorToken> tokens(Matcher match, int beginning) {
        return this.keywords.entrySet().stream().flatMap(
            entry -> Optional.ofNullable(match.group(entry.getKey())).map(
                value -> new LocatorToken(
                    new WrittenTerm(entry.getValue(), value), beginning + match.start(entry.getKey())
                )
            ).stream()
        ).sorted(Comparator.comparingInt(LocatorToken::offset)).toList();
    }

    /**
     * Recognizes the unquoted section names shared with archive location checks.
     *
     * @param name the written name
     * @return whether the name has no surrounding quotation, bracket or whitespace
     */
    public static boolean bareSectionName(String name) {
        return BARE_SECTION.matcher(name).matches();
    }

    private static String word(FixedWording term) {
        return Arrays.stream(Language.values()).map(language -> WordingCatalog.carried().text(term, language))
            .distinct().map(Pattern::quote).collect(Collectors.joining("|", "(?:", ")"));
    }

    private static String span(FixedWording singular, FixedWording plural) {
        return "^(?:(?<file>.+), )?(?:(?<singleWord>" + word(singular) + ") (?<line>[0-9]+)"
            + "|(?<pluralWord>" + word(plural) + ") (?<from>[0-9]+)-(?<to>[0-9]+))$";
    }

    private static Map<String, FixedWording> spanWords(FixedWording singular, FixedWording plural) {
        return Map.of("singleWord", singular, "pluralWord", plural);
    }

    private static String sheet() {
        return "^(?<sheetWord>" + word(LocatorWord.SHEET) + ") (?<sheet>[^\\s\"'`](?:.*[^\\s\"'`])?), "
            + "(?:(?<rowWord>" + word(LocatorWord.ROW) + ") (?<row>[0-9]+)"
            + "|(?<rowsWord>" + word(LocatorWord.ROWS) + ") (?<from>[0-9]+)-(?<to>[0-9]+)"
            + "|(?<cellWord>" + word(LocatorWord.CELL) + ") (?<column>[A-Z]+)(?<at>[0-9]+))$";
    }
}
