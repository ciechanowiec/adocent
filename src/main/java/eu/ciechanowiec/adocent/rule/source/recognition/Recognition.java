package eu.ciechanowiec.adocent.rule.source.recognition;

import ai.onnxruntime.OrtException;
import eu.ciechanowiec.adocent.model.ModelSession;
import eu.ciechanowiec.adocent.model.Tensor;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import lombok.SneakyThrows;

/**
 * The text of one picture, read by the recognition models.
 *
 * <p>The picture is normalized, the boxes of text in it are found by the detector and put in
 * reading order, and each box is read by the reader. The boxes of one row are handed back side by
 * side and the rows one under the other, and once more with the columns of each table one after the other.
 *
 * <p>The boxes are read side by side, because reading one takes little memory and a page holds many.
 * Finding them takes a great deal, so only a few pictures are searched at once, as {@link DetectorTurns}
 * decides. Neither changes what is read, because a model reads the same input as the same text
 * whichever thread runs it.
 *
 * <p>A picture the runtime fails over is a picture no text was read in, and nothing is raised over
 * it: the quote check reports the source as one to be verified by eye. The models themselves
 * being missing or altered is another matter, and ends the run.
 *
 * @param picture the picture to read
 */
record Recognition(BufferedImage picture) {

    /**
     * Reads the text of the picture.
     *
     * @return the text, or nothing when no line was read
     */
    Optional<RecognizedText> said() {
        try {
            return this.read(RecognitionModels.installed());
        } catch (OrtException _) {
            return Optional.empty();
        }
    }

    private Optional<RecognizedText> read(RecognitionModels models) throws OrtException {
        NormalizedPicture normalized = NormalizedPicture.of(this.picture());
        DetectorInput input = new DetectorInput(normalized);
        List<List<TextBox>> rows = new LineOrder(
            new DetectedBoxes(DetectorTurns.taken(models.detector(), input), input).found()
        ).rows();
        CtcDecoding decoding = CtcDecoding.of(models.characters());
        List<List<ReadLine>> read = rows.parallelStream()
            .map(row -> linesOf(row, normalized, models, decoding))
            .filter(Predicate.not(List::isEmpty))
            .toList();
        return read.isEmpty() ? Optional.empty() : Optional.of(RecognizedText.of(read));
    }

    private static List<ReadLine> linesOf(
        List<TextBox> row, NormalizedPicture normalized, RecognitionModels models, CtcDecoding decoding
    ) {
        return row.parallelStream()
            .map(box -> new ReadLine(box, decoding.decoded(answered(models.reader(), readerInput(normalized, box)))))
            .filter(Predicate.not(ReadLine::blank))
            .toList();
    }

    /*
     * A failure of the runtime stops the reading of the whole picture, wherever it is raised, so it is
     * passed on as it is.
     */
    @SneakyThrows
    private static Tensor answered(ModelSession reader, Tensor line) {
        return reader.run(line);
    }

    private static Tensor readerInput(NormalizedPicture normalized, TextBox box) {
        return new ReaderInput(new LineCrop(normalized, box).cropped()).tensor();
    }
}
