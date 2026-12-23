package eu.ciechanowiec.adocent.convert.rendering;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import lombok.experimental.UtilityClass;

/**
 * The conversion resources the adocent archive carries, written out as files a converter can open.
 *
 * <p>A PDF theme, a font file, a Ruby extension and a reference document are all named to their tool
 * by path rather than handed to it as bytes, so each of them has to exist as a file of its own before
 * a conversion starts. They are written once for the whole run: the Ruby extension in particular is
 * loaded by absolute path, and a second path would load a second copy of the same extension.
 *
 * <p>The files are written outside the project repository, because a conversion adds nothing to the
 * repository it converts a document of.
 */
@UtilityClass
public final class StagedResources {

    private static final String THEME = "basic.yml";

    private static final String STYLE = "common-style.rb";

    private static final String FONT = "NotoEmoji-Regular.ttf";

    private static final String KOREAN = "NotoSansKR-Regular-subset.ttf";

    private static final String HEBREW = "NotoSansHebrew-Regular-subset.ttf";

    private static final String REFERENCE = "reference.docx";

    /**
     * The document faces, each cut to one weight and slope, because a renderer
     * reads a file per style rather than an axis it can vary.
     */
    private static final List<String> FACES = List.of(
        "PlayfairDisplay-Regular.ttf", "PlayfairDisplay-Bold.ttf",
        "PlayfairDisplay-Italic.ttf", "PlayfairDisplay-BoldItalic.ttf",
        "SourceSerif4-Regular.ttf", "SourceSerif4-Bold.ttf",
        "SourceSerif4-Italic.ttf", "SourceSerif4-BoldItalic.ttf",
        "SourceCodePro-Regular.ttf", "SourceCodePro-Bold.ttf",
        "SourceCodePro-Italic.ttf", "SourceCodePro-BoldItalic.ttf"
    );

    private static final List<String> NAMES = Stream.concat(
        Stream.of(
            THEME, STYLE, "footnote-layout.rb", "footnote-units.rb", "footnote-typography.rb", "paragraph-headers.rb",
            "markup-parsing.rb", "glyph-fonts.rb", "paged-text.rb", "code-page-characters.rb",
            "png-pixel-data.rb", "png-palette-opacity.rb", "undrawn-pictures.rb",
            FONT, KOREAN, HEBREW,
            REFERENCE
        ), FACES.stream()
    ).toList();

    private static final Path DIRECTORY = staged();

    /**
     * Gives the directory the carried fonts stand in.
     *
     * @return the directory a PDF conversion searches for a font it cannot find elsewhere
     */
    public static Path fonts() {
        return DIRECTORY;
    }

    /**
     * Gives the directory the carried theme stands in.
     *
     * @return the directory a configured theme extends the carried one from
     */
    static Path themes() {
        return DIRECTORY;
    }

    /**
     * Gives the PDF theme adocent converts with when the configuration names none.
     *
     * @return the path of the carried theme file
     */
    static Path theme() {
        return DIRECTORY.resolve(THEME);
    }

    /**
     * Gives the Ruby extension the PDF conversion is styled by.
     *
     * @return the path of the carried extension file
     */
    public static Path style() {
        return DIRECTORY.resolve(STYLE);
    }

    /**
     * Gives the reference document adocent converts with when the configuration names none.
     *
     * @return the path of the carried reference document
     */
    public static Path reference() {
        return DIRECTORY.resolve(REFERENCE);
    }

    private static Path staged() {
        Path directory = temporary();
        NAMES.forEach(name -> new StagedFile(name).writtenTo(directory));
        return directory;
    }

    private static Path temporary() {
        try {
            Path directory = Files.createTempDirectory("adocent-conversion");
            directory.toFile().deleteOnExit();
            return directory;
        } catch (IOException exception) {
            throw new FailedRunException(
                "The conversion resources cannot be written to a temporary directory", exception
            );
        }
    }
}
