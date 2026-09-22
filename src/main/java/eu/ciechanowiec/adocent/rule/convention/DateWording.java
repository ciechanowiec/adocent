package eu.ciechanowiec.adocent.rule.convention;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.DocumentSource;
import eu.ciechanowiec.adocent.api.SourceLine;
import eu.ciechanowiec.adocent.document.AuthorWording;
import eu.ciechanowiec.adocent.document.QuotationLines;
import eu.ciechanowiec.adocent.document.SourceFragment;
import eu.ciechanowiec.adocent.rule.source.SourceDateFields;
import eu.ciechanowiec.adocent.rule.wording.DateNotation;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Dates written for readers, with exact quotations and source titles left out.
 *
 * @param document the document whose wording is read
 */
record DateWording(Document document) {

    /**
     * Keeps the source geometry while restoring only the bibliography fields this rule owns.
     *
     * @return a source fragment whose offsets still identify the author's original text
     */
    SourceFragment fragment() {
        DocumentSource original = this.document().source();
        DocumentSource masked = new AuthorWording(this.document()).masked();
        Set<SourceLine> fields = SourceDateFields.prose(this.document());
        Set<Integer> quotes = new QuotationLines(original).lines();
        List<String> titles = this.titles();
        DocumentSource wording = new DocumentSource(
            IntStream.rangeClosed(1, original.count())
                .mapToObj(
                    index -> quotes.contains(index) ? blank(original.at(index))
                        : this.line(original.at(index), masked.at(index), fields, titles)
                )
                .toList()
        );
        return new SourceFragment(wording, 1, 1, wording.count(), wording.at(wording.count()).text().length());
    }

    private List<String> titles() {
        return this.document().markup().bibliography().stream()
            .flatMap(entry -> Stream.of(entry.label(), entry.fields().getOrDefault("Title", "")))
            .filter(title -> !title.isBlank())
            .filter(
                title -> DateNotation.defects(title, this.document().language()).stream()
                    .anyMatch(match -> match.start() > 0 || match.end() < title.length())
            )
            .distinct()
            .sorted((left, right) -> Integer.compare(right.length(), left.length()))
            .toList();
    }

    private static SourceLine blank(SourceLine original) {
        return new SourceLine(original.path(), original.number(), " ".repeat(original.text().length()));
    }

    private SourceLine line(
        SourceLine original, SourceLine masked, Set<SourceLine> fields, List<String> titles
    ) {
        SourceLine selected = fields.contains(original)
            ? new SourceLine(
                original.path(), original.number(), new AuthorWording(this.document()).inline(original.text())
            )
            : masked;
        String text = selected.text();
        for (String title : titles) {
            text = text.replace(title, " ".repeat(title.length()));
        }
        return new SourceLine(original.path(), original.number(), text);
    }
}
