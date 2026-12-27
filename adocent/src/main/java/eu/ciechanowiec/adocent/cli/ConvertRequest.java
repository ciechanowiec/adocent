package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.convert.ConversionRun;
import eu.ciechanowiec.adocent.convert.OutputFormat;
import eu.ciechanowiec.adocent.convert.OutputPlacement;
import eu.ciechanowiec.adocent.convert.pdf.StyledEngine;
import eu.ciechanowiec.adocent.document.engine.RubyRuntime;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.host.ShownPath;
import eu.ciechanowiec.adocent.report.ConversionReport;
import eu.ciechanowiec.adocent.report.Decoration;
import eu.ciechanowiec.adocent.report.Elapsed;
import eu.ciechanowiec.adocent.report.Progress;
import eu.ciechanowiec.adocent.rule.ProjectRuleSet;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Turn one document into every requested output format.
 *
 * <p>What a conversion produces are files rather than text, so the report is written from the files
 * themselves, once every requested format has been written in one run.
 *
 * @param document  the document to convert
 * @param formats   the requested output formats, each named at most once
 * @param placement where the output files go
 * @param shown     how the report names the document and its output files to the person who asked
 */
public record ConvertRequest(
    SafePath document, Set<OutputFormat> formats, OutputPlacement placement, ShownPath shown
) implements CommandRequest {

    private static final String SEPARATOR = ", ";

    public ConvertRequest {
        formats = Set.copyOf(formats);
    }

    /**
     * Reads the formats as they were written on the command line.
     *
     * <p>Naming the same format twice changes nothing, because the formats become a set.
     *
     * @param document  the document to convert
     * @param written   the values given to the format option
     * @param placement where the output files go
     * @param shown     how the report names the document and its output files
     * @return the request naming the document and the distinct formats
     * @throws FailedRunException when a written value names no output format
     */
    public static ConvertRequest of(
        SafePath document, Collection<String> written, OutputPlacement placement, ShownPath shown
    ) {
        Set<OutputFormat> formats = written.stream()
            .map(OutputFormat::named)
            .collect(Collectors.toCollection(() -> EnumSet.noneOf(OutputFormat.class)));
        return new ConvertRequest(document, formats, placement, shown);
    }

    @Override
    public Set<OutputFormat> formats() {
        return Set.copyOf(this.formats);
    }

    @Override
    public ExitCode performedIn(ProjectEnvironment environment) {
        RubyRuntime.startingAhead();
        if (this.formats().contains(OutputFormat.PDF)) {
            StyledEngine.startingAhead();
        }
        this.converted(environment);
        environment.write(this.reported(environment.elapsed(), environment.decoration()));
        return ExitCode.COMPLETED;
    }

    /*
     * The conversion is drawn over by the progress of the run. The progress is taken back before the
     * report is written, so the report starts on a line of its own, and a conversion that stops the run
     * takes it back as well, so its diagnostic is never drawn over.
     */
    private void converted(ProjectEnvironment environment) {
        try (Progress _ = environment.progress(this.label())) {
            new ConversionRun(ProjectRuleSet.of(this.document().value()), this.document())
                .produced(this.formats(), this.placement());
        }
    }

    /**
     * Writes the report of the conversion from the files the run wrote, named the way the specification
     * names them and measured where they can be measured.
     *
     * @param elapsed    how long the run took
     * @param decoration whether the report is decorated for a terminal
     * @return the report
     */
    public String reported(Elapsed elapsed, Decoration decoration) {
        return new ConversionReport(
            this.name(), new ConvertedFiles(this.document(), this.placement(), this.shown()).listed(
                this.ordered().toList()
            ), elapsed
        ).text(decoration);
    }

    @Override
    public Optional<ProjectRepository> project(Path workingDirectory) {
        return ProjectRepository.discoveredFrom(this.document().value());
    }

    @Override
    public String description() {
        return "%s %s to %s".formatted(CommandGrammar.CONVERT, this.document().value(), this.labels());
    }

    @Override
    public String label() {
        return "Converting %s into %s".formatted(this.name(), this.labels());
    }

    private String name() {
        return this.shown().of(this.document().value());
    }

    private String labels() {
        return this.ordered().map(OutputFormat::label).collect(Collectors.joining(SEPARATOR));
    }

    /*
     * The formats are written back in one order rather than in the order they were read, because the
     * request holds them as a set and naming the same format twice changes nothing.
     */
    private Stream<OutputFormat> ordered() {
        return this.formats().stream().sorted(Comparator.comparing(OutputFormat::label));
    }
}
