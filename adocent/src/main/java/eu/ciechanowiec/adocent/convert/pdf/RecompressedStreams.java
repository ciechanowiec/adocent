package eu.ciechanowiec.adocent.convert.pdf;

import java.util.ArrayList;
import java.util.List;

/**
 * The streams of one PDF, deflated again side by side.
 *
 * <p>Deflating the pictures of a document at the strongest level takes most of the time its compaction
 * takes, and each stream is deflated without a look at any other. The PDF library reads and writes every
 * stream of a document through one file and one cache, which only one thread at a time may use. The
 * streams are therefore decoded one after the other, deflated side by side, and written back one after
 * the other, in the order they are listed in. Every stream comes out as the bytes it would come out as
 * alone.
 *
 * <p>Decoded pictures are large, so the streams are taken a batch at a time. A batch ends with the stream
 * that brings the bytes it holds to its limit, and what it held is let go before the next one is decoded.
 *
 * @param streams the streams to deflate again
 * @param batch   how many decoded bytes a batch holds before it is written
 */
record RecompressedStreams(List<RecompressedStream> streams, long batch) {

    private static final long BATCH = 128L * 1024 * 1024;

    RecompressedStreams {
        streams = List.copyOf(streams);
    }

    /**
     * Takes streams to be deflated in batches a run has the memory for.
     *
     * @param streams the streams to deflate again
     */
    RecompressedStreams(List<RecompressedStream> streams) {
        this(streams, BATCH);
    }

    /**
     * Deflates every stream again and writes it back in place.
     *
     * <p>A stream that cannot be decoded raises the exception the PDF library reports for it.
     */
    void deflated() {
        List<byte[]> decoded = new ArrayList<>();
        int first = 0;
        long held = 0;
        for (int at = 0; at < this.streams().size(); at += 1) {
            byte[] content = this.streams().get(at).decoded();
            decoded.add(content);
            held += content.length;
            if (held >= this.batch()) {
                this.written(first, decoded);
                decoded.clear();
                first = at + 1;
                held = 0;
            }
        }
        this.written(first, decoded);
    }

    /*
     * Writes one batch, whose streams follow each other from the first one given.
     */
    private void written(int first, List<byte[]> decoded) {
        List<byte[]> deflated = decoded.parallelStream().map(RecompressedStream::deflated).toList();
        for (int at = 0; at < deflated.size(); at += 1) {
            this.streams().get(first + at).replacedBy(deflated.get(at));
        }
    }
}
