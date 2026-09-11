package eu.ciechanowiec.adocent.rule.convention;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.DocumentSource;
import eu.ciechanowiec.adocent.api.SourceLine;
import eu.ciechanowiec.adocent.document.AuthorWording;
import eu.ciechanowiec.adocent.document.SourceFragment;
import eu.ciechanowiec.adocent.document.VerbatimRegions;
import eu.ciechanowiec.adocent.rule.source.SourceDateFields;
import eu.ciechanowiec.adocent.rule.wording.DateNotation;
import java.util.HashSet;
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
        DocumentSource masked = new AuthorWording(original).masked();
        Set<SourceLine> fields = SourceDateFields.prose(this.document());
        Set<Integer> quotes = quotations(original);
        List<String> titles = this.titles();
        DocumentSource wording = new DocumentSource(
            IntStream.rangeClosed(1, original.count())
                .mapToObj(index -> line(original.at(index), masked.at(index), fields, quotes.contains(index), titles))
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

    /*
     * A quote may use an underscore fence, an open block, or a single paragraph. These exclusions
     * belong to the date rule; other wording rules retain their existing view of quoted prose.
     */
    private static Set<Integer> quotations(DocumentSource source) {
        Set<Integer> quoted = new HashSet<>(new VerbatimRegions(source, Set.of('_')).lines());
        Set<Integer> literals = new VerbatimRegions(source).lines();
        for (int index = 1; index < source.count(); index += 1) {
            if (!literals.contains(index) && source.at(index).text().strip().matches("\\[quote(?:,.*)?]")) {
                int first = index + 1;
                String delimiter = source.at(first).text().strip();
                boolean fenced = delimiter.equals("--") || delimiter.matches("_{4,}");
                int start = fenced ? first + 1 : first;
                for (int line = start; line <= source.count(); line += 1) {
                    String lineText = source.at(line).text().strip();
                    if (fenced ? lineText.equals(delimiter) : lineText.isEmpty()) {
                        break;
                    }
                    quoted.add(line);
                }
            }
        }
        return Set.copyOf(quoted);
    }

    private static SourceLine line(
        SourceLine original, SourceLine masked, Set<SourceLine> fields, boolean quote, List<String> titles
    ) {
        String text = fields.contains(original)
            ? new AuthorWording(new DocumentSource(List.of(original))).masked().at(1).text()
            : masked.text();
        if (quote) {
            text = " ".repeat(text.length());
        }
        for (String title : titles) {
            text = text.replace(title, " ".repeat(title.length()));
        }
        return new SourceLine(original.path(), original.number(), text);
    }
}
