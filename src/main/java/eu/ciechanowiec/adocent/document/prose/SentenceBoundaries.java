package eu.ciechanowiec.adocent.document.prose;

import eu.ciechanowiec.adocent.facts.Language;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;
import net.loomchild.segment.srx.SrxDocument;
import net.loomchild.segment.srx.SrxTextIterator;
import net.loomchild.segment.srx.io.Srx2SaxParser;
import org.languagetool.JLanguageTool;

/**
 * The embedded sentence rules with Unicode word boundaries in both checking languages.
 *
 * <p>Java's default word boundary recognizes only ASCII word characters. An abbreviation rule
 * can therefore match the tail of a word after a non-ASCII letter. Each boundary assertion gets
 * its own Unicode flag so that whitespace, digits and the rest of the rule retain their original
 * meanings. The private SRX document retains the embedded rule order and language mappings.
 */
@UtilityClass
public final class SentenceBoundaries {

    /*
     * The embedded rules write a boundary assertion as these two characters, read literally here.
     * It is declared before the rules, which are built with it while the class initializes.
     */
    private static final Pattern ASCII_BOUNDARY = Pattern.compile(Pattern.quote("\\b"));

    private static final SrxDocument RULES = rules();

    /**
     * Finds sentence boundaries without changing any character of the supplied text.
     *
     * <p>The mapping ending in {@code _two} follows the embedded tokenizer's default: two line
     * breaks mark a paragraph, while a single line break can continue a sentence.
     *
     * @param text     the source view to segment
     * @param language the checking language whose embedded rules apply
     * @return the consecutive source pieces, including their original whitespace
     */
    public static List<String> in(String text, Language language) {
        SrxTextIterator iterator = new SrxTextIterator(RULES, language.label() + "_two", text);
        List<String> found = new ArrayList<>();
        while (iterator.hasNext()) {
            found.add(iterator.next());
        }
        return List.copyOf(found);
    }

    private static SrxDocument rules() {
        URL resource = Optional.ofNullable(JLanguageTool.class.getResource("/org/languagetool/resource/segment.srx"))
            .orElseThrow(() -> new IllegalStateException("Missing embedded sentence rules"));
        try (InputStream stream = resource.openStream()) {
            String original = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            String corrected = ASCII_BOUNDARY.matcher(original).replaceAll(Matcher.quoteReplacement("(?U:\\b)"));
            return new Srx2SaxParser(Map.of(Srx2SaxParser.VALIDATE_PARAMETER, true))
                .parse(new StringReader(corrected));
        } catch (IOException exception) {
            throw new UncheckedIOException("Unable to read embedded sentence rules", exception);
        }
    }
}
