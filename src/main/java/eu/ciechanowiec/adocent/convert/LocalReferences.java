package eu.ciechanowiec.adocent.convert;

import eu.ciechanowiec.adocent.document.line.VerbatimRegions;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.host.TextFile;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * The check that everything one document pulls in is a file of the project repository.
 *
 * <p>Conversion opens and embeds every image while lint reads supported diagram candidates. Both the
 * included files and the images pass project path safety before being opened, and a target
 * naming a host instead of a file stops the run rather than being fetched.
 * The files the document names through its attributes, such as a stylesheet, docinfo files and the
 * images of a PDF cover, are checked by {@link AttributeTargets} on the same occasion.
 *
 * <p>The include directives are read from the files as they were written, because a directive project
 * path safety refuses never reaches the expanded sources. The image macros are read from the expanded
 * sources instead, so that an image the document only shows the notation of, inside a verbatim block
 * or inline code, is read as the notation it is.
 *
 * <p>Every target is read as the renderer will read it, with its attribute references filled in
 * first. A target is written in AsciiDoc, where a reference stands for whatever the document defined
 * it as, so what names a file or a host is the filled-in target and not the notation of it. Checking
 * the notation instead finds an ordinary relative path in {@code {site}/chapter.adoc} and leaves the
 * renderer to fetch whatever {@code site} was defined as. A reference the document does not define is
 * refused rather than left standing, because a target adocent cannot fill in is one it cannot check.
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

    private static final Pattern REFERENCE = Pattern.compile("\\{([a-zA-Z0-9_][a-zA-Z0-9_-]*)}");

    private static final String IMAGES_DIRECTORY = "imagesdir";

    void verified() {
        this.files();
    }

    /**
     * Checks everything the document pulls in and names it.
     *
     * @return the document, every file it includes, and every image it references, in that order
     * @throws FailedRunException when a target leaves the project repository or names a host
     */
    List<SafePath> files() {
        List<Path> sources = this.sources();
        sources.forEach(this::included);
        new AttributeTargets(this.repository(), this.input(), this.document(), this.pictures()).verified();
        return Stream.concat(
            sources.stream().map(this.repository()::required),
            this.pictured().stream().map(Pictured::file)
        ).toList();
    }

    /**
     * Names every local image the document shows and each place a macro shows it from.
     *
     * @return each image, relative to the project repository root, with the source location of every
     *         macro that shows it, in the order the images are first shown
     * @throws FailedRunException when an image target leaves the project repository or names a host
     */
    List<PreviewPicture> images() {
        Path root = this.repository().root();
        Map<String, List<PreviewMark>> uses = this.pictured().stream().collect(
            Collectors.groupingBy(
                pictured -> root.relativize(pictured.file().value()).toString(), LinkedHashMap::new,
                Collectors.mapping(Pictured::use, Collectors.toList())
            )
        );
        return uses.entrySet().stream().map(image -> new PreviewPicture(image.getKey(), image.getValue())).toList();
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
            .forEach(target -> this.local("included file", target, file::resolveSibling));
    }

    private List<Pictured> pictured() {
        Set<Integer> verbatim = new VerbatimRegions(this.document().source()).lines();
        Path directory = this.pictures();
        return IntStream.rangeClosed(1, this.document().source().count())
            .filter(number -> !verbatim.contains(number))
            .mapToObj(number -> this.document().source().at(number))
            .flatMap(line -> this.pictured(line, directory))
            .toList();
    }

    private Stream<Pictured> pictured(SourceLine line, Path directory) {
        return IMAGE.matcher(CODE_SPAN.matcher(line.text()).replaceAll("")).results()
            .map(image -> new Pictured(this.local("image", image.group(1), directory::resolve), used(line)));
    }

    private static PreviewMark used(SourceLine line) {
        return new PreviewMark(line.path().toString(), line.number());
    }

    /*
     * Where an image target is resolved from. Asciidoctor reads every image target against the
     * images directory of the document rather than against the file the macro was written in, so an
     * image macro moved into an included file keeps naming the same file. An absent attribute leaves
     * the directory of the document standing, because resolving an empty path changes nothing.
     *
     * The directory is a target like any other. It is written as an attribute rather than in a macro,
     * and one naming a host turns every local-looking image macro of the document into a fetch from
     * it, so it is checked the same way the macros are.
     */
    private Path pictures() {
        String written = this.document().reading().attributes().getOrDefault(IMAGES_DIRECTORY, "");
        return this.local(
            "images directory", written, this.input().value()::resolveSibling
        ).value();
    }

    /*
     * A target is resolved to a path only once it is filled in and known to name a file, because a
     * target naming a host is refused rather than read as a relative path that happens to carry a
     * colon. What the diagnostic names is the filled-in target, which is the one that names the host.
     */
    private SafePath local(String kind, String written, Function<String, Path> resolution) {
        String target = this.filled(kind, written);
        if (REMOTE.matcher(target).find()) {
            throw new FailedRunException(
                "The %s %s names a remote URL, which a conversion does not fetch".formatted(kind, target)
            );
        }
        return this.repository().required(resolution.apply(target));
    }

    private String filled(String kind, String written) {
        Map<String, String> defined = this.document().reading().attributes();
        Matcher references = REFERENCE.matcher(written);
        StringBuilder target = new StringBuilder();
        while (references.find()) {
            String name = references.group(1);
            String value = Optional.ofNullable(defined.get(name))
                .orElseThrow(() -> undefined(kind, written, name));
            references.appendReplacement(target, Matcher.quoteReplacement(value));
        }
        references.appendTail(target);
        return target.toString();
    }

    private static FailedRunException undefined(String kind, String written, String name) {
        return new FailedRunException(
            ("The %s %s stands for the attribute %s, which the document does not define, so what the "
                + "target names cannot be checked").formatted(kind, written, name)
        );
    }

    private static List<String> read(Path file) {
        return new TextFile("file", file).lines();
    }

    /*
     * One image macro: the file it shows and where the macro stands.
     */
    private record Pictured(SafePath file, PreviewMark use) {
    }
}
