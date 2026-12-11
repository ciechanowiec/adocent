package eu.ciechanowiec.adocent.rule.wording;

import eu.ciechanowiec.adocent.document.inline.AnchorIdentifier;
import eu.ciechanowiec.adocent.document.inline.CrossReference;
import eu.ciechanowiec.adocent.document.inline.CrossReferences;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * The labels of links to a defined name, which write that name in the case its author chose.
 *
 * <p>A link label usually names its target in the case of that target, such as the title case of a
 * section heading, so its capitals say nothing about the prose. A definition introduced by an inline
 * anchor directly before an italic name, as in {@code [[budget]]_Approved Budget_}, is a target whose
 * label shows the defined name instead, and a defined name keeps the capitals its definition gives it.
 * A label standing after a lowercase word in the middle of a sentence therefore writes the capitals of
 * the name by choice, as {@code Regulaminu} does in {@code przestrzegać xref:#regulamin[Regulaminu]}.
 *
 * @param parsed the document whose prose links its definitions
 */
record DefinitionLabels(ParsedDocument parsed) {

    private static final Pattern DEFINITION = Pattern.compile(
        "(?<!\\\\)\\[\\[(" + AnchorIdentifier.TOKEN + ")]]_[\\p{L}\\p{M}]"
    );

    private static final Pattern WORD = Pattern.compile("\\p{L}[\\p{L}\\p{M}'-]*");

    private static final Pattern AFTER_LOWERCASE = Pattern.compile("(?<![\\p{L}\\p{M}])\\p{Ll}[\\p{L}\\p{M}'-]*\\s+$");

    private static final String SPACE = " ";

    /**
     * Gives the names the labels of links to definitions write with a chosen capital.
     *
     * @param lines the document's lines, masked down to their wording
     * @return each capitalized run of words such a label opens with
     */
    Stream<String> names(List<WordedLine> lines) {
        List<SourceLine> source = this.parsed().document().source().lines();
        Set<String> defined = source.stream()
            .flatMap(line -> DEFINITION.matcher(line.text()).results().map(match -> match.group(1)))
            .collect(Collectors.toUnmodifiableSet());
        Map<String, String> written = source.stream()
            .collect(Collectors.toMap(DefinitionLabels::place, SourceLine::text, (first, _) -> first));
        return defined.isEmpty() ? Stream.empty() : lines.stream().flatMap(
            line -> new CrossReferences(written.getOrDefault(place(line.masked()), "")).all().stream()
                .filter(CrossReference::local)
                .filter(reference -> defined.contains(reference.identifier()))
                .flatMap(reference -> label(line.wording(), reference).stream())
        );
    }

    private static List<String> label(String wording, CrossReference reference) {
        int closing = reference.end() - (reference.macro() ? 1 : 2);
        int opening = closing - reference.text().length();
        boolean placed = opening >= 0 && closing <= wording.length() && reference.supplied().isPresent();
        boolean chosen = placed && AFTER_LOWERCASE.matcher(wording.substring(0, reference.start())).find();
        return chosen ? capitalized(wording.substring(0, closing), opening) : List.of();
    }

    private static List<String> capitalized(String wording, int opening) {
        List<MatchResult> words = WORD.matcher(wording).region(opening, wording.length()).results().toList();
        int until = IntStream.range(0, words.size()).filter(index -> ends(wording, words, index)).findFirst()
            .orElse(words.size());
        return until == 0 ? List.of() : List.of(
            wording.substring(words.getFirst().start(), words.get(until - 1).end())
        );
    }

    private static boolean ends(String wording, List<MatchResult> words, int index) {
        boolean separated = index > 0
            && !SPACE.equals(wording.substring(words.get(index - 1).end(), words.get(index).start()));
        return separated || !HeadingCase.capitalized(words.get(index).group());
    }

    private static String place(SourceLine line) {
        return line.path() + ":" + line.number();
    }
}
