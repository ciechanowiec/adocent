package eu.ciechanowiec.adocent.convert;

import eu.ciechanowiec.adocent.config.FootnotePlacement;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.rule.citation.CitationReading;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import lombok.SneakyThrows;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSArray;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.cos.COSStream;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Every kind of PNG picture, shown in one document and read back from the PDF the backend renders.
 *
 * <p>The rendering is read before the recompression that finishes an export writes it again, so what
 * is read is what the backend itself wrote.
 *
 * @param root the isolated conversion directory
 */
record EmbeddedPngs(Path root) {

    private static final String RENDERED = "pictures.pdf";

    private static final HexFormat HEX = HexFormat.of();

    /**
     * Writes every picture, renders a document showing all of them, and reads each one back.
     *
     * @return what the PDF holds for each kind
     */
    @SneakyThrows
    ByKind<EmbeddedPicture> rendered() {
        ConvertWorkspace workspace = ConvertWorkspace.at(this.root());
        Arrays.stream(PngKind.values()).forEach(kind -> kind.writtenTo(this.root()));
        SafePath input = workspace.written(document());
        new PdfConversion(
            new SourceDocument(input),
            new CitationTree(new CitationReading(workspace.parsed(input)), false, false),
            workspace.resources("convert:\n  footnotes: " + FootnotePlacement.END.value())
        ).into(this.root().resolve(RENDERED));
        try (PDDocument pdf = Loader.loadPDF(this.root().resolve(RENDERED).toFile())) {
            return new ByKind<>(
                StreamSupport.stream(pdf.getPages().spliterator(), false)
                    .flatMap(EmbeddedPngs::pictures)
                    .collect(Collectors.toMap(EmbeddedPngs::kind, EmbeddedPngs::read, (first, _) -> first))
            );
        }
    }

    /**
     * Writes every picture, has the backend open each one, and reads how many bytes of pixel data it
     * holds for it once it has.
     *
     * @return the bytes held for each kind
     */
    @SneakyThrows
    ByKind<Long> held() {
        ConvertWorkspace workspace = ConvertWorkspace.at(this.root());
        Arrays.stream(PngKind.values()).forEach(kind -> kind.writtenTo(this.root()));
        StyledEngine.engine().requiring(workspace.carried("png-retention.rb").value().toString());
        JsonNode held = new ObjectMapper().readTree(Files.readString(this.root().resolve("png-retention.json")));
        return new ByKind<>(
            Arrays.stream(PngKind.values())
                .collect(Collectors.toMap(Function.identity(), kind -> held.get(kind.file()).asLong()))
        );
    }

    private static String document() {
        return Arrays.stream(PngKind.values())
            .map(kind -> "image::" + kind.file() + "[" + kind.name() + " samples]\n")
            .collect(Collectors.joining("\n", "= Embedded Pictures\n\n", ""));
    }

    @SneakyThrows
    private static Stream<COSStream> pictures(PDPage page) {
        PDResources resources = page.getResources();
        return StreamSupport.stream(resources.getXObjectNames().spliterator(), false)
            .map(name -> picture(resources, name))
            .flatMap(Optional::stream);
    }

    @SneakyThrows
    private static Optional<COSStream> picture(PDResources resources, COSName name) {
        return Optional.of(resources.getXObject(name))
            .filter(PDImageXObject.class::isInstance)
            .map(PDImageXObject.class::cast)
            .map(PDImageXObject::getCOSObject);
    }

    private static PngKind kind(COSStream picture) {
        int width = picture.getInt(COSName.WIDTH);
        return Arrays.stream(PngKind.values())
            .filter(kind -> kind.width() == width)
            .findFirst()
            .orElseThrow(() -> new IllegalStateException("No picture is %d pixels wide".formatted(width)));
    }

    @SneakyThrows
    private static EmbeddedPicture read(COSStream picture) {
        Optional<COSStream> mask = Optional.ofNullable(picture.getCOSStream(COSName.SMASK));
        return new EmbeddedPicture(
            hex(picture.createRawInputStream()), hex(picture.createInputStream()),
            mask.map(EmbeddedPngs::decoded).orElse(""),
            Optional.ofNullable(picture.getCOSArray(COSName.MASK)).map(COSArray::toCOSNumberIntegerList)
                .map(Object::toString).orElse("")
        );
    }

    @SneakyThrows
    private static String decoded(COSStream stream) {
        return hex(stream.createInputStream());
    }

    @SneakyThrows
    private static String hex(InputStream input) {
        try (input) {
            return HEX.formatHex(input.readAllBytes());
        }
    }

    /**
     * Gives bytes the way a picture read back gives them.
     *
     * @param bytes the bytes
     * @return the bytes in hexadecimal
     */
    static String hex(byte[] bytes) {
        return HEX.formatHex(bytes);
    }

    /**
     * What was read for each kind of picture.
     *
     * @param <T>  what was read for one kind
     * @param read what was read, by kind
     */
    record ByKind<T>(Map<PngKind, T> read) {

        /**
         * Gives what was read for one kind.
         *
         * @param kind the kind
         * @return what was read for it
         */
        T of(PngKind kind) {
            return Optional.ofNullable(this.read().get(kind))
                .orElseThrow(() -> new AssertionError("Nothing was read for the picture of kind " + kind));
        }
    }

    /**
     * What the PDF holds for one picture, its bytes in hexadecimal.
     *
     * @param stored  the bytes the stream stores
     * @param decoded the samples a reader decodes from the stream
     * @param mask    the samples a reader decodes from the mask of a split picture, or nothing
     * @param key     the range of each component the picture masks as transparent, or nothing
     */
    record EmbeddedPicture(String stored, String decoded, String mask, String key) {
    }
}
