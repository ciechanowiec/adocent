package eu.ciechanowiec.adocent.document.engine;

import eu.ciechanowiec.adocent.document.inline.MacroBody;
import java.util.List;
import java.util.Map;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * What the footnotes of a document print besides the text written in them.
 *
 * <p>A named note is printed again in full wherever it is marked again, and a reference to a source prints the
 * label of the source rather than its anchor.
 *
 * @param texts  the text each name was given where it was first written with one
 * @param labels the label a reference to each anchor prints
 */
record FootnoteTexts(Map<String, String> texts, Map<String, String> labels) {

    private static final Pattern LABELED = Pattern.compile("\\[\\[([^],]+),\\s*([^]]+)]]");

    private static final Pattern REFERENCE = Pattern.compile("<<([^>,]+)>>");

    private static final Pattern NAMED = Pattern.compile("(?U)footnote:([\\w-]+)\\[(?!])");

    FootnoteTexts {
        texts = Map.copyOf(texts);
        labels = Map.copyOf(labels);
    }

    /**
     * Reads the notes and the labels of a document.
     *
     * @param lines the expanded sources
     * @return the texts and the labels, the first one written for each name
     */
    static FootnoteTexts in(List<String> lines) {
        return new FootnoteTexts(
            lines.stream().flatMap(line -> NAMED.matcher(line).results().map(match -> named(line, match)))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (first, _) -> first)),
            lines.stream().flatMap(line -> LABELED.matcher(line).results())
                .collect(Collectors.toMap(match -> match.group(1), match -> match.group(2), (first, _) -> first))
        );
    }

    /**
     * Gives the text one note prints.
     *
     * @param name    the name of the note, empty for a note without one
     * @param written the text written in the note, empty where a named note is marked again
     * @return the text, with the label of each source it refers to
     */
    String printed(String name, String written) {
        String text = written.isEmpty() ? this.texts().getOrDefault(name, written) : written;
        return REFERENCE.matcher(text).replaceAll(
            reference -> Matcher.quoteReplacement(this.labels().getOrDefault(reference.group(1), reference.group(1)))
        );
    }

    private static Map.Entry<String, String> named(String line, MatchResult match) {
        int end = new MacroBody(line, match.end()).end().orElse(line.length());
        return Map.entry(match.group(1), line.substring(match.end(), end));
    }
}
