package eu.ciechanowiec.adocent.report;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.PrintWriter;
import java.io.StringWriter;
import org.junit.jupiter.api.Test;

class StreamConsoleTest {

    /*
     * A diagnostic quotes values of the files it is about, and whoever wrote those files must not be able
     * to move the cursor or change the title of the terminal.
     */
    @Test
    void writesNoControlCharacterOfAQuotedValue() {
        StringWriter diagnostics = new StringWriter();
        new StreamConsole(new PrintWriter(new StringWriter()), new PrintWriter(diagnostics), new Terminal(false, false))
            .report("eol is \033]0;owned\007 and\rlf\n\tsecond line");
        assertEquals(
            new Decoration(false).failed() + "eol is ?]0;owned? and?lf\n\tsecond line" + System.lineSeparator(),
            diagnostics.toString()
        );
    }
}
