package eu.ciechanowiec.adocent.convert.rendering;

import eu.ciechanowiec.adocent.config.ConfiguredConversion;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * The theme, the fonts, the extension and the reference document one conversion run is styled by.
 *
 * <p>Each resource is either the one the adocent archive carries or the one the project configured in
 * its place, and the choice is made here so that no converter has to know a resource was configured at
 * all. The configuration file was checked for path safety when it was read, which leaves this the
 * place where a configured resource is read for what it is: the specification defers that to
 * conversion time, because a configuration file stays valid while the file it names is being written.
 *
 * <p>The font directories are the one exception to replacement. A configured directory is searched
 * before the carried one rather than instead of it, so a project adding a font keeps the fallback
 * faces the carried theme is written against.
 *
 * @param repository the project repository a configured path is resolved inside
 * @param configured what the configuration file names
 */
public record ConversionResources(
    ProjectRepository repository, ConfiguredConversion configured
) {

    private static final String THEME_SUFFIX = ".yml";

    /**
     * Gives the theme the conversion is styled by.
     *
     * @return the configured theme, or the carried one when none is configured
     */
    public Path theme() {
        return this.configured().theme()
            .map(this::resolved)
            .map(ConversionResources::readable)
            .map(ConversionResources::named)
            .orElseGet(StagedResources::theme);
    }

    /**
     * Gives the directory a theme names another theme from.
     *
     * <p>It is the directory the carried theme stands in, whichever theme the conversion reads, so
     * that a configured theme extends the carried one by naming it and inherits the house style
     * rather than restating it. The directory a configured theme stands in is not that directory, so
     * a file the theme itself names, such as the image of a title page, is named absolutely or from
     * the directory of the document rather than from the theme.
     *
     * @return the directory a theme resolves another theme against
     */
    public Path themes() {
        return StagedResources.themes();
    }

    /**
     * Gives the directories fonts are searched in.
     *
     * @return the configured directory, when there is one, followed by the carried one
     */
    public List<Path> fonts() {
        return Stream.concat(
            this.configured().fonts().map(this::resolved).map(ConversionResources::browsable).stream(),
            Stream.of(StagedResources.fonts())
        ).toList();
    }

    /**
     * Gives the reference document a DOCX conversion is styled by.
     *
     * @return the configured reference document, or the carried one when none is configured
     */
    public Path reference() {
        return this.configured().reference()
            .map(this::resolved)
            .map(ConversionResources::readable)
            .orElseGet(StagedResources::reference);
    }

    Path style() {
        return StagedResources.style();
    }

    /*
     * Applies project path safety a second time, because the configuration file was read before this
     * run and a path that stayed inside the repository then can name a symbolic link out of it now.
     */
    private Path resolved(Path written) {
        return this.repository().required(this.repository().root().resolve(written)).value();
    }

    private static Path readable(Path resource) {
        return Optional.of(resource)
            .filter(Files::isRegularFile)
            .orElseThrow(
                () -> new FailedRunException(
                    "The configured conversion resource %s names no readable file".formatted(resource)
                )
            );
    }

    private static Path browsable(Path directory) {
        return Optional.of(directory)
            .filter(Files::isDirectory)
            .orElseThrow(
                () -> new FailedRunException(
                    "The configured font directory %s names no directory".formatted(directory)
                )
            );
    }

    /*
     * Asciidoctor PDF reads a theme file by the stem of its name and appends the suffix itself, so a
     * theme written with any other suffix is a theme it silently fails to find.
     */
    private static Path named(Path theme) {
        return Optional.of(theme)
            .filter(file -> file.getFileName().toString().endsWith(THEME_SUFFIX))
            .orElseThrow(
                () -> new FailedRunException(
                    "The configured PDF theme %s has to be named with a %s suffix"
                        .formatted(theme, THEME_SUFFIX)
                )
            );
    }
}
