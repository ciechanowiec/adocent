package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.config.ConfiguredConversion;
import eu.ciechanowiec.adocent.config.ConversionProfile;
import eu.ciechanowiec.adocent.convert.OutputFormat;
import eu.ciechanowiec.adocent.convert.OutputPlacement;
import eu.ciechanowiec.adocent.host.ConfigurationFile;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.host.ShownPath;
import eu.ciechanowiec.adocent.report.ProducedFile;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.OptionalLong;
import java.util.stream.Stream;

/**
 * The files a finished conversion of one document wrote, as its report lists them.
 *
 * @param document  the converted document
 * @param placement where the files went
 * @param shown     how the report names the files to the person who asked
 */
record ConvertedFiles(SafePath document, OutputPlacement placement, ShownPath shown) {

    /**
     * Lists the files written for the given formats.
     *
     * <p>The files without a conversion profile come first and those of each profile follow in the
     * order the configuration file declares the profiles, which is the order the run wrote them in.
     * A conversion that finished read the configuration file successfully, so reading it again here
     * names the same profiles.
     *
     * @param formats the converted formats, in the order each group of files lists them
     * @return each file with its size where the size can be read
     */
    List<ProducedFile> listed(List<OutputFormat> formats) {
        Path input = this.document().value();
        return Stream.concat(Stream.of(""), this.suffixes())
            .flatMap(suffix -> formats.stream().map(format -> format.filename(input, suffix)))
            .map(filename -> this.placement().of(input, filename))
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
}
