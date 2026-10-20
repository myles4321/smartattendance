package com.smartattendance.recognition;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.bytedeco.javacpp.FloatPointer;
import org.bytedeco.opencv.opencv_core.Mat;
import org.bytedeco.opencv.opencv_core.Scalar;
import org.bytedeco.opencv.opencv_core.Size;
import org.bytedeco.opencv.opencv_dnn.Net;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import static org.bytedeco.opencv.global.opencv_core.CV_32F;
import static org.bytedeco.opencv.global.opencv_dnn.blobFromImage;
import static org.bytedeco.opencv.global.opencv_dnn.readNetFromONNX;
import static org.bytedeco.opencv.global.opencv_imgproc.resize;

/**
 * Extracts a 128-dimensional face embedding using the SFace model (ArcFace loss, OpenCV Zoo).
 *
 * <p>Model file required in {@code face.model.path}:
 * <ul>
 *   <li>{@code face_recognition_sface_2021dec.onnx} — SFace ONNX model (~37 MB)</li>
 * </ul>
 *
 * <p>SFace is significantly more robust to appearance changes (hair, glasses, lighting)
 * than the older OpenFace model it replaces.
 *
 * <p>If the model file is absent, {@link #isAvailable()} returns {@code false} and
 * the application continues to start normally.
 */
@Service
@Slf4j
public class FaceEmbeddingExtractor {

    /** SFace input size. */
    private static final int INPUT_SIZE = 112;
    /** SFace output embedding dimension. */
    public static final int EMBEDDING_DIM = 128;

    // SFace preprocessing: normalize BGR pixels to [-1, 1] using (pixel − 127.5) / 128
    private static final Scalar MEAN  = new Scalar(127.5, 127.5, 127.5, 0);
    private static final double SCALE = 1.0 / 128.0;

    @Value("${face.model.path}")
    private String modelPath;

    private Net net;
    private boolean available = false;

    @PostConstruct
    public void init() {
        String onnxPath = modelPath + "face_recognition_sface_2021dec.onnx";
        try {
            net = readNetFromONNX(onnxPath);
            if (net.empty()) {
                log.warn("FaceEmbeddingExtractor: SFace model loaded but net is empty.");
                return;
            }
            available = true;
            log.info("FaceEmbeddingExtractor: SFace model loaded from {}", modelPath);
        } catch (Exception e) {
            log.warn("FaceEmbeddingExtractor: SFace model not found at '{}' — embedding unavailable. " +
                     "Place face_recognition_sface_2021dec.onnx in the models/ directory.", onnxPath);
        }
    }

    public boolean isAvailable() {
        return available;
    }

    /**
     * Extracts a face embedding using SFace.
     *
     * @param face a BGR Mat of the face region (any size — resized to 112×112 internally)
     * @return a float array representing the face embedding
     */
    public float[] extractEmbedding(Mat face) {
        Mat resized = new Mat();
        resize(face, resized, new Size(INPUT_SIZE, INPUT_SIZE));

        // swapRB=true: OpenCV uses BGR, SFace was trained on RGB
        Mat blob = blobFromImage(resized, SCALE, new Size(INPUT_SIZE, INPUT_SIZE),
                MEAN, true, false, CV_32F);
        resized.release();

        net.setInput(blob);
        Mat embeddingMat = net.forward();
        blob.release();

        int dim = (int) embeddingMat.total();
        float[] embedding = new float[dim];
        try {
            new FloatPointer(embeddingMat).get(embedding);
        } finally {
            embeddingMat.release();
        }

        return embedding;
    }
}
