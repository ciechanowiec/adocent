package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.document.AuthorWording;
import eu.ciechanowiec.adocent.document.QuotationLines;
import eu.ciechanowiec.adocent.document.SourceFragment;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.notation.LegalSourceCatalog;
import eu.ciechanowiec.adocent.rule.citation.CitationReading;
import eu.ciechanowiec.adocent.rule.citation.CitedFootnote;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Court report-series and database numbers are omitted from authored source references in either language.
 *
 * @param parsed the document whose evidence remains protected
 */
record RulingReferences(ParsedDocument parsed) {

    List<Finding> findings() {
        DocumentSource source = this.parsed().document().source();
        if (source.count() == 0) {
            return List.of();
        }
        AuthorWording author = new AuthorWording(this.parsed());
        SourceFragment fragment = new SourceFragment(
            source, 1, 1, source.count(), source.at(source.count()).text().length()
        );
        Stream<Finding> body = found(fragment, author.text(), 0);
        Stream<Finding> notes = new CitationReading(this.parsed()).footnotes().stream()
            .filter(note -> !note.reuse())
            .filter(note -> !new QuotationLines(source).lines().contains(position(note)))
            .flatMap(note -> note(note, author));
        return Stream.concat(body, notes).distinct().toList();
    }

    private static int position(CitedFootnote note) {
        return Math.toIntExact(
            note.source().raw().substring(0, note.start()).chars()
                .filter(character -> character == '\n').count()
        ) + 1;
    }

    private static Stream<Finding> note(CitedFootnote note, AuthorWording author) {
        if (!note.citation()) {
            return found(note.source(), author.inline(note.body()), note.bodyStart());
        }
        return note.items().stream().filter(item -> item.locator().isPresent()).flatMap(
            item -> found(
                note.source(), author.inline(item.locator().orElseThrow()), item.locatorOffset().orElseThrow()
            )
        );
    }

    private static Stream<Finding> found(SourceFragment source, CharSequence wording, int offset) {
        return LegalSourceCatalog.rulingReferences().matcher(wording).results().map(
            match -> new Finding(
                source.spanOf(offset + match.start(), offset + match.end()),
                "Omit the ruling database number or report-series reference; cite its source record", Optional.empty()
            )
        );
    }
}
