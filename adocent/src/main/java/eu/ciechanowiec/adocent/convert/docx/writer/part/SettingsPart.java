package eu.ciechanowiec.adocent.convert.docx.writer.part;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.Nodes;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.PartMarkup;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.WordNamespaces;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.w3c.dom.Element;

/**
 * The settings of a converted document, taken from its reference document.
 *
 * <p>Every setting of the main namespace the reference document makes is kept, written in the order
 * the format prescribes, except the note settings, which the corrections of a conversion decide. A
 * small set of settings every document carries is taken from the reference document adocent carries
 * where the reference document leaves one out. Settings of other namespaces, such as the settings of
 * mathematics, are not carried.
 *
 * @param reference the settings part of the reference document
 * @param defaults  the settings part of the reference document adocent carries
 */
@SuppressFBWarnings(
    justification = "The settings are elements of the parsed reference documents, which the part reads in place",
    value = "EI_EXPOSE_REP"
)
public record SettingsPart(Element reference, Element defaults) {

    private static final List<String> ORDER = List.of(
        "writeProtection", "view", "zoom", "removePersonalInformation", "removeDateAndTime",
        "doNotDisplayPageBoundaries", "displayBackgroundShape", "printPostScriptOverText",
        "printFractionalCharacterWidth", "printFormsData", "embedTrueTypeFonts", "embedSystemFonts",
        "saveSubsetFonts", "saveFormsData", "mirrorMargins", "alignBordersAndEdges", "bordersDoNotSurroundHeader",
        "bordersDoNotSurroundFooter", "gutterAtTop", "hideSpellingErrors", "hideGrammaticalErrors", "proofState",
        "formsDesign", "attachedTemplate", "linkStyles", "stylePaneFormatFilter", "stylePaneSortMethod",
        "documentType", "trackRevisions", "doNotTrackMoves", "doNotTrackFormatting", "autoFormatOverride",
        "styleLockTheme", "styleLockQFSet", "defaultTabStop", "autoHyphenation", "consecutiveHyphenLimit",
        "hyphenationZone", "doNotHyphenateCaps", "showEnvelope", "summaryLength", "clickAndTypeStyle",
        "defaultTableStyle", "evenAndOddHeaders", "bookFoldRevPrinting", "bookFoldPrinting",
        "bookFoldPrintingSheets", "drawingGridHorizontalSpacing", "drawingGridVerticalSpacing",
        "displayHorizontalDrawingGridEvery", "displayVerticalDrawingGridEvery", "doNotUseMarginsForDrawingGridOrigin",
        "drawingGridHorizontalOrigin", "drawingGridVerticalOrigin", "doNotShadeFormData", "noPunctuationKerning",
        "characterSpacingControl", "printTwoOnOne", "strictFirstAndLastChars", "noLineBreaksAfter",
        "noLineBreaksBefore", "savePreviewPicture", "doNotValidateAgainstSchema", "saveInvalidXml",
        "ignoreMixedContent", "alwaysShowPlaceholderText", "doNotDemarcateInvalidXml", "saveXmlDataOnly",
        "useXSLTWhenSaving", "showXMLTags", "alwaysMergeEmptyNamespace", "updateFields", "hdrShapeDefaults",
        "compat", "docVars", "rsids", "attachedSchema", "themeFontLang", "clrSchemeMapping",
        "doNotIncludeSubdocsInStats", "doNotAutoCompressPictures", "forceUpgrade", "captions",
        "readModeInkLockDown", "smartTagType", "shapeDefaults", "doNotEmbedSmartTags", "decimalSymbol",
        "listSeparator"
    );

    private static final Set<String> CARRIED = Set.of(
        "zoom", "embedSystemFonts", "proofState", "stylePaneFormatFilter", "doNotTrackMoves", "defaultTabStop",
        "drawingGridHorizontalSpacing", "drawingGridVerticalSpacing", "displayHorizontalDrawingGridEvery",
        "displayVerticalDrawingGridEvery", "characterSpacingControl", "savePreviewPicture", "rsids",
        "themeFontLang", "clrSchemeMapping", "decimalSymbol", "listSeparator"
    );

    private static final String OPENING = "<w:settings"
        + " xmlns:m=\"http://schemas.openxmlformats.org/officeDocument/2006/math\""
        + " xmlns:o=\"urn:schemas-microsoft-com:office:office\""
        + " xmlns:r=\"" + WordNamespaces.RELATIONSHIP_TYPES + "\""
        + " xmlns:sl=\"http://schemas.openxmlformats.org/schemaLibrary/2006/main\""
        + " xmlns:v=\"urn:schemas-microsoft-com:vml\""
        + " xmlns:w=\"" + WordNamespaces.MAIN + "\""
        + " xmlns:w10=\"urn:schemas-microsoft-com:office:word\">";

    /**
     * Writes the settings part.
     *
     * @return its markup
     */
    public String markup() {
        Map<String, Element> made = settings(this.reference());
        Map<String, Element> carried = settings(this.defaults());
        String written = ORDER.stream()
            .map(name -> Optional.ofNullable(made.get(name)).or(() -> carriedDefault(carried, name)))
            .flatMap(Optional::stream).map(PartMarkup::compact).collect(Collectors.joining());
        return WordNamespaces.DECLARATION + OPENING + written + "</w:settings>";
    }

    private static Optional<Element> carriedDefault(Map<String, Element> carried, String name) {
        return CARRIED.contains(name) ? Optional.ofNullable(carried.get(name)) : Optional.empty();
    }

    private static Map<String, Element> settings(Element root) {
        return Nodes.elements(root).stream().filter(element -> WordNamespaces.MAIN.equals(element.getNamespaceURI()))
            .collect(Collectors.toMap(Element::getLocalName, Function.identity(), (first, _) -> first));
    }
}
