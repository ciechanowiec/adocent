package eu.ciechanowiec.adocent.rule.source.act;

import eu.ciechanowiec.adocent.document.prose.SentenceBoundaries;
import eu.ciechanowiec.adocent.facts.Language;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Sentence spans only where the supported language segmenters agree on every boundary.
 *
 * <p>The archive's language is not inferred from the citing document. Agreement avoids assigning
 * different sentence numbers to one source merely because an English or Polish author cites it.
 * A source span with nested units is not flattened into one sentence sequence.
 * Every whitespace character becomes one space for segmentation, preserving original offsets.
 *
 * @param text the readable source body
 */
record ActSentences(String text) {

    private static final Pattern WHITESPACE = Pattern.compile("\\s", Pattern.UNICODE_CHARACTER_CLASS);

    List<ActUnit> within(ActUnit parent) {
        String body = WHITESPACE.matcher(this.text().substring(parent.content(), parent.end())).replaceAll(" ");
        List<String> english = SentenceBoundaries.in(body, Language.ENGLISH);
        List<String> polish = SentenceBoundaries.in(body, Language.POLISH);
        return english.equals(polish) ? this.spans(parent, english) : List.of();
    }

    private List<ActUnit> spans(ActUnit parent, List<String> sentences) {
        List<ActUnit> found = new ArrayList<>();
        int cursor = parent.content();
        int number = 0;
        for (String sentence : sentences) {
            int length = sentence.length();
            if (!sentence.isBlank()) {
                number += 1;
                List<ActLabel> path = Stream.concat(
                    parent.path().stream(), Stream.of(ActLabel.of("zd.", Integer.toString(number)))
                ).toList();
                found.add(new ActUnit(path, cursor, cursor + length, cursor));
            }
            cursor += length;
        }
        return List.copyOf(found);
    }
}
