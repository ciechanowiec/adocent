package eu.ciechanowiec.adocent.rule.markup.character;

import eu.ciechanowiec.adocent.document.bibliography.SourceField;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.source.AuthoredCharacters;
import java.util.List;
import java.util.function.BiFunction;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Every source line of a document beside its author-written view, and every source field that has no
 * line of its own.
 *
 * <p>A notation the renderer turns into a typographic character is matched in the original line, so
 * masked syntax cannot invent it, and kept only where the author-written view at the same position
 * still holds it as wording.
 *
 * @param parsed the document with its original source positions
 */
record AuthoredLines(ParsedDocument parsed) {

    /**
     * Reads each located line and each unlocated source field once.
     *
     * @param located the findings on one original line, given its author-written view
     * @param owned   the findings on one unlocated source field, given the author-written reading
     * @return the findings of both kinds, each reported once
     */
    List<Finding> findings(
        BiFunction<SourceLine, String, Stream<Finding>> located,
        BiFunction<SourceField, AuthoredCharacters, Stream<Finding>> owned
    ) {
        AuthoredCharacters wording = new AuthoredCharacters(this.parsed());
        DocumentSource authored = wording.source();
        DocumentSource original = this.parsed().document().source();
        Stream<Finding> lines = IntStream.rangeClosed(1, authored.count()).boxed()
            .flatMap(number -> located.apply(original.at(number), authored.at(number).text()));
        Stream<Finding> fields = wording.unlocated().stream().flatMap(field -> owned.apply(field, wording));
        return Stream.concat(lines, fields).distinct().toList();
    }
}
