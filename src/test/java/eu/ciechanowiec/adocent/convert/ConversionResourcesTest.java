package eu.ciechanowiec.adocent.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Which theme, fonts, extension and reference document one conversion run is styled by.
 *
 * <p>A project either converts with what the adocent archive carries or names a file of its own in
 * its place, and the two readings meet here. The carried resources are read as the files they are
 * written out to, so a resource the archive stopped carrying is a failing test rather than a
 * conversion that silently loses the styling the legacy pipeline had.
 *
 * <p>A configured resource is read at conversion time rather than while the configuration file is
 * checked, which is where a file a valid configuration file names but nobody wrote is refused.
 */
class ConversionResourcesTest {

    private static final String THEME = "themes/custom.yml";

    private static final String FONTS = "typefaces";

    private static final String REFERENCE = "styles/reference.docx";

    private static final String KEPT = "kept.txt";

    private static final String CARRIED = "basic.yml";

    private static final String CONFIGURED = """
        convert:
          pdf:
            theme: %s
            fontsDirectory: %s
          docx:
            referenceDocument: %s
        """;

    private static final String THEME_TEXT = "extends: default\n";

    private static final String REFERENCE_TEXT = "a reference document of the project\n";

    private static final String UNREADABLE = "The configured conversion resource %s names no readable file";

    @Test
    @SneakyThrows
    void carriesAThemeAStyleAReferenceDocumentAndAFontDirectoryOfItsOwn(@TempDir Path root) {
        ConversionResources resources = ConvertWorkspace.at(root).resources();
        assertEquals(
            List.of(true, true, true, true),
            List.of(
                Files.isRegularFile(resources.theme()),
                Files.isRegularFile(resources.style()),
                Files.isRegularFile(resources.reference()),
                Files.isDirectory(resources.fonts().getFirst())
            )
        );
    }

    @Test
    @SneakyThrows
    void carriesTheRubyExtensionTheLegacyPdfConversionWasRequiredWith(@TempDir Path root) {
        ConversionResources resources = ConvertWorkspace.at(root).resources();
        assertEquals(
            List.of("common-style.rb", true),
            List.of(
                resources.style().getFileName().toString(),
                Files.readString(resources.style()).contains("Asciidoctor")
            )
        );
    }

    @Test
    @SneakyThrows
    void readsTheConfiguredThemeInPlaceOfTheCarriedOne(@TempDir Path root) {
        assertEquals(THEME_TEXT, Files.readString(supplied(root).theme()));
    }

    @Test
    @SneakyThrows
    void readsTheConfiguredReferenceDocumentInPlaceOfTheCarriedOne(@TempDir Path root) {
        assertEquals(REFERENCE_TEXT, Files.readString(supplied(root).reference()));
    }

    @Test
    void searchesTheConfiguredFontDirectoryAheadOfTheCarriedOne(@TempDir Path root) {
        assertEquals(
            List.of(root.resolve(FONTS), new StagedResources().fonts()), supplied(root).fonts()
        );
    }

    @Test
    @SneakyThrows
    void keepsACarriedResourceThatTheConfigurationFileNamesWithNothing(@TempDir Path root) {
        ConversionResources resources = ConvertWorkspace.at(root)
            .resources("convert:\n  pdf:\n    theme: ''\n");
        assertEquals(new StagedResources().theme(), resources.theme());
    }

    @Test
    void refusesAConfiguredThemeThatNamesNoFile(@TempDir Path root) {
        ConversionResources resources = naming(root, THEME);
        assertEquals(
            UNREADABLE.formatted(root.resolve(THEME)),
            assertThrows(FailedRunException.class, resources::theme).getMessage()
        );
    }

    @Test
    void refusesAConfiguredReferenceDocumentThatNamesNoFile(@TempDir Path root) {
        ConversionResources resources = naming(root, REFERENCE);
        assertEquals(
            UNREADABLE.formatted(root.resolve(REFERENCE)),
            assertThrows(FailedRunException.class, resources::reference).getMessage()
        );
    }

    @Test
    void refusesAConfiguredFontDirectoryThatNamesAFileInsteadOfADirectory(@TempDir Path root) {
        ConversionResources resources = naming(root, FONTS);
        assertEquals(
            "The configured font directory %s names no directory".formatted(root.resolve(FONTS)),
            assertThrows(FailedRunException.class, resources::fonts).getMessage()
        );
    }

    @Test
    @SneakyThrows
    void refusesAConfiguredThemeThatIsNotNamedWithAYmlSuffix(@TempDir Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        workspace.written("themes/custom.yaml", THEME_TEXT);
        ConversionResources resources = workspace.resources(
            CONFIGURED.formatted("themes/custom.yaml", FONTS, REFERENCE)
        );
        assertEquals(
            "The configured PDF theme %s has to be named with a .yml suffix"
                .formatted(root.resolve("themes/custom.yaml")),
            assertThrows(FailedRunException.class, resources::theme).getMessage()
        );
    }

    @Test
    @SneakyThrows
    void writesACarriedResourceOutAsTheFileTheArchiveHoldsItAs(@TempDir Path root) {
        assertEquals(
            Files.readString(new StagedResources().theme()),
            Files.readString(new StagedFile(CARRIED).writtenTo(root))
        );
    }

    @Test
    @SneakyThrows
    void refusesACarriedResourceItCannotWriteWhereItWasSent(@TempDir Path root) {
        Path blocked = Files.writeString(root.resolve("occupied"), KEPT);
        assertEquals(
            "The conversion resource %s cannot be written to %s"
                .formatted(CARRIED, blocked.resolve(CARRIED)),
            assertThrows(
                FailedRunException.class, () -> new StagedFile(CARRIED).writtenTo(blocked)
            ).getMessage()
        );
    }

    /*
     * Gives the resources of a project that wrote every file its configuration file names.
     */
    @SneakyThrows
    private static ConversionResources supplied(Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        workspace.written(THEME, THEME_TEXT);
        workspace.written(REFERENCE, REFERENCE_TEXT);
        Files.createDirectories(root.resolve(FONTS));
        return workspace.resources(CONFIGURED.formatted(THEME, FONTS, REFERENCE));
    }

    /*
     * Gives the resources of a project whose configuration file names one resource nobody wrote, with
     * a file standing where every other configured resource is looked for.
     */
    @SneakyThrows
    private static ConversionResources naming(Path root, String missing) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        workspace.written(FONTS.equals(missing) ? FONTS : KEPT, "written\n");
        return workspace.resources(
            CONFIGURED.formatted(
                THEME.equals(missing) ? THEME : KEPT,
                FONTS,
                REFERENCE.equals(missing) ? REFERENCE : KEPT
            )
        );
    }
}
