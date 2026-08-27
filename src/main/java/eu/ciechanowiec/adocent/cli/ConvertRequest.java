package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.container.ContainerCommand;
import eu.ciechanowiec.adocent.convert.ConversionRun;
import eu.ciechanowiec.adocent.convert.OutputFormat;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.rule.ProjectRuleSet;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Turn one document into every requested output format.
 *
 * @param document the document to convert
 * @param formats  the requested output formats, each named at most once
 */
public record ConvertRequest(SafePath document, Set<OutputFormat> formats)
                            implements CommandRequest {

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
     * @return the request naming the document and the distinct formats
     * @throws FailedRunException when a written value names no output format
     */
    public static ConvertRequest of(SafePath document, Collection<String> written) {
        Set<OutputFormat> formats = written.stream()
            .map(OutputFormat::named)
            .collect(Collectors.toCollection(() -> EnumSet.noneOf(OutputFormat.class)));
        return new ConvertRequest(document, formats);
    }

    @Override
    public Set<OutputFormat> formats() {
        return Set.copyOf(this.formats);
    }

    @Override
    public ExitCode performedIn(ProjectEnvironment environment) {
        new ConversionRun(ProjectRuleSet.of(environment.workingDirectory()), this.document())
            .produced(this.formats());
        return ExitCode.COMPLETED;
    }

    @Override
    public Optional<ContainerCommand> containerCommand() {
        return Optional.of(
            new ContainerCommand(CommandGrammar.CONVERT, List.of(this.document()), this.written())
        );
    }

    @Override
    public String description() {
        String requested = this.formats().stream()
            .sorted(Comparator.comparing(OutputFormat::label))
            .map(OutputFormat::label)
            .collect(Collectors.joining(", "));
        return "%s %s to %s".formatted(CommandGrammar.CONVERT, this.document().value(), requested);
    }

    /*
     * The formats are written back in one order rather than in the order they were read, because the
     * request holds them as a set and naming the same format twice changes nothing.
     */
    private List<String> written() {
        return this.formats().stream()
            .sorted(Comparator.comparing(OutputFormat::label))
            .flatMap(format -> Stream.of(CommandGrammar.FORMAT_OPTION, format.label()))
            .toList();
    }
}
