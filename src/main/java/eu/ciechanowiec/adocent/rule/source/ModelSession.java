package eu.ciechanowiec.adocent.rule.source;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;
import ai.onnxruntime.TensorInfo;
import java.nio.file.Path;
import java.util.Map;

/**
 * One recognition model, opened and ready to be run.
 *
 * <p>A model is run the same way every time: on one thread, with its operators in the order the
 * graph states them, and with the deterministic kernels the runtime offers. That is what makes the
 * text a picture is read as the same text on every run and every machine the runtime supports the
 * same way, which a verdict about a quote has to be able to count on.
 */
final class ModelSession {

    private static final String INPUT = "x";

    private static final int FIRST = 0;

    private static final int INTRA_OP_THREADS = 1;

    private static final int INTER_OP_THREADS = 1;

    private final OrtSession session;

    /**
     * Opens a model, which stays open for the rest of the run.
     *
     * @param model the model file
     * @throws OrtException when the runtime cannot open the model
     */
    ModelSession(Path model) throws OrtException {
        try (OrtSession.SessionOptions options = new OrtSession.SessionOptions()) {
            options.setIntraOpNumThreads(INTRA_OP_THREADS);
            options.setInterOpNumThreads(INTER_OP_THREADS);
            options.setExecutionMode(OrtSession.SessionOptions.ExecutionMode.SEQUENTIAL);
            options.setDeterministicCompute(true);
            this.session = OrtEnvironment.getEnvironment().createSession(model.toString(), options);
        }
    }

    /**
     * Runs the model over one input.
     *
     * @param input what the model reads
     * @return the first thing the model answers with
     * @throws OrtException when the runtime cannot run the model over the input
     */
    Tensor run(Tensor input) throws OrtException {
        try (
            OnnxTensor fed = OnnxTensor.createTensor(OrtEnvironment.getEnvironment(), input.buffer(), input.shape());
            OrtSession.Result result = this.session.run(Map.of(INPUT, fed))
        ) {
            return Tensor.read(
                ((OnnxTensor) result.get(FIRST)).getFloatBuffer(),
                ((TensorInfo) result.get(FIRST).getInfo()).getShape()
            );
        }
    }
}
