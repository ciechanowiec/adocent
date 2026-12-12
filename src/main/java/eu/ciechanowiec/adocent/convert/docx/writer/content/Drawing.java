package eu.ciechanowiec.adocent.convert.docx.writer.content;

import eu.ciechanowiec.adocent.convert.docx.writer.picture.Medium;
import eu.ciechanowiec.adocent.convert.docx.writer.picture.PictureExtent;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.XmlText;

/**
 * The run that draws one picture inline, as a word processor lays it out.
 *
 * <p>The drawing is a frame holding the picture, both at the size the picture is drawn at, the picture
 * stretched to fill it, with no fill and no outline of its own. A raster picture is drawn from the part
 * that carries it. A vector picture is drawn from its part by the extension a word processor reads SVG
 * pictures with, at the density of the screen, with no raster picture beside it.
 *
 * @param medium the embedded picture
 * @param extent the size the picture is drawn at
 * @param frame  the number of the frame
 * @param shape  the number of the picture inside the frame
 */
record Drawing(Medium medium, PictureExtent extent, int frame, int shape) {

    /**
     * Writes the run.
     *
     * @param alternative the alternative text the frame is described by
     * @param name        the name the document points at the picture with, which describes the picture
     * @return the markup of the run
     */
    String markup(String alternative, String name) {
        int number = this.medium().number();
        String fill = this.medium().format().vector() ? vector(number)
            : "<a:blip r:embed=\"rId%d\" />".formatted(number);
        return """
            <w:r><w:drawing><wp:inline><wp:extent cx="%1$d" cy="%2$d" />\
            <wp:effectExtent b="0" l="0" r="0" t="0" /><wp:docPr descr="%3$s" title="" id="%4$d" name="Picture" />\
            <a:graphic><a:graphicData uri="http://schemas.openxmlformats.org/drawingml/2006/picture"><pic:pic>\
            <pic:nvPicPr><pic:cNvPr descr="%5$s" id="%6$d" name="Picture" /><pic:cNvPicPr>\
            <a:picLocks noChangeArrowheads="1" noChangeAspect="1" /></pic:cNvPicPr></pic:nvPicPr><pic:blipFill>%7$s\
            <a:stretch><a:fillRect /></a:stretch></pic:blipFill><pic:spPr bwMode="auto"><a:xfrm><a:off x="0" y="0" />\
            <a:ext cx="%1$d" cy="%2$d" /></a:xfrm><a:prstGeom prst="rect"><a:avLst /></a:prstGeom><a:noFill />\
            <a:ln w="9525"><a:noFill /><a:headEnd /><a:tailEnd /></a:ln></pic:spPr></pic:pic></a:graphicData>\
            </a:graphic></wp:inline></w:drawing></w:r>""".formatted(
            this.extent().width(), this.extent().height(), XmlText.escaped(alternative), this.frame(),
            XmlText.escaped(name), this.shape(), fill
        );
    }

    /*
     * Draws a vector picture from its part by the extension a word processor reads SVG pictures with.
     */
    private static String vector(int number) {
        return """
            <a:blip><a:extLst><a:ext uri="{28A0092B-C50C-407E-A947-70E740481C1C}">\
            <a14:useLocalDpi xmlns:a14="http://schemas.microsoft.com/office/drawing/2010/main" val="0" /></a:ext>\
            <a:ext uri="{96DAC541-7B7A-43D3-8B79-37D633B846F1}">\
            <asvg:svgBlip xmlns:asvg="http://schemas.microsoft.com/office/drawing/2016/SVG/main" r:embed="rId%d" />\
            </a:ext></a:extLst></a:blip>""".formatted(number);
    }
}
