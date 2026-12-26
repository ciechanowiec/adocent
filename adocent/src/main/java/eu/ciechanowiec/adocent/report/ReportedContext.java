package eu.ciechanowiec.adocent.report;

import eu.ciechanowiec.adocent.facts.Language;
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import tools.jackson.databind.JsonNode;

/**
 * What a lint run read and ran, read back from what the run answered with.
 *
 * <p>The context is written as one line under the verdict, so a reader of a report that found
 * nothing still learns what was looked at. Every part of the line is a field of the answer, and a
 * part the run has nothing to say about is left out rather than written as a zero.
 *
 * @param language  the label of the language the document was read in
 * @param rules     how many distinct rules were selected for the document language
 * @param words     how many words the body sentences write
 * @param sentences how many body sentences the document holds
 * @param pages     about how many pages the document takes once printed
 */
public record ReportedContext(
    String language, int rules, int words, int sentences, int pages
) {

    private static final String SEPARATOR = " · ";

    static ReportedContext of(JsonNode answer) {
        return new ReportedContext(
            JsonAnswer.text(answer, "language"),
            JsonAnswer.number(answer, "rules"),
            JsonAnswer.number(answer, "words"),
            JsonAnswer.number(answer, "sentences"),
            JsonAnswer.number(answer, "pages")
        );
    }

    /**
     * Writes the context as the line a report shows under its verdict.
     *
     * @return the language, the rules, the prose and the pages, in that order
     */
    public String written() {
        return Stream.of(
            Optional.of(this.named()),
            Optional.of(new Counted(this.rules(), "applied rule").written()),
            Optional.of(this.prose()).filter(_ -> this.sentences() > 0),
            Optional.of("about %s".formatted(new Counted(this.pages(), "printed page").written()))
        ).flatMap(Optional::stream).collect(Collectors.joining(SEPARATOR));
    }

    /*
     * The label is what the answer carries, and the name is what a reader reads. A label adocent does
     * not know is written as it came rather than dropped, since the answer said it.
     */
    private String named() {
        return Arrays.stream(Language.values())
            .filter(known -> known.label().equals(this.language()))
            .map(known -> known.name().charAt(0) + known.name().substring(1).toLowerCase(Locale.ROOT))
            .findFirst()
            .orElse(this.language());
    }

    private String prose() {
        return "%s in %s".formatted(
            new Counted(this.words(), "word").written(), new Counted(this.sentences(), "sentence").written()
        );
    }
}
