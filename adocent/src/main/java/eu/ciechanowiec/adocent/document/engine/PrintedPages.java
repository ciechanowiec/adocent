package eu.ciechanowiec.adocent.document.engine;

import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Section;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * About how many pages a document takes once printed, as the A4 PDF a conversion writes.
 *
 * <p>Converting is far too slow to run for a figure a lint run states in passing, so the pages are
 * estimated from the sources instead. The title and the table of contents are given the room the
 * bundled PDF theme gives them, and every paragraph, list item, heading, listing, table row, framed
 * block, field and picture the height the theme lays it out at. The blocks are then set on pages one
 * after another: a picture, a table row or a listing that fits on one page moves to the next page
 * when it does not fit on the rest of the current one, and a page break or a chapter of a book starts
 * a new page. A block that marks footnotes is set together with its notes, which print at the foot of
 * the page, and the fields of a source record are set as closely as the theme sets them. A picture is
 * measured by the size its file states. The heights were measured on
 * documents converted with that theme, and a calibration test holds the estimate to within a tenth
 * of the real count on documents of every kind of block. A custom theme, unusual pictures or markup
 * the estimate does not read can land it further off, which is why the figure is stated as an
 * approximation.
 *
 * @param count the estimated number of pages, at least one
 */
public record PrintedPages(int count) {

    private static final String SECTION = "== ";

    /**
     * Estimates the pages of one document.
     *
     * <p>The pictures are read from inside the repository only, never through a symbolic link, and
     * one that cannot be read is given the height of a common figure rather than stopping the lint.
     *
     * @param document   the parsed document, with its expanded sources and resolved attributes
     * @param repository the repository the document and its pictures belong to
     * @param unprinted  the heading of the section the exports leave out, when they leave one out
     * @return the estimated number of pages, at least one
     */
    public static PrintedPages of(
        Document document, ProjectRepository repository, Optional<String> unprinted
    ) {
        PrintedPictures pictures = new PrintedPictures(repository, pictureDirectory(document, repository));
        return new PrintedPages(Math.max(1, (int) Math.ceil(laid(document, pictures, unprinted))));
    }

    /*
     * The directory a picture is named relative to: the imagesdir the document states, relative to
     * the directory of the document, or that directory itself when imagesdir names no path.
     */
    private static Path pictureDirectory(Document document, ProjectRepository repository) {
        Path directory = Optional.ofNullable(repository.root().resolve(document.input()).getParent())
            .orElse(repository.root());
        String images = Optional.ofNullable(document.reading().attributes().get("imagesdir")).orElse("");
        try {
            return directory.resolve(images);
        } catch (InvalidPathException _) {
            return directory;
        }
    }

    static double laid(Document document, PrintedPictures pictures, Optional<String> unprinted) {
        List<String> lines = printed(document.source().lines().stream().map(SourceLine::text).toList(), unprinted);
        FrontMatter front = FrontMatter.of(
            document.reading().attributes(), lines, document.sections().stream().map(Section::level).toList()
        );
        PageLayout layout = new PageLayout(lines, pictures::points, front.paged());
        return front.pages() + layout.pages(front.height());
    }

    /*
     * The lines without the section the exports leave out, which runs to the next heading of its level.
     */
    private static List<String> printed(List<String> lines, Optional<String> unprinted) {
        int from = unprinted.map(lines::indexOf).orElse(-1);
        if (from < 0) {
            return lines;
        }
        int after = IntStream.range(from + 1, lines.size())
            .filter(at -> lines.get(at).startsWith(SECTION))
            .findFirst()
            .orElse(lines.size());
        return Stream.concat(lines.subList(0, from).stream(), lines.subList(after, lines.size()).stream()).toList();
    }
}
