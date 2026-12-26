package eu.ciechanowiec.adocent.convert.docx.numbering;

import eu.ciechanowiec.adocent.convert.docx.wordml.DocxArchive;
import eu.ciechanowiec.adocent.convert.docx.wordml.PartTransform;
import eu.ciechanowiec.adocent.convert.docx.wordml.StyleFonts;
import java.util.List;
import lombok.experimental.UtilityClass;

/**
 * Everything corrected in the numbering of a converted DOCX, in the order it is corrected.
 *
 * <p>The order carries meaning. The numbering of headings goes in before the numbering of ordered
 * lists is unified, so that the shape the headings were given is already standing when the ordered
 * shapes are gathered up and can be told apart from them.
 */
@UtilityClass
public final class NumberingCorrections {

    /**
     * Names everything corrected in the numbering, in order.
     *
     * @param archive the converted document carrying its reference fonts and styles
     * @return the corrections to apply, first to last
     */
    public static List<PartTransform> all(DocxArchive archive) {
        StyleFonts styles = new StyleFonts(archive.text("word/styles.xml"));
        return List.of(
            new CompatNamespaces(),
            new HeadingNumbering(styles),
            new UnifiedOrderedLists(),
            new AlignedBulletLists(),
            new NumberingFontAliases(styles, new FontAliases(archive))
        );
    }
}
