package eu.ciechanowiec.adocent.model;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ai.onnxruntime.OrtException;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.resource.CarriedResource;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;

class ModelSessionTest {

    private static final long[] LEFT = {-2L, 0L, 5L};

    private static final long[] RIGHT = {4L, 1L, -1L};

    private static final long WIDTH = 3;

    private static final String BROKEN = "broken.onnx";

    @Test
    @SneakyThrows
    void executesNamedIntegerInputsDeterministically() {
        ModelSession session = session();
        Map<String, TokenTensor> inputs = Map.of(
            "left", new TokenTensor(LEFT, WIDTH), "right", new TokenTensor(RIGHT, WIDTH)
        );
        Tensor first = session.run(inputs);
        Tensor second = session.run(inputs);
        assertArrayEquals(new long[] {WIDTH}, first.shape());
        assertArrayEquals(new float[] {2.0F, 1.0F, 4.0F}, values(first));
        assertArrayEquals(values(first), values(second));
        Tensor changed = session.run(
            Map.of("left", new TokenTensor(RIGHT, WIDTH), "right", new TokenTensor(RIGHT, WIDTH))
        );
        assertArrayEquals(new float[] {8.0F, 2.0F, -2.0F}, values(changed));
    }

    @Test
    @SneakyThrows
    void reportsMissingInputsAndRetainsAUsableSession() {
        ModelSession session = session();
        assertThrows(OrtException.class, () -> session.run(Map.of("left", new TokenTensor(LEFT, WIDTH))));
        Tensor valid = session.run(
            Map.of("left", new TokenTensor(LEFT, WIDTH), "right", new TokenTensor(RIGHT, WIDTH))
        );
        assertArrayEquals(new float[] {2.0F, 1.0F, 4.0F}, values(valid));
    }

    @Test
    void stopsTheRunOverBytesTheRuntimeCannotOpenAsAModel() {
        byte[] text = "no model".getBytes(StandardCharsets.UTF_8);
        FailedRunException stopped = assertThrows(FailedRunException.class, () -> ModelSession.opened(BROKEN, text));
        String reported = String.valueOf(stopped.getMessage());
        assertTrue(reported.startsWith("The model %s could not be opened".formatted(BROKEN)), reported);
    }

    private static float[] values(Tensor tensor) {
        float[] values = new float[Math.toIntExact(tensor.extent(0))];
        tensor.buffer().get(values);
        return values;
    }

    private static ModelSession session() {
        byte[] encoded = new CarriedResource("/model/integer-sum.onnx.base64").bytes();
        return ModelSession.opened("integer-sum.onnx", Base64.getMimeDecoder().decode(encoded));
    }
}
