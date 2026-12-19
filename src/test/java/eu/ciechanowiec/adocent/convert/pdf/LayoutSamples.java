package eu.ciechanowiec.adocent.convert.pdf;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Random;
import java.util.function.IntFunction;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import javax.imageio.ImageIO;
import lombok.SneakyThrows;

/*
 * Synthetic documents that each lay out mostly one kind of block, written the way a writer writes a
 * long manual. The words are drawn from a small invented vocabulary by a fixed seed, so a document
 * reads the same on every run and its wording owes nothing to any real one.
 */
record LayoutSamples(Random random) {

    private static final List<String> WORDS = List.of(
        "the", "team", "reviews", "each", "report", "before", "release", "and", "records", "what", "changed",
        "a", "service", "stores", "requests", "in", "queue", "that", "worker", "reads", "every", "minute",
        "operators", "check", "settings", "of", "cluster", "when", "an", "alert", "fires", "during", "night",
        "configuration", "describes", "which", "nodes", "accept", "traffic", "from", "gateway", "clients"
    );

    private static final String BREAK = "\n\n";

    private static final String LINE = "\n";

    private static final String END = "The document ends here.\n";

    private static final int PARAGRAPHS = 140;

    private static final int LISTS = 40;

    private static final int LISTINGS = 30;

    private static final int TABLES = 24;

    private static final int FRAMES = 60;

    private static final int FIELDS = 30;

    private static final int CHAPTERS = 14;

    private static final int PICTURES = 36;

    static LayoutSamples seeded(long seed) {
        return new LayoutSamples(new Random(seed));
    }

    String prose() {
        return headed(
            "Prose", PARAGRAPHS, index -> (index % 12 == 0 ? "== Part " + index + BREAK : "") + this.paragraph(2, 9)
        );
    }

    String lists() {
        return headed("Lists", LISTS, index -> this.paragraph(1, 2) + BREAK + this.list(index % 3 == 0 ? "." : "*"));
    }

    String listings() {
        return headed("Listings", LISTINGS, index -> this.paragraph(1, 2) + BREAK + this.listing(index));
    }

    String tables() {
        return headed("Tables", TABLES, index -> this.paragraph(1, 2) + BREAK + this.table(index));
    }

    String frames() {
        return headed("Frames", FRAMES, index -> this.paragraph(1, 3) + BREAK + this.frame(index));
    }

    String fields() {
        return headed(
            "Fields", FIELDS,
            group -> this.paragraph(1, 2) + BREAK + IntStream.range(0, 5)
                .mapToObj(field -> "Setting %d.%d:: %s".formatted(group, field, this.sentence(4, 40)))
                .collect(Collectors.joining(LINE))
        );
    }

    /*
     * A book whose many chapters are short starts each on a page of its own, and a deep table of
     * contents lists every section of it.
     */
    String book() {
        return "= A Book of Short Chapters\n:doctype: book\n:toc:\n:toclevels: 4" + BREAK + IntStream
            .rangeClosed(1, CHAPTERS)
            .mapToObj(this::chapter)
            .collect(Collectors.joining(BREAK)) + BREAK + END;
    }

    /*
     * Pictures of several shapes and sizes, drawn at the size a width attribute states, at a share of
     * the text width, or at their own size.
     */
    String pictures(Path directory) {
        drawn(directory.resolve("wide.png"), 1600, 900);
        drawn(directory.resolve("tall.png"), 600, 1200);
        drawn(directory.resolve("small.png"), 200, 100);
        drawn(directory.resolve("photo.jpg"), 1200, 800);
        drawn(directory.resolve("square.png"), 800, 800);
        drawn(directory.resolve("banner.png"), 1200, 300);
        List<String> forms = List.of(
            "wide.png[A wide diagram,title=\"A wide diagram\",width=1600]",
            "tall.png[A tall screen,title=\"A tall screen\"]",
            "small.png[A small icon]",
            "photo.jpg[A photo,title=\"A photo\",width=1000]",
            "square.png[A square chart,pdfwidth=50%]",
            "banner.png[A banner,title=\"A banner\",width=1200]"
        );
        return headed(
            "Pictures", PICTURES, index -> this.paragraph(1, 3) + BREAK + "image::" + forms.get(index % forms.size())
        );
    }

    private static String headed(String title, int blocks, IntFunction<String> block) {
        return "= " + title + BREAK + IntStream.range(0, blocks).mapToObj(block).collect(Collectors.joining(BREAK))
            + BREAK + END;
    }

