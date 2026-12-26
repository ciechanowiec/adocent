package eu.ciechanowiec.adocent.convert.docx;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.convert.docx.wordml.DocxArchive;
import eu.ciechanowiec.adocent.convert.rendering.ConvertWorkspace;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Embedded compatibility faces differ only in their names and font header bookkeeping.
 */
class EmbeddedFontPairsTest {

    private static final int DIRECTORY_OFFSET = 12;

    private static final int RECORD_SIZE = 16;

    private static final Set<String> BOOKKEEPING = Set.of("name", "head");

    @ParameterizedTest
    @CsvSource(
        {
            "Playfair Lining, Regular", "Playfair Lining, Bold", "Playfair Lining, Italic",
            "Playfair Lining, BoldItalic", "Source Serif 4, Regular", "Source Serif 4, Bold",
            "Source Serif 4, Italic", "Source Serif 4, BoldItalic"
        }
    )
    void keepsEveryGlyphAndLayoutTableIdenticalAcrossCompanions(String family, String face, @TempDir Path root) {
        DocxArchive archive = DocxArchive.read(ConvertWorkspace.at(root).resources().reference());
        Map<String, byte[]> original = tables(font(archive, family, face));
        Map<String, byte[]> alias = tables(font(archive, family + "_EmbeddedFont", face));
        assertEquals(original.keySet(), alias.keySet());
        for (Map.Entry<String, byte[]> table : original.entrySet()) {
            assertArrayEquals(table.getValue(), alias.get(table.getKey()), family + ": " + table.getKey());
        }
    }

    private static byte[] font(DocxArchive archive, String family, String face) {
        String entry = matched(
            "<w:font\\b[^>]*w:name=\"" + Pattern.quote(family) + "\"[^>]*>(.*?)</w:font>",
            archive.text("word/fontTable.xml")
        );
        String embedded = matched("(<w:embed" + face + "\\b[^>]*/>)", entry);
        String relationship = matched("r:id=\"([^\"]+)\"", embedded);
        String key = matched("w:fontKey=\"([^\"]+)\"", embedded);
        String target = matched(
            "<Relationship\\b[^>]*Id=\"" + relationship + "\"[^>]*Target=\"([^\"]+)\"",
            archive.text("word/_rels/fontTable.xml.rels")
        );
        byte[] data = Optional.ofNullable(archive.parts().get("word/" + target)).orElseThrow().clone();
        byte[] mask = HexFormat.of().parseHex(key.replaceAll("[{}-]", ""));
        for (int index = 0; index < 2 * mask.length; index++) {
            data[index] ^= mask[mask.length - 1 - index % mask.length];
        }
        return data;
    }

    private static String matched(String expression, String xml) {
        return Pattern.compile(expression, Pattern.DOTALL).matcher(xml).results()
            .findFirst().orElseThrow().group(1);
    }

    private static Map<String, byte[]> tables(byte[] data) {
        ByteBuffer font = ByteBuffer.wrap(data);
        int count = Short.toUnsignedInt(font.getShort(4));
        Map<String, byte[]> tables = new LinkedHashMap<>();
        for (int index = 0; index < count; index++) {
            int entry = DIRECTORY_OFFSET + index * RECORD_SIZE;
            String tag = tag(data, entry);
            if (!BOOKKEEPING.contains(tag)) {
                int start = font.getInt(entry + 8);
                int length = font.getInt(entry + RECORD_SIZE - Integer.BYTES);
                tables.put(tag, Arrays.copyOfRange(data, start, start + length));
            }
        }
        return tables;
    }

    private static String tag(byte[] data, int offset) {
        return new String(data, offset, 4, StandardCharsets.US_ASCII);
    }
}
