package eu.ciechanowiec.adocent.rule.source;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/**
 * One call of the recognizer over what it is pointed at.
 *
 * <p>The recognizer is pointed either at one picture or at a plain-text file listing the pictures to
 * read one under the other, which is how the pages of one document are recognized in one call. Every
 * call names the English and Polish language data and declares the resolution of what it reads,
 * because a picture that says nothing about its resolution would otherwise be read as a coarse one.
 *
 * @param input the picture, or the list of pictures, the recognizer reads
 */
record Recognition(Path input) {

    private static final String RECOGNIZER = "tesseract";

    private static final String SAID = "-";

    private static final String LANGUAGE = "-l";

    private static final String TRAINED = "eng+pol";

    private static final String RESOLUTION = "--dpi";

    private static final String DOTS_PER_INCH = "300";

    /**
     * Recognizes the text of the input.
     *
     * @return the recognized text, or nothing when the recognizer could not be run or read nothing
     */
    Optional<String> said() {
        return new ToolRun(
            List.of(RECOGNIZER, this.input().toString(), SAID, LANGUAGE, TRAINED, RESOLUTION, DOTS_PER_INCH)
        ).said();
    }
}