    /*
     * A list of six items, every third of which holds two nested items.
     */
    private String list(String marker) {
        String nested = LINE + marker + marker + " ";
        return IntStream.range(0, 6)
            .mapToObj(
                item -> marker + " " + this.sentence(6, 30)
                    + (item % 3 == 1 ? nested + this.sentence(4, 20) + nested + this.sentence(4, 20) : "")
            ).collect(Collectors.joining(LINE));
    }

    private String listing(int index) {
        String lines = IntStream.range(0, 10 + this.random().nextInt(50))
            .mapToObj(_ -> "  ".repeat(this.random().nextInt(4)) + this.code())
            .collect(Collectors.joining(LINE));
        return (index % 2 == 0 ? "[source,json]\n" : "") + "----\n" + lines + "\n----";
    }

    private String table(int index) {
        int columns = 2 + index % 3;
        String head = IntStream.range(0, columns).mapToObj(column -> "| Heading " + column)
            .collect(Collectors.joining(" "));
        String rows = IntStream.range(0, 7 * columns)
            .mapToObj(cell -> "| " + this.sentence(1, cell % columns == 0 ? 4 : 28))
            .collect(Collectors.joining(LINE));
        return (index % 2 == 0 ? ".A table of settings\n" : "") + "[cols=\"" + columns
            + "*\",options=\"header\"]\n|===\n"
            + head + BREAK + rows + "\n|===";
    }

    private String frame(int index) {
        return switch (index % 5) {
            case 0 -> "NOTE: " + this.paragraph(1, 3);
            case 1 -> "[WARNING]\n====\n" + this.paragraph(1, 3) + BREAK + this.paragraph(1, 2) + "\n====";
            case 2 -> ".A sidebar\n****\n" + this.paragraph(2, 4) + "\n****";
            case 3 -> "[quote,A reviewer]\n____\n" + this.paragraph(1, 3) + "\n____";
            default -> ".An example\n====\n" + this.paragraph(1, 3) + "\n====";
        };
    }

    private String chapter(int chapter) {
        String sections = IntStream.rangeClosed(1, 3)
            .mapToObj(section -> this.section(chapter + "." + section))
            .collect(Collectors.joining(BREAK));
        String broken = chapter % 4 == 0 ? BREAK + "<<<" + BREAK + this.paragraph(1, 2) : "";
        return "== Chapter " + chapter + BREAK + this.paragraph(1, 4) + BREAK + sections + broken;
    }

    private String section(String number) {
        String topics = IntStream.rangeClosed(1, 2)
            .mapToObj(topic -> "==== Topic " + number + "." + topic + BREAK + this.paragraph(1, 2))
            .collect(Collectors.joining(BREAK));
        return "=== Section " + number + BREAK + this.paragraph(1, 3) + BREAK + topics;
    }

    private String paragraph(int fewest, int most) {
        return IntStream.range(0, fewest + this.random().nextInt(most - fewest + 1))
            .mapToObj(_ -> this.sentence(6, 28))
            .collect(Collectors.joining(" "));
    }

    private String sentence(int fewest, int most) {
        String words = IntStream.range(0, fewest + this.random().nextInt(most - fewest + 1))
            .mapToObj(_ -> WORDS.get(this.random().nextInt(WORDS.size())))
            .collect(Collectors.joining(" "));
        return Character.toUpperCase(words.charAt(0)) + words.substring(1) + ".";
    }

    /*
     * A line of a JSON listing, now and then one long enough to wrap.
     */
    private String code() {
        int length = this.random().nextInt(10) == 0 ? 100 + this.random().nextInt(200) : 10 + this.random().nextInt(60);
        String words = IntStream.range(0, length / 4)
            .mapToObj(_ -> WORDS.get(this.random().nextInt(WORDS.size())))
            .collect(Collectors.joining("-"));
        return "\"key\": \"" + words.substring(0, Math.min(words.length(), length)) + "\",";
    }

    /*
     * Draws a plain picture of the given width and height in pixels, in the format its name states.
     */
    @SneakyThrows
    static void drawn(Path file, int... size) {
        BufferedImage image = new BufferedImage(size[0], size[1], BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setColor(Color.LIGHT_GRAY);
        graphics.fillRect(0, 0, size[0], size[1]);
        graphics.dispose();
        Files.createDirectories(file.getParent());
        String name = file.getFileName().toString();
        ImageIO.write(image, name.substring(name.lastIndexOf('.') + 1), file.toFile());
    }
}
