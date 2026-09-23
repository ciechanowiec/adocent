package eu.ciechanowiec.adocent.model;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import ai.onnxruntime.OrtException;
import java.io.InputStream;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ModelSessionTest {

    private static final long[] LEFT = {-2L, 0L, 5L};

    private static final long[] RIGHT = {4L, 1L, -1L};

    private static final long WIDTH = 3;

    @Test
    @SneakyThrows
    void executesNamedIntegerInputsDeterministically(@TempDir Path root) {
        ModelSession session = session(root);
        Map<String, TokenTensor> inputs = Map.of(
            "left", new TokenTensor(LEFT, WIDTH), "right", new TokenTensor(RIGHT, WIDTH)
        );
        Tensor first = session.run(inputs);
        Tensor second = session.run(inputs);
        assertArrayEquals(new long[] {WIDTH}, first.shape());
        assertArrayEquals(new float[] {2F, 1F, 4F}, values(first));
        assertArrayEquals(values(first), values(second));
        Tensor changed = session.run(
            Map.of("left", new TokenTensor(RIGHT, WIDTH), "right", new TokenTensor(RIGHT, WIDTH))
        );
        assertArrayEquals(new float[] {8F, 2F, -2F}, values(changed));
    }

    @Test
    @SneakyThrows
    void reportsMissingInputsAndRetainsAUsableSession(@TempDir Path root) {
        ModelSession session = session(root);
        assertThrows(OrtException.class, () -> session.run(Map.of("left", new TokenTensor(LEFT, WIDTH))));
        Tensor valid = session.run(
            Map.of("left", new TokenTensor(LEFT, WIDTH), "right", new TokenTensor(RIGHT, WIDTH))
        );
        assertArrayEquals(new float[] {2F, 1F, 4F}, values(valid));
    }

    private static float[] values(Tensor tensor) {
        float[] values = new float[Math.toIntExact(tensor.extent(0))];
        tensor.buffer().get(values);
        return values;
    }

    @SneakyThrows
    private static ModelSession session(Path root) {
        URL resource = Optional.ofNullable(ModelSessionTest.class.getResource("/model/integer-sum.onnx.base64"))
            .orElseThrow();
        Path model = root.resolve("integer-sum.onnx");
        try (InputStream input = resource.openStream()) {
            Files.write(model, Base64.getMimeDecoder().decode(input.readAllBytes()));
        }
        return ModelSession.opened(model);
    }
}
