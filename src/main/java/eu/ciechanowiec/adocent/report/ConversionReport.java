package eu.ciechanowiec.adocent.report;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * What a conversion shows the person who asked for it.
 *
 * <p>A conversion answers with nothing at all in machine form, because what it produces are files
 * rather than text. The report is therefore written from the files themselves: each is named where the
 * conversion wrote it, beside the size that says it holds a document rather than an empty shell.
 *
 * @param document the document the conversion was asked about
 * @param produced the files the conversion wrote, ordered by conversion profile and then by output format
 * @param elapsed  how long the run took
 */
public record ConversionReport(String document, List<ProducedFile> produced, Elapsed elapsed) {

    private static final String INDENT = "  ";

    private static final String BREAK = "\n";

    private static final String NOTHING = "";

    private static final String FILE = "output file";

    /**
     * Copies the files so that a report states the files it was written from.
     */
    public ConversionReport {
        produced = List.copyOf(produced);
    }

    @Override
    public List<ProducedFile> produced() {
        return List.copyOf(this.produced);
    }

    /**
     * Writes the report.
     *
     * @param decoration how the stream the report goes to is written
     * @return the whole report, without a line break at its end
     */
    public String text(Decoration decoration) {
        return Stream.of(this.files(decoration), Stream.of(NOTHING), this.summary(decoration))
            .flatMap(lines -> lines)
            .collect(Collectors.joining(BREAK));
    }

    private Stream<String> files(Decoration decoration) {
        Column name = Column.of(this.produced().stream().map(ProducedFile::name));
        return this.produced().stream().map(file -> written(decoration, name, file));
    }

    /*
     * A file whose size could not be read is named and left at that, rather than being padded out to
     * a column holding nothing. What would follow the padding is the end of the line.
     */
    private static String written(Decoration decoration, Column column, ProducedFile file) {
        String named = INDENT + decoration.succeeded() + decoration.bold(file.name());
        return file.size().isEmpty()
            ? named
            : named + column.filler(file.name()) + decoration.faint(file.size());
    }

    private Stream<String> summary(Decoration decoration) {
        String stated = "Converted %s into %s".formatted(
            this.document(), new Counted(this.produced().size(), FILE).written()
        );
        return Stream.of(
            decoration.succeeded() + decoration.green(stated),
            decoration.faint(INDENT + "Conversion took %s".formatted(this.elapsed().written()))
        );
    }
}
