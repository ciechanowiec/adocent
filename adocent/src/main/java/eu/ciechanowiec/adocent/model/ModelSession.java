package eu.ciechanowiec.adocent.model;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;
import ai.onnxruntime.TensorInfo;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * One model, opened and ready to be run.
 *
 * <p>A model is run the same way every time: on one thread, with its operators in the order the
 * graph states them, and with the deterministic kernels the runtime offers. That is what makes the
 * text a picture is read as, or the numbers a sentence is read as, the same on every run and every
 * machine the runtime supports the same way, which a verdict has to be able to count on.
 *
 * <p>The whole-number blocks a text model reads are fed by name, because such a model reads several.
 * The runtime, while it probes the processor it starts on and picks the kernels a model runs with,
 * may write a warning of its own to the standard error stream of the process, so the stream is
 * muted while a model is opened.
 */
public final class ModelSession {

    private static final String INPUT = "x";

    private static final int FIRST = 0;

    private static final int INTRA_OP_THREADS = 1;

    private static final int INTER_OP_THREADS = 1;

    private final OrtSession session;

    private ModelSession(OrtEnvironment environment, byte[] model) throws OrtException {
        try (OrtSession.SessionOptions options = new OrtSession.SessionOptions()) {
            options.setIntraOpNumThreads(INTRA_OP_THREADS);
            options.setInterOpNumThreads(INTER_OP_THREADS);
            options.setExecutionMode(OrtSession.SessionOptions.ExecutionMode.SEQUENTIAL);
            options.setDeterministicCompute(true);
            this.session = environment.createSession(model, options);
        }
    }

    /**
     * Opens a model, which stays open for the rest of the run.
     *
     * @param name  what the model is called where a run reports on it
     * @param model every byte of the model
     * @return the opened model
     * @throws FailedRunException when the runtime cannot open the model
     */
    public static ModelSession opened(String name, byte[] model) {
        return MutedErrorStream.muted(() -> started(name, model));
    }

    private static ModelSession started(String name, byte[] model) {
        try {
            return new ModelSession(ModelRuntime.environment(), model);
        } catch (OrtException exception) {
            throw new FailedRunException(
                "The model %s could not be opened: %s".formatted(name, exception.getMessage()), exception
            );
        }
    }

    /**
     * Runs the model over one block of floating-point values, fed as the one input the model reads.
     *
     * @param input what the model reads
     * @return the first thing the model answers with
     * @throws OrtException when the runtime cannot run the model over the input
     */
    public Tensor run(Tensor input) throws OrtException {
        try (
            OnnxTensor fed = OnnxTensor.createTensor(ModelRuntime.environment(), input.buffer(), input.shape())
        ) {
            return this.answered(Map.of(INPUT, fed));
        }
    }

    /**
     * Runs the model over blocks of whole-number values, each fed as the input it is named after.
     *
     * @param inputs what the model reads, by the name of the input each block feeds
     * @return the first thing the model answers with
     * @throws OrtException when the runtime cannot run the model over the inputs
     */
    public Tensor run(Map<String, TokenTensor> inputs) throws OrtException {
        Map<String, OnnxTensor> fed = new LinkedHashMap<>();
        try {
            for (Map.Entry<String, TokenTensor> input : inputs.entrySet()) {
                fed.put(input.getKey(), created(input.getValue()));
            }
            return this.answered(fed);
        } finally {
            fed.values().forEach(OnnxTensor::close);
        }
    }

    private Tensor answered(Map<String, OnnxTensor> fed) throws OrtException {
        try (OrtSession.Result result = this.session.run(fed)) {
            return Tensor.read(
                ((OnnxTensor) result.get(FIRST)).getFloatBuffer(),
                ((TensorInfo) result.get(FIRST).getInfo()).getShape()
            );
        }
    }

    private static OnnxTensor created(TokenTensor tensor) throws OrtException {
        return OnnxTensor.createTensor(ModelRuntime.environment(), tensor.buffer(), tensor.shape());
    }
}
