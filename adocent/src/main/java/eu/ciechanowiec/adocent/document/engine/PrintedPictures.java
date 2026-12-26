package eu.ciechanowiec.adocent.document.engine;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.picture.PictureLength;
import eu.ciechanowiec.adocent.picture.PictureSize;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/*
 * How tall a block image is once printed, read off the size its file states.
 *
 * A picture is drawn at the width its pdfwidth, scaledwidth or width attribute states, in that order,
 * or at its own width, a pixel taking three quarters of a point. It is never drawn wider than the text,
 * nor taller than a page leaves room for beside its caption, and its height follows from its width by
 * its proportions.
 *
 * Only the head of a file is read, since every format states its size near the start, and the whole
 * file is read only when the head is cut short of it. A picture is read only from inside the project
 * repository and never through a symbolic link, as every other file a lint reads. An estimate is never
 * worth stopping a lint for, so a picture that cannot be read, or one named by an address, is given the
 * height of a common figure instead.
 */
final class PrintedPictures {

    static final double WIDTH = 498.8;

    private static final double PIXEL = 0.75;

    private static final double CAPTION = 20;

    private static final double GAP = 12;

    private static final double COMMON_PROPORTION = 0.6;

    private static final double PERCENT = 100;

    private static final double PAGE_WIDTH = 595.28;

    private static final int HEAD = 256 * 1024;

    private static final Pattern MACRO = Pattern.compile("^image::([^\\[]+)\\[(.*)]\\s*$");

    private static final Pattern ADDRESS = Pattern.compile("^[A-Za-z][A-Za-z0-9+.-]+:");

    private static final Pattern NAMED = Pattern.compile("(?U)^\\s*([\\w-]+)=(.*)$", Pattern.DOTALL);

    private static final Pattern VIEW_WIDTH = Pattern.compile("([0-9]+(?:\\.[0-9]+)?)vw");

    private static final Pattern POINTS = Pattern.compile("([0-9]+(?:\\.[0-9]+)?)");

    private static final Pattern TOKEN = Pattern.compile("\"[^\"]*+\"?|[^,\"]++|,");

    private static final String SEPARATOR = ",";

    private static final String WIDTH_ATTRIBUTE = "width";

    private final ProjectRepository repository;

    private final Path directory;

    private final Map<Path, Optional<PictureSize>> sizes;

    PrintedPictures(ProjectRepository repository, Path directory) {
        this.repository = repository;
        this.directory = directory;
        this.sizes = new HashMap<>();
    }

    /*
     * The height a block image line takes, with its caption and the space below it, in points.
     */
    double points(String line) {
        Matcher macro = MACRO.matcher(line.strip());
        if (!macro.find()) {
            return WIDTH * COMMON_PROPORTION + GAP;
        }
        Map<String, String> attributes = attributes(macro.group(2));
        double caption = attributes.containsKey("title") ? CAPTION : 0;
        Optional<PictureSize> size = this.size(macro.group(1).strip());
        double width = Math.min(
            WIDTH, stated(attributes).or(() -> size.map(read -> read.width() * PIXEL)).orElse(WIDTH)
        );
        double height = size.map(read -> width / read.ratio()).orElse(width * COMMON_PROPORTION);
        return Math.min(height, PageFlow.PAGE - caption - GAP) + caption + GAP;
    }

    private static Optional<Double> stated(Map<String, String> attributes) {
        return Optional.ofNullable(attributes.get("pdfwidth")).flatMap(PrintedPictures::length)
            .or(() -> Optional.ofNullable(attributes.get("scaledwidth")).flatMap(PrintedPictures::length))
            .or(
                () -> Optional.ofNullable(attributes.get(WIDTH_ATTRIBUTE)).flatMap(PictureLength::parsed)
                    .map(length -> length.relative() ? WIDTH * length.amount() / PERCENT : length.points())
            );
    }

    /*
     * A width written for the page, where a bare number counts points rather than pixels.
     */
    private static Optional<Double> length(String value) {
        Matcher view = VIEW_WIDTH.matcher(value);
        Optional<Double> viewed = view.matches()
            ? Optional.of(PAGE_WIDTH * Double.parseDouble(view.group(1)) / PERCENT) : Optional.empty();
        return viewed.or(() -> Optional.of(value).filter(POINTS.asMatchPredicate()).map(Double::parseDouble))
            .or(
                () -> PictureLength.parsed(value)
                    .map(length -> length.relative() ? WIDTH * length.amount() / PERCENT : length.points())
            );
    }

    /*
     * The named attributes of an image macro, with the second positional one read as its width.
     */
    private static Map<String, String> attributes(String list) {
        List<String> entries = entries(list);
        Map<String, String> named = new HashMap<>();
        entries.stream().map(NAMED::matcher).filter(Matcher::find)
            .forEach(attribute -> named.put(attribute.group(1), unquoted(attribute.group(2).strip())));
        List<String> positional = entries.stream().filter(NAMED.asPredicate().negate())
            .map(entry -> unquoted(entry.strip())).toList();
        if (positional.size() > 1 && !positional.get(1).isEmpty()) {
            named.putIfAbsent(WIDTH_ATTRIBUTE, positional.get(1));
        }
        return named;
    }

    /*
     * The entries of an attribute list, split at every comma outside double quotes. An alternative
     * text can run to thousands of characters, so the list is read token by token, a quoted text being
     * one token, rather than by a pattern that backtracks over the whole list.
     */
    private static List<String> entries(String list) {
        List<String> entries = new ArrayList<>(List.of(""));
        for (String token : TOKEN.matcher(list).results().map(MatchResult::group).toList()) {
            if (SEPARATOR.equals(token)) {
                entries.add("");
            } else {
                entries.set(entries.size() - 1, entries.getLast() + token);
            }
        }
        return entries;
    }

    private static String unquoted(String value) {
        return value.length() > 1 && value.startsWith("\"") && value.endsWith("\"")
            ? value.substring(1, value.length() - 1) : value;
    }

    private Optional<PictureSize> size(String target) {
        return Optional.of(target)
            .filter(ADDRESS.asPredicate().negate())
            .flatMap(this::located)
            .flatMap(file -> this.sizes.computeIfAbsent(file, this::read));
    }

    private Optional<Path> located(String target) {
        try {
            return this.repository.verified(this.directory.resolve(target)).map(SafePath::value);
        } catch (InvalidPathException _) {
            return Optional.empty();
        }
    }

    private Optional<PictureSize> read(Path file) {
        try {
            Path real = file.toRealPath();
            boolean inside = real.startsWith(this.repository.root().toRealPath())
                && Files.isRegularFile(real, LinkOption.NOFOLLOW_LINKS);
            return inside ? Optional.of(sized(real)) : Optional.empty();
        } catch (IOException | FailedRunException _) {
            return Optional.empty();
        }
    }

    private static PictureSize sized(Path file) throws IOException {
        byte[] head = head(file);
        try {
            return PictureSize.of(head, file.toString());
        } catch (FailedRunException exception) {
            if (head.length < HEAD) {
                throw exception;
            }
            return PictureSize.of(Files.readAllBytes(file), file.toString());
        }
    }

    private static byte[] head(Path file) throws IOException {
        try (InputStream stream = Files.newInputStream(file)) {
            return stream.readNBytes(HEAD);
        }
    }
}
