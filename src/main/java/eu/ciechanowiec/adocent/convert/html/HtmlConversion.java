package eu.ciechanowiec.adocent.convert.html;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import eu.ciechanowiec.adocent.convert.rendering.Rendering;
import eu.ciechanowiec.adocent.convert.rendering.SourceDocument;
import eu.ciechanowiec.adocent.document.engine.AsciidoctorEngine;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;
import lombok.SneakyThrows;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;
import org.asciidoctor.extension.Treeprocessor;

/**
 * The page a browser reads, rendered without the stock converter's generator metadata.
 *
 * <p>The safe mode is the one the command line renders with rather than
 * the stricter one the library defaults to, because the boundary a stricter mode would draw is
 * drawn earlier and wider here: every file this document pulls in has already been read against the
 * project repository, so a mode refusing a file of the repository would refuse a file adocent has
 * already allowed. Reading a URI is left off for the same reason read the other way: a remote
 * target has already stopped the run, so the only target the setting could ever be reached by is
 * one that got past that check, and fetching it would carry the conversion out of the repository
 * the check exists to keep it in. The two other formats are rendered without it too.
 *
 * <p>The converter always writes its generator element. Removing its first occurrence leaves
 * document text intact and finishes before the output file is atomically published. Each element
 * marked with a language role then declares its language, which the converter leaves to a class.
 *
 * @param document    the document to render
 * @param preparation the conversion-local section and citation preparation
 */
@SuppressFBWarnings(
    justification = "Asciidoctor registers the tree processor itself, and a JRuby extension cannot be copied",
    value = "EI_EXPOSE_REP"
)
public record HtmlConversion(SourceDocument document, Treeprocessor preparation) implements Rendering {

    private static final Pattern GENERATOR = Pattern.compile(
        "(?m)^<meta name=\"generator\" content=\"Asciidoctor [^\"]*\" ?/?>\\n"
    );

    @Override
    @SneakyThrows
    public void into(Path target) {
        new AsciidoctorEngine().rendered(this.document().file(), this.options(target), this.preparation());
        String page = GENERATOR.matcher(Files.readString(target)).replaceFirst("");
        Files.writeString(target, new LanguageAttributes(page).declared());
    }

    private Options options(Path target) {
        return Options.builder()
            .safe(SafeMode.UNSAFE)
            .sourcemap(true)
            .standalone(true)
            .attributes(this.document().wording().builder().build())
            .baseDir(this.document().directory())
            .toFile(target.toFile())
            .build();
    }
}
