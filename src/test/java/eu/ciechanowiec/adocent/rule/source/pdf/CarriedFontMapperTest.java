package eu.ciechanowiec.adocent.rule.source.pdf;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.font.CIDFontMapping;
import org.apache.pdfbox.pdmodel.font.FontMappers;
import org.apache.pdfbox.pdmodel.font.FontMapping;
import org.junit.jupiter.api.Test;

/**
 * Every font a PDF leaves out is drawn with the font the library carries, whatever the PDF names, and
 * the library is handed that choice by the time a run has opened a PDF.
 */
class CarriedFontMapperTest {

    private static final String CARRIED = "LiberationSans";

    private static final String NAMED = "Helvetica-Bold";

    private static final Path SCANNED = Path.of("src", "test", "resources", "sources", "scanned-statute-1919.pdf");

    private static final CarriedFontMapper MAPPER = new CarriedFontMapper();

    @Test
    @SneakyThrows
    void drawsATrueTypeFontWithTheCarriedFontInItsPlace() {
        FontMapping<?> mapping = MAPPER.getTrueTypeFont(NAMED, null);
        assertEquals(List.of(CARRIED, true), List.of(mapping.getFont().getName(), mapping.isFallback()));
    }

    @Test
    @SneakyThrows
    void drawsAnyOtherFontWithTheCarriedFontInItsPlace() {
        FontMapping<?> mapping = MAPPER.getFontBoxFont(NAMED, null);
        assertEquals(List.of(CARRIED, true), List.of(mapping.getFont().getName(), mapping.isFallback()));
    }

    @Test
    @SneakyThrows
    void drawsAFontOfCharacterIdentifiersWithTheCarriedFont() {
        CIDFontMapping mapping = MAPPER.getCIDFont("HeiseiMin-W3", null, null);
        assertEquals(List.of(CARRIED, true), List.of(mapping.getTrueTypeFont().getName(), mapping.isFallback()));
    }

    @Test
    @SneakyThrows
    void handsTheLibraryTheCarriedFontOnceAPdfIsOpened() {
        try (PDDocument document = PdfDocuments.opened(SCANNED)) {
            assertSame(PdfDocuments.fonts(), FontMappers.instance());
            assertEquals(2, document.getNumberOfPages());
        }
    }

    @Test
    void stopsTheRunOverAFontTheLibraryCannotRead() {
        byte[] text = "no font".getBytes(StandardCharsets.UTF_8);
        FailedRunException stopped = assertThrows(
            FailedRunException.class, () -> CarriedFontMapper.read(text).close()
        );
        assertEquals("The font the PDF library carries could not be read", stopped.getMessage());
    }
}
