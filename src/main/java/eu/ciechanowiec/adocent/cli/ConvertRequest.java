package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.config.ConfiguredConversion;
import eu.ciechanowiec.adocent.config.ConversionProfile;
import eu.ciechanowiec.adocent.container.ContainerCommand;
import eu.ciechanowiec.adocent.convert.ConversionRun;
import eu.ciechanowiec.adocent.convert.OutputFormat;
import eu.ciechanowiec.adocent.host.ConfigurationFile;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.host.ShownPath;
import eu.ciechanowiec.adocent.report.ConversionReport;
import eu.ciechanowiec.adocent.report.Decoration;
import eu.ciechanowiec.adocent.report.Elapsed;
import eu.ciechanowiec.adocent.report.ProducedFile;
import eu.ciechanowiec.adocent.report.Progress;
import eu.ciechanowiec.adocent.rule.ProjectRuleSet;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Turn one document into every requested output format.
 *
 * <p>What a conversion produces are files rather than text, so it answers with nothing at all and the
 * report is written from the files themselves. That is also why the report is written on the side of
 * the container boundary the files can be read from as the person sees them, which is the host, both
 * when the host performed the conversion and when it handed a DOCX conversion to the image.
 *
 * @param document the document to convert
 * @param formats  the requested output formats, each named at most once
 * @param shown    how the report names the document and its output files to the person who asked
 */
public record ConvertRequest(SafePath document, Set<OutputFormat> formats, ShownPath shown)
                            implements CommandRequest {

    private static final String SEPARATOR = ", ";

    public ConvertRequest {
        formats = Set.copyOf(formats);
    }

    /**
     * Reads the formats as they were written on the command line.
     *
     * <p>Naming the same format twice changes nothing, because the formats become a set.
     *
     * @param document the document to convert
     * @param written  the values given to the format option
     * @param shown    how the report names the document and its output files
     * @return the request naming the document and the distinct formats
     * @throws FailedRunException when a written value names no output format
     */
    public static ConvertRequest of(SafePath document, Collection<String> written, ShownPath shown) {
        Set<OutputFormat> formats = written.stream()
            .map(OutputFormat::named)
            .collect(Collectors.toCollection(() -> EnumSet.noneOf(OutputFormat.class)));
        return new ConvertRequest(document, formats, shown);
    }

    @Override
    public Set<OutputFormat> formats() {
        return Set.copyOf(this.formats);
    }

    /*
     * A conversion performed where it was asked for draws its report as soon as the files are written.
     * Inside the image the report goes into the answer the container hands back, which the host
     * discards for a report of its own drawn from the same files.
     */
    @Override
    public ExitCode performedIn(ProjectEnvironment environment) {
        this.converted(environment);
        environment.write(this.presented("", environment.elapsed(), environment.decoration()));
        return ExitCode.COMPLETED;
    }

    /*
     * The conversion is drawn over by the progress of the run, as it is while the runtime image performs
     * it. The progress is taken back before the report is written, so the report starts on a line of
     * its own, and a conversion that stops the run takes it back as well, so its diagnostic is never
     * drawn over.
     */
    private void converted(ProjectEnvironment environment) {
        try (Progress _ = environment.progress(this.label())) {
            new ConversionRun(ProjectRuleSet.of(environment.workingDirectory()), this.document())
                .produced(this.formats());
        }
    }

    /*
     * The answer of a conversion is discarded rather than read, because a conversion has none. What
     * the report is written from are the files the run wrote, named the way the specification names
     * them and measured where they can be measured.
     */
    @Override
    public String presented(String produced, Elapsed elapsed, Decoration decoration) {
        return new ConversionReport(this.name(), this.written(), elapsed).text(decoration);
    }

    /*
     * Only a DOCX export needs a tool the image installs, which is Pandoc. HTML and PDF are produced by
     * libraries the JAR carries, so a request without DOCX is performed where it was asked for. A
     * request naming DOCX beside other formats crosses whole, so
     * that one run produces every format in the order the formats are declared and stops at the first
     * that fails, as a run on either side does.
     */
    @Override
    public Optional<ContainerCommand> containerCommand() {
        if (!this.formats().contains(OutputFormat.DOCX)) {
            return Optional.empty();
        }
        return Optional.of(
            new ContainerCommand(CommandGrammar.CONVERT, List.of(this.document()), this.requested())
        );
    }

    @Override
    public String description() {
        return "%s %s to %s".formatted(CommandGrammar.CONVERT, this.document().value(), this.labels());
    }

    @Override
    public String label() {
        return "Converting %s into %s".formatted(this.name(), this.labels());
    }

    /*
     * The files without a conversion profile come first and those of each profile follow in the order
     * the configuration file declares the profiles, which is the order the run wrote them in. A
     * conversion that finished read the configuration file successfully, so reading it again here
     * names the same profiles.
     */
    private List<ProducedFile> written() {
        Path input = this.document().value();
        return Stream.concat(Stream.of(""), this.suffixes())
            .flatMap(suffix -> this.ordered().map(format -> input.resolveSibling(format.filename(input, suffix))))
            .map(file -> new ProducedFile(this.shown().of(file), sized(file)))
            .toList();
    }

    private Stream<String> suffixes() {
        ProjectRepository repository = ProjectRepository.requiredAt(this.document().value());
        return new ConfiguredConversion(new ConfigurationFile(repository).parsed()).profiles().stream()
            .map(ConversionProfile::suffix);
    }

    /*
     * A size that cannot be read is left out rather than guessed at. A conversion that finished wrote
     * every file it names, and one that did not never reaches a report at all, so the only reader
     * this spares is one whose file was taken away between the conversion and the report.
     */
    private static OptionalLong sized(Path file) {
        try {
            return OptionalLong.of(Files.size(file));
        } catch (IOException _) {
            return OptionalLong.empty();
        }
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

    private List<String> requested() {
        return this.ordered()
            .flatMap(format -> Stream.of(CommandGrammar.FORMAT_OPTION, format.label()))
            .toList();
    }
}
