package eu.ciechanowiec.adocent.convert;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.document.VerbatimRegions;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * The check that everything one document pulls in is a file of the project repository.
 *
 * <p>A conversion reads more of the surroundings of a document than a lint run does, because an image
 * a lint run only reads the macro of is a file the conversion opens and embeds. Both the included
 * files and the images therefore pass project path safety before any of them is opened, and a target
 * naming a host instead of a file stops the run rather than being fetched.
 *
 * <p>The include directives are read from the files as they were written, because a directive project
 * path safety refuses never reaches the expanded sources. The image macros are read from the expanded
 * sources instead, so that an image the document only shows the notation of, inside a verbatim block
 * or inline code, is read as the notation it is.
 *
 * @param repository the project repository the document belongs to
 * @param input      the document being converted
 * @param document   the parsed document, read for its attributes and its expanded sources
 */
record LocalReferences(ProjectRepository repository, SafePath input, Document document) {

    private static final Pattern INCLUDE = Pattern.compile("^include::([^\\[]+)\\[[^]]*]\\s*$");

    private static final Pattern IMAGE = Pattern.compile("image:{1,2}([^\\[\\]\\s]+)\\[[^]]*]");

    private static final Pattern CODE_SPAN = Pattern.compile("`+[^`]*`+");

    private static final Pattern REMOTE = Pattern.compile("^(?:\\p{Alpha}[\\p{Alnum}+.-]*:)?//");

    private static final String IMAGES_DIRECTORY = "imagesdir";

    void verified() {
        this.sources().forEach(this::included);
        this.pictured();
    }

    private List<Path> sources() {
        Path root = this.repository().root();
        return Stream.concat(
            Stream.of(this.input().value()),
            this.document().reading().includedFiles().stream().map(root::resolve)
        ).toList();
    }

    private void included(Path file) {
        read(file).stream()
            .map(INCLUDE::matcher)
            .filter(Matcher::matches)
            .map(directive -> directive.group(1).trim())
            .forEach(target -> this.local("included file", target, () -> file.resolveSibling(target)));
    }

    private void pictured() {
        Set<Integer> verbatim = new VerbatimRegions(this.document().source()).lines();
        Path directory = this.pictures();
        IntStream.rangeClosed(1, this.document().source().count())
            .filter(number -> !verbatim.contains(number))
            .mapToObj(number -> this.document().source().at(number).text())
            .flatMap(text -> IMAGE.matcher(CODE_SPAN.matcher(text).replaceAll("")).results())
            .map(image -> image.group(1))
            .forEach(target -> this.local("image", target, () -> directory.resolve(target)));
    }

    /*
     * Where an image target is resolved from. Asciidoctor reads every image target against the
     * images directory of the document rather than against the file the macro was written in, so an
     * image macro moved into an included file keeps naming the same file. An absent attribute leaves
     * the directory of the document standing, because resolving an empty path changes nothing.
     */
    private Path pictures() {
        String written = this.document().reading().attributes().getOrDefault(IMAGES_DIRECTORY, "");
        return this.input().value().resolveSibling(written);
    }

    /*
     * A target is resolved to a path only once it is known to name a file, because a target naming a
     * host is refused rather than read as a relative path that happens to carry a colon.
     */
    private void local(String kind, String target, Supplier<Path> resolved) {
        if (REMOTE.matcher(target).find()) {
            throw new FailedRunException(
                "The %s %s names a remote URL, which a conversion does not fetch".formatted(kind, target)
            );
        }
        this.repository().required(resolved.get());
    }

    private static List<String> read(Path file) {
        try {
            return Files.readAllLines(file);
        } catch (IOException exception) {
            throw new FailedRunException(
                "The file %s cannot be read as UTF-8 text".formatted(file), exception
            );
        }
    }
}
