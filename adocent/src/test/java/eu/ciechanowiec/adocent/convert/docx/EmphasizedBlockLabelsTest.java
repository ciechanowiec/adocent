package eu.ciechanowiec.adocent.convert.docx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * The label of a block is marked and anchored, and only where the written document would not
 * distinguish it.
 */
class EmphasizedBlockLabelsTest {

    @Test
    void marksTheLabelOfAFormalParagraph() {
        String docbook = """
            <formalpara>
            <title>Listing label</title>
            <para>
            <programlisting>int a = 1;</programlisting>
            </para>
            </formalpara>""";
        assertEquals(
            """
                <formalpara>
                <title><anchor xml:id="adocentlabel1"/><emphasis>Listing label</emphasis></title>
                <para>
                <programlisting>int a = 1;</programlisting>
                </para>
                </formalpara>""",
            EmphasizedBlockLabels.applied(docbook)
        );
    }

    @Test
    void marksTheLabelOfAQuotation() {
        String docbook = """
            <blockquote>
            <title>Quote label</title>
            <simpara>quoted</simpara>
            </blockquote>""";
        assertEquals(
            """
                <blockquote>
                <title><anchor xml:id="adocentlabel1"/><emphasis>Quote label</emphasis></title>
                <simpara>quoted</simpara>
                </blockquote>""",
            EmphasizedBlockLabels.applied(docbook)
        );
    }

    @Test
    void leavesTheLabelOfAnExampleUpright() {
        String docbook = """
            <example>
            <title>Example label</title>
            <simpara>body</simpara>
            </example>""";
        assertEquals(docbook, EmphasizedBlockLabels.applied(docbook));
    }

    @Test
    void marksTheLabelOfATableWithAttributes() {
        String table = """
            <table frame="all">
            <title>Table label</title>
            <tgroup cols="1"/>
            </table>""";
        assertEquals(
            table.replace(
                "<title>Table label</title>",
                "<title><anchor xml:id=\"adocentlabel1\"/><emphasis>Table label</emphasis></title>"
            ),
            EmphasizedBlockLabels.applied(table)
        );
    }

    @Test
    void leavesTheLabelOfAFigureThatReachesItsOwnStyle() {
        String figure = """
            <figure>
            <title>Figure label</title>
            <mediaobject/>
            </figure>""";
        assertEquals(figure, EmphasizedBlockLabels.applied(figure));
    }

    @Test
    void leavesTheTitleOfASection() {
        String docbook = """
            <section xml:id="s">
            <title>Section title</title>
            <simpara>text</simpara>
            </section>""";
        assertEquals(docbook, EmphasizedBlockLabels.applied(docbook));
    }

    @Test
    void marksALabelOnceWhereTheSourceEmphasizedAllOfIt() {
        String docbook = """
            <formalpara>
            <title><emphasis>Already marked</emphasis></title>
            <para/>
            </formalpara>""";
        assertEquals(
            """
                <formalpara>
                <title><anchor xml:id="adocentlabel1"/><emphasis>Already marked</emphasis></title>
                <para/>
                </formalpara>""",
            EmphasizedBlockLabels.applied(docbook)
        );
    }

    @Test
    void marksTheWholeOfALabelWhoseSourceEmphasizedOnlyItsStart() {
        String docbook = "<formalpara><title><emphasis>Partly</emphasis> marked</title><para/></formalpara>";
        assertEquals(
            "<formalpara><title><anchor xml:id=\"adocentlabel1\"/><emphasis><emphasis>Partly</emphasis> marked"
                + "</emphasis></title><para/></formalpara>",
            EmphasizedBlockLabels.applied(docbook)
        );
    }

    @Test
    void marksTheTitlesOfAnAdmonitionASidebarAndAListOfCallouts() {
        String docbook = "<warning role=\"r\"><title>Mind</title></warning><sidebar><title>Aside</title></sidebar>"
            + "<calloutlist><title>Notes</title></calloutlist>";
        assertEquals(
            "<warning role=\"r\"><title><anchor xml:id=\"adocentlabel1\"/><emphasis>Mind</emphasis></title></warning>"
                + "<sidebar><title><anchor xml:id=\"adocentlabel2\"/><emphasis>Aside</emphasis></title></sidebar>"
                + "<calloutlist><title><anchor xml:id=\"adocentlabel3\"/><emphasis>Notes</emphasis></title>"
                + "</calloutlist>",
            EmphasizedBlockLabels.applied(docbook)
        );
    }

    @Test
    void anchorsPastAnAnchorTheSourceAlreadySays() {
        String docbook = """
            <formalpara>
            <title>adocentlabel1 explained</title>
            <para/>
            </formalpara>""";
        String applied = EmphasizedBlockLabels.applied(docbook);
        assertTrue(applied.contains("<anchor xml:id=\"adocentlabelx1\"/>"), applied);
    }

    @Test
    void marksEveryLabelOfADocumentThatCarriesSeveral() {
        String docbook = """
            <formalpara><title>First</title><para/></formalpara>
            <example><title>Second</title></example>
            <blockquote><title>Third</title></blockquote>""";
        assertEquals(
            """
                <formalpara><title><anchor xml:id="adocentlabel1"/><emphasis>First</emphasis></title>\
                <para/></formalpara>
                <example><title>Second</title></example>
                <blockquote><title><anchor xml:id="adocentlabel2"/><emphasis>Third</emphasis></title>\
                </blockquote>""",
            EmphasizedBlockLabels.applied(docbook)
        );
    }
}
