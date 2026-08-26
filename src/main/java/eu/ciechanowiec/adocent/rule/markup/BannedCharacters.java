package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.SourceLine;
import eu.ciechanowiec.adocent.api.SourceSpan;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * A set of characters no source line may carry, each with what to write instead.
 *
 * <p>A character rule judges wording rather than notation, so it reads the author-written wording
 * view: a banned character standing inside a URL, an attribute value or a listing block is part of
 * something the author did not write as prose, and swapping it there would break what it is part of.
 * Every finding names the replacement, because for these rules the repair is mechanical.
 *
 * @param swaps   the banned characters, each mapped to what is written in its place
 * @param message what a rule says about a character it found
 */
record BannedCharacters(Map<String, String> swaps, String message) {

    /**
     * Copies the swaps so that the set stays the set the rule declared.
     */
    BannedCharacters {
        swaps = Map.copyOf(swaps);
    }

    /**
     * Finds every banned character the document writes as wording.
     *
     * @param document the document to read
     * @return one finding for each banned character, at the column it stands in
     */
    List<Finding> found(Document document) {
        return new MarkupReading(document).wording()
            .lines()
            .stream()
            .flatMap(this::on)
            .toList();
    }

    private Stream<Finding> on(SourceLine line) {
        String text = line.text();
        return IntStream.range(0, text.length())
            .boxed()
            .flatMap(index -> this.finding(line, text.substring(index, index + 1), index).stream());
    }

    private Optional<Finding> finding(SourceLine line, String banned, int index) {
        return Optional.ofNullable(this.swaps().get(banned)).map(
            swap -> new Finding(
                new SourceSpan(line.path(), line.number(), index + 1, line.number(), index + 1),
                this.message().formatted(banned),
                Optional.of(swap)
            )
        );
    }
}
