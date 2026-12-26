package eu.ciechanowiec.adocent.convert;

import eu.ciechanowiec.adocent.document.line.VerbatimRegions;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * The check that every file or directory a document names through an attribute, and that a converter
 * reads or writes, is part of the project repository.
 *
 * <p>Besides its includes and images, a document can have a converter read a file it names in an
 * attribute. The HTML converter reads a stylesheet into the page when the stylesheet is not linked,
 * copies one beside the page when {@code copycss} is set, reads docinfo files from
 * {@code docinfodir}, and reads image icons from {@code iconsdir}. The PDF converter reads the cover,
 * logo and page background and foreground images an attribute names, which may be written bare as
 * well as in the image macro, and a PDF named there has its pages imported. Each such target is held
 * to the rule an image is held to: it is resolved the way the converter resolves it and has to stay
 * inside the repository without passing through a symbolic link.
 *
 * <p>A target a converter does not read is left alone, so nothing a document could do before is taken
 * from it. A target naming a host is one of those: a converter fetches a remote target only when the
 * {@code allow-uri-read} attribute is set, which a document cannot set and a conversion never does,
 * so a remote stylesheet stays a link. A stylesheet that is linked is not read either, and its
 * directory is only written into when {@code copycss} asks for a copy.
 *
 * @param repository the project repository the targets have to stay inside
 * @param input      the document being converted
 * @param document   the parsed document, read for its attributes and its source
 * @param pictures   the images directory of the document, as the images are resolved against it
 */
record AttributeTargets(ProjectRepository repository, SafePath input, Document document, Path pictures) {

    /*
     * What every converter takes for a remote target: a scheme of two or more characters followed by
     * two slashes. The HTML converter takes more for remote than this, but the PDF converter reads a
     * value without the slashes as a path, and both read a value that opens with two slashes alone as
     * an absolute path, so only what both take for remote is left alone and everything else is held to
     * the repository.
     */
    private static final Pattern URI = Pattern.compile("^\\p{Alpha}[\\p{Alnum}+.-]+://");

    private static final Pattern IMAGE_VALUE = Pattern.compile("^image:{1,2}(.*?)\\[.*]$");

    private static final Pattern BLOCK_ICON = Pattern.compile("(?U)^\\[[^]]*\\bicon=\"?([^,\\]\"]+)");

    private static final Pattern INLINE_ICON = Pattern.compile("(?U)\\bicon:([^\\[\\]\\s]+)\\[");

    private static final Pattern EXTENSION = Pattern.compile("\\.[^/.]+$");

    private static final Pattern CODE_SPAN = Pattern.compile("`+[^`]*`+");

    private static final Set<String> DEFAULT_STYLESHEETS = Set.of("", "DEFAULT");

    private static final List<String> DOCINFO = List.of("docinfo", "docinfo1", "docinfo2");

    private static final List<String> PAGE_IMAGES = List.of(
        "front-cover-image", "back-cover-image", "title-logo-image", "title-page-background-image",
        "page-background-image", "page-background-image-recto", "page-background-image-verso",
        "page-foreground-image", "page-foreground-image-recto", "page-foreground-image-verso"
    );

    /*
     * The values that name no file: an empty cover and a cover left to the page margins, and an image
     * turned off.
     */
    private static final Set<String> SYMBOLIC = Set.of("", "~", "none");

    private static final String PAGE_LAYOUT = "{page-layout}";

    private static final List<String> PAGE_LAYOUTS = List.of("portrait", "landscape");

    private static final String STYLESHEET = "stylesheet";

    private static final String LINKED = "linkcss";

    private static final String COPIED = "copycss";

    private static final String FONT_ICONS = "font";

    /**
     * Checks every target the attributes of the document name.
     *
     * @throws FailedRunException when a target a converter reads or writes leaves the repository
     */
    void verified() {
        this.stylesheets();
        this.docinfo();
        this.icons();
        this.pageImages();
    }

    /*
     * An unlinked stylesheet is read from its directory into the page. A linked one is copied beside
     * the page only when copycss asks for it: the copy is read from copycss, or from the stylesheet as
     * the document directory resolves it, and written into the stylesheet directory.
     */
    private void stylesheets() {
        Optional<String> sheet = this.attribute(STYLESHEET).filter(value -> !DEFAULT_STYLESHEETS.contains(value));
        String directory = this.attribute("stylesdir").orElse(".");
        if (this.attributes().containsKey(LINKED)) {
            this.linked(sheet, directory);
        } else {
            sheet.ifPresent(value -> this.directory(directory).ifPresent(start -> this.local(value, start)));
        }
    }

