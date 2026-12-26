package eu.ciechanowiec.adocent.report;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/*
 * The size of a produced file counts in thousands, because the number is read beside the size the
 * operating system reports for the same file and the two should agree.
 */
class BytesTest {

    private static final long ONE_BYTE_SHORT_OF_A_KILOBYTE = 999;

    private static final long ONE_KILOBYTE = 1000;

    private static final long AN_HTML_FILE = 842_137;

    private static final long ONE_MEGABYTE = 1_000_000;

    private static final long A_PDF_FILE = 1_247_000;

    @Test
    void writesASmallFileInBytes() {
        assertEquals("0 B", new Bytes(0).written());
        assertEquals("999 B", new Bytes(ONE_BYTE_SHORT_OF_A_KILOBYTE).written());
    }

    @Test
    void writesAFileOfThousandsOfBytesInKilobytes() {
        assertEquals("1.0 kB", new Bytes(ONE_KILOBYTE).written());
        assertEquals("842.1 kB", new Bytes(AN_HTML_FILE).written());
    }

    @Test
    void writesALargeFileInMegabytes() {
        assertEquals("1.0 MB", new Bytes(ONE_MEGABYTE).written());
        assertEquals("1.2 MB", new Bytes(A_PDF_FILE).written());
    }
}
