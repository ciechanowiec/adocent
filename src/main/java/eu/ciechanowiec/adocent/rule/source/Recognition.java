package eu.ciechanowiec.adocent.rule.source;

import ai.onnxruntime.OrtException;
import eu.ciechanowiec.adocent.model.Tensor;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The text of one picture, read by the recognition models.
 *
 * <p>The picture is normalized, the boxes of text in it are found by the detector and put in
 * reading order, and each box is read by the reader. The boxes of one row are handed back side by
 * side and the rows one under the other, which is the shape a quote check reads text in.
 *
 * <p>A picture the runtime fails over is a picture no text was read in, and nothing is raised over
 * it: the quote check reports the source as one to be verified by eye. The models themselves
 * being missing or altered is another matter, and ends the run.
 *
 * @param picture the picture to read
 */
record Recognition(BufferedImage picture) {

    private static final String LINE_BREAK = "\n";

    private static final String BLANK = " ";

    /**
     * Reads the text of the picture.
     *
     * @return the text, or nothing when no line was read
     */
    Optional<String> said() {
        try {
            return this.read(RecognitionModels.installed());
        } catch (OrtException _) {
            return Optional.empty();
        }
    }

    private Optional<String> read(RecognitionModels models) throws OrtException {
        NormalizedPicture normalized = NormalizedPicture.of(this.picture());
        DetectorInput input = new DetectorInput(normalized);
        List<List<TextBox>> rows = new LineOrder(
            new DetectedBoxes(models.detector().run(input.tensor()), input).found()
        )
            .rows();
        CtcDecoding decoding = CtcDecoding.of(models.characters());
        List<String> lines = new ArrayList<>();
        for (List<TextBox> row : rows) {
            List<String> words = wordsOf(row, normalized, models, decoding);
            if (!words.isEmpty()) {
                lines.add(String.join(BLANK, words));
            }
        }
        return lines.isEmpty() ? Optional.empty() : Optional.of(String.join(LINE_BREAK, lines));
    }

    private static List<String> wordsOf(
        List<TextBox> row, NormalizedPicture normalized, RecognitionModels models, CtcDecoding decoding
    ) throws OrtException {
        List<String> words = new ArrayList<>();
        for (TextBox box : row) {
            String word = decoding.decoded(models.reader().run(readerInput(normalized, box)));
            if (!word.isBlank()) {
                words.add(word);
            }
        }
        return words;
    }

    private static Tensor readerInput(NormalizedPicture normalized, TextBox box) {
        return new ReaderInput(new LineCrop(normalized, box).cropped()).tensor();
    }
}
