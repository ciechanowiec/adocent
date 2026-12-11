package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/**
 * Capitalized Polish short names, scoped to terminology and heading case alone.
 *
 * <p>Only capitalized occurrences are protected. Ordinary lowercase homographs remain ordinary words
 * and cannot borrow the defined name's frequency or capitalization.
 *
 * @param names direct parenthesized definitions from authored prose
 */
public record DefinedTerms(List<String> names) {

    private static final Pattern DIRECT = Pattern.compile("(?U)\\((?<short>" + DefinitionSyntax.NAME + ")\\)");

    private static final Pattern WORD = Pattern.compile(
        "(?U)(?<![\\p{L}\\p{M}\\p{N}_])\\p{L}[\\p{L}\\p{M}-]*(?![\\p{L}\\p{M}\\p{N}_-])"
    );

    /**
     * Retains an immutable inventory.
     */
    public DefinedTerms {
        names = List.copyOf(names);
    }

    @Override
    public List<String> names() {
        return List.copyOf(this.names);
    }

    /**
     * Reads definitions without interpreting protected material or joining independent prose owners.
     *
     * @param parsed the document to read
     * @return its Polish definitions, or an empty inventory for another language
     */
    public static DefinedTerms of(ParsedDocument parsed) {
        List<String> found = parsed.document().language() == Language.POLISH
            ? LegalReferenceWording.in(parsed).stream().flatMap(
                wording -> DIRECT.matcher(wording.text()).results()
                    .filter(match -> DefinitionSyntax.outsideQuotation(wording.text(), match))
                    .filter(match -> DefinitionSyntax.afterName(wording.text(), match.start()))
                    .map(match -> match.group("short"))
                    .filter(name -> name.codePoints().anyMatch(Character::isLowerCase))
            ).distinct().toList() : List.of();
        return new DefinedTerms(found);
    }

    /**
     * Blanks exact names and their dictionary inflections at their existing character positions.
     *
     * @param text the wording used only by a terminology or heading check
     * @return the same-length wording without capitalized defined names
     */
    public String masked(String text) {
        StringBuilder result = new StringBuilder(text);
        List<MatchResult> words = WORD.matcher(text).results().toList();
        for (String name : this.names()) {
            List<String> parts = WORD.matcher(name).results().map(MatchResult::group).toList();
            IntStream.rangeClosed(0, words.size() - parts.size())
                .filter(at -> matches(text, words.subList(at, at + parts.size()), parts))
                .forEach(
                    at -> result.replace(
                        words.get(at).start(), words.get(at + parts.size() - 1).end(),
                        " ".repeat(words.get(at + parts.size() - 1).end() - words.get(at).start())
                    )
                );
        }
        return result.toString();
    }

    private static boolean matches(String text, List<MatchResult> words, List<String> parts) {
        boolean connected = IntStream.range(1, words.size()).allMatch(
            at -> text.substring(words.get(at - 1).end(), words.get(at).start()).matches("(?U)\\s+")
        );
        return connected && IntStream.range(0, words.size()).allMatch(
            at -> sameForm(words.get(at).group(), parts.get(at))
        );
    }

    private static boolean sameForm(String written, String defined) {
        return DefinitionInflections.casing(written).equals(DefinitionInflections.casing(defined))
            && DefinitionInflections.lemmas(written).stream().anyMatch(DefinitionInflections.lemmas(defined)::contains);
    }
}
