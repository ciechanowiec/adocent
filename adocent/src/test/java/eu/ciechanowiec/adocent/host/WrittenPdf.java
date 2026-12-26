package eu.ciechanowiec.adocent.host;

import java.io.InputStream;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import lombok.SneakyThrows;
import org.apache.fontbox.ttf.TTFParser;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSDictionary;
import org.apache.pdfbox.cos.COSDocument;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.text.PDFTextStripper;

/**
 * A PDF a conversion wrote, read for what it says and for the fonts it is set in.
 *
 * @param file the file the conversion wrote
 */
public record WrittenPdf(Path file) {

    /*
     * The tag a PDF writer puts before the name of a font it embeds only a subset of.
     */
    private static final Pattern SUBSET = Pattern.compile("^[0-9A-Za-z]{6}\\+");

    /**
     * Gives the text of every page.
     *
     * @return the text
     */
    @SneakyThrows
    public String text() {
        try (PDDocument document = Loader.loadPDF(this.file().toFile())) {
            return new PDFTextStripper().getText(document);
        }
    }

    /**
     * Gives the names of the fonts the PDF embeds or names, without the tag that marks a subset.
     *
     * @return the names, in alphabetical order
     */
    @SneakyThrows
    public Set<String> fonts() {
        try (PDDocument document = Loader.loadPDF(this.file().toFile())) {
            return namedIn(document.getDocument());
        }
    }

    /**
     * Lists the fonts the PDF names that it could take only from the machine.
     *
     * <p>A PDF set in no installed font names the TrueType fonts the archive carries and the standard
     * fonts a PDF names without embedding. The standard fonts are named as the PDF format names them,
     * without the aliases a reader accepts for them, because one of those aliases is the name of a font
     * installed on many machines.
     *
     * @param archive the archive the conversion was run from
     * @return the names of the other fonts, without the tag that marks a subset
     */
    public List<String> fontsNotIn(Path archive) {
        Set<String> carried = carriedBy(archive);
        return this.fonts().stream().filter(font -> !carried.contains(font)).toList();
    }

    @SneakyThrows
    private static Set<String> carriedBy(Path path) {
        try (ZipFile archive = new ZipFile(path.toFile())) {
            return Stream.concat(
                archive.stream()
                    .filter(entry -> entry.getName().endsWith(".ttf"))
                    .map(entry -> named(archive, entry)),
                Arrays.stream(Standard14Fonts.FontName.values()).map(Standard14Fonts.FontName::getName)
            ).collect(Collectors.toSet());
        }
    }

    @SneakyThrows
    private static String named(ZipFile archive, ZipEntry entry) {
        try (InputStream input = archive.getInputStream(entry)) {
            return new TTFParser().parse(new RandomAccessReadBuffer(input)).getName();
        }
    }

    private static Set<String> namedIn(COSDocument structure) {
        return List.copyOf(structure.getXrefTable().keySet()).stream()
            .map(key -> structure.getObjectFromPool(key).getObject())
            .filter(COSDictionary.class::isInstance)
            .map(COSDictionary.class::cast)
            .filter(dictionary -> COSName.FONT.equals(dictionary.getCOSName(COSName.TYPE)))
            .map(WrittenPdf::unprefixed)
            .collect(Collectors.toCollection(TreeSet::new));
    }

    private static String unprefixed(COSDictionary font) {
        return SUBSET.matcher(font.getNameAsString(COSName.BASE_FONT, "")).replaceFirst("");
    }
}