    private void linked(Optional<String> sheet, String directory) {
        if (this.attributes().containsKey(COPIED)) {
            this.local(directory, this.base());
            sheet.ifPresent(value -> this.copied(value, directory));
        }
    }

    private void copied(String sheet, String directory) {
        this.directory(directory).ifPresent(destination -> this.local(sheet, destination));
        String source = this.attribute(COPIED).filter(value -> !value.isEmpty()).orElse(sheet);
        this.local(source, this.base());
    }

    /*
     * Docinfo files are read from their directory by name, so the directory and every docinfo file in
     * it are checked, a file being a symbolic link included.
     */
    private void docinfo() {
        if (DOCINFO.stream().anyMatch(this.attributes()::containsKey)) {
            this.directory(this.attribute("docinfodir").orElse(".")).ifPresent(this::docinfoFiles);
        }
    }

    private void docinfoFiles(Path directory) {
        Path checked = this.repository().required(directory).value();
        if (Files.isDirectory(checked)) {
            try (Stream<Path> files = Files.list(checked)) {
                files.filter(file -> file.getFileName().toString().contains("docinfo"))
                    .forEach(this.repository()::required);
            } catch (IOException exception) {
                throw new FailedRunException(
                    "The docinfo directory %s cannot be listed".formatted(checked), exception
                );
            }
        }
    }

    /*
     * An admonition with an icon attribute of its own is drawn with that image whenever icons are on,
     * in either format. Image icons, which icons set to anything but font asks for, are read from the
     * icons directory, and so is every inline icon.
     */
    private void icons() {
        this.attribute("icons").ifPresent(
            icons -> {
                String directory = this.attribute("iconsdir").orElse("./images/icons");
                Optional<Path> start = this.directory(directory);
                start.ifPresent(icon -> this.marked(BLOCK_ICON).forEach(target -> this.local(this.icon(target), icon)));
                if (!FONT_ICONS.equals(icons)) {
                    this.local(directory, this.base());
                    start.ifPresent(
                        icon -> this.marked(INLINE_ICON).forEach(target -> this.local(this.icon(target), icon))
                    );
                }
            }
        );
    }

    private String icon(String target) {
        return EXTENSION.matcher(target).find()
            ? target
            : "%s.%s".formatted(target, this.attribute("icontype").orElse("png"));
    }

    /*
     * The targets a pattern finds in the source of the document, outside verbatim blocks and code
     * spans, where they are only shown.
     */
    private List<String> marked(Pattern pattern) {
        Set<Integer> verbatim = new VerbatimRegions(this.document().source()).lines();
        return IntStream.rangeClosed(1, this.document().source().count())
            .filter(number -> !verbatim.contains(number))
            .mapToObj(number -> this.document().source().at(number).text())
            .flatMap(text -> pattern.matcher(CODE_SPAN.matcher(text).replaceAll("")).results())
            .map(found -> found.group(1).strip())
            .toList();
    }

    /*
     * A page image is written bare or in the image macro, is resolved against the images directory, and
     * may stand for one image per page layout.
     */
    private void pageImages() {
        PAGE_IMAGES.stream()
            .flatMap(name -> this.attribute(name).stream())
            .filter(value -> !SYMBOLIC.contains(value.strip()))
            .map(AttributeTargets::imaged)
            .flatMap(AttributeTargets::laidOut)
            .forEach(target -> this.local(target, this.pictures()));
    }

    private static String imaged(String value) {
        Matcher macro = IMAGE_VALUE.matcher(value.strip());
        return macro.matches() ? macro.group(1) : value.strip();
    }

    private static Stream<String> laidOut(String target) {
        return target.contains(PAGE_LAYOUT)
            ? PAGE_LAYOUTS.stream().map(layout -> target.replace(PAGE_LAYOUT, layout))
            : Stream.of(target);
    }

    /*
     * A directory named by an attribute, as the converter resolves it against the document directory,
     * or nothing for a directory that names a host, against which nothing is read.
     */
    private Optional<Path> directory(String value) {
        return remote(value) ? Optional.empty() : Optional.of(this.base().resolve(value));
    }

    /*
     * A target that names a host is not read, so it is left alone. Any other is resolved against the
     * given directory and has to stay inside the repository.
     */
    private void local(String target, Path start) {
        if (!remote(target)) {
            this.repository().required(start.resolve(target).normalize());
        }
    }

    private static boolean remote(String value) {
        return URI.matcher(value).find();
    }

    private Path base() {
        return this.input().value().toAbsolutePath().resolveSibling(".").normalize();
    }

    private Optional<String> attribute(String name) {
        return Optional.ofNullable(this.attributes().get(name));
    }

    private Map<String, String> attributes() {
        return this.document().reading().attributes();
    }
}
