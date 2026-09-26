package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.document.SourceField;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.rule.source.AuthoredCharacters;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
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
     * @param parsed     the document to read
     * @param vocabulary the declared names whose exact characters are preserved
     * @return one finding for each banned character, at the column it stands in
     */
    List<Finding> found(ParsedDocument parsed, Vocabulary vocabulary) {
        Document document = parsed.document();
        AuthoredCharacters wording = new AuthoredCharacters(parsed);
        DocumentSource authored = wording.source();
        Stream<Finding> located = IntStream.rangeClosed(1, authored.count()).boxed()
            .flatMap(number -> this.on(authored.at(number), document.source().at(number).text(), vocabulary));
        Stream<Finding> owned = wording.unlocated().stream().flatMap(field -> this.owned(field, vocabulary, wording));
        return Stream.concat(located, owned).distinct().toList();
    }

    private Stream<Finding> owned(SourceField field, Vocabulary vocabulary, AuthoredCharacters wording) {
        String authored = wording.inline(field.value());
        return IntStream.range(0, authored.length())
            .filter(index -> this.swaps().containsKey(authored.substring(index, index + 1)))
            .filter(index -> vocabulary.outsideName(field.value(), index, index + 1))
            .mapToObj(index -> authored.substring(index, index + 1)).distinct()
            .filter(this.swaps()::containsKey)
            .map(
                character -> Finding.at(
                    field.line(), "Field '" + field.key() + "': "
                        + this.message().formatted(character)
                )
            );
    }

    private Stream<Finding> on(SourceLine line, String written, Vocabulary vocabulary) {
        String text = line.text();
        return IntStream.range(0, text.length())
            .boxed()
            .filter(index -> this.swaps().containsKey(text.substring(index, index + 1)))
            .filter(index -> vocabulary.outsideName(written, index, index + 1))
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
