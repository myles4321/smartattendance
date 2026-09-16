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
import static org.bytedeco.opencv.global.opencv_dnn.readNetFromTorch;
import static org.bytedeco.opencv.global.opencv_imgproc.resize;

/**
 * Extracts a 128-dimensional face embedding using the OpenFace neural network.
 *
 * <p>Model file required in {@code face.model.path}:
 * <ul>
 *   <li>{@code openface.nn4.small2.v1.t7} — pretrained OpenFace Torch model</li>
 * </ul>
 *
 * <p>If the model file is absent, {@link #isAvailable()} returns {@code false} and
 * the application continues to start normally.
 */
@Service
@Slf4j
public class FaceEmbeddingExtractor {

    /** OpenFace expects 96×96 input images. */
    private static final int INPUT_SIZE = 96;
    /** OpenFace produces a 128-dimensional embedding vector. */
    public static final int EMBEDDING_DIM = 128;

    @Value("${face.model.path}")
    private String modelPath;

    private Net net;
    private boolean available = false;

    @PostConstruct
    public void init() {
        String torchModelPath = modelPath + "openface.nn4.small2.v1.t7";
        try {
            net = readNetFromTorch(torchModelPath);
            if (net.empty()) {
                log.warn("FaceEmbeddingExtractor: model loaded but net is empty — embedding extraction unavailable.");
                return;
            }
            available = true;
            log.info("FaceEmbeddingExtractor: OpenFace model loaded successfully from {}", modelPath);
        } catch (Exception e) {
            log.warn("FaceEmbeddingExtractor: model file not found at '{}openface.nn4.small2.v1.t7' " +
                     "— embedding extraction unavailable.", modelPath);
        }
    }

    public boolean isAvailable() {
        return available;
    }

    /**
     * Extracts a 128-dimensional embedding from a cropped face image.
     *
     * @param croppedFace a BGR Mat of the face region (any size — will be resized internally)
     * @return a 128-element float array representing the face embedding
     */
    public float[] extractEmbedding(Mat croppedFace) {
        Mat resized = new Mat();
        resize(croppedFace, resized, new Size(INPUT_SIZE, INPUT_SIZE));

        // Scale pixel values to [0, 1] and create a DNN input blob.
        // swapRB=true because OpenFace was trained on RGB images, OpenCV uses BGR.
        Mat blob = blobFromImage(resized, 1.0 / 255.0, new Size(INPUT_SIZE, INPUT_SIZE),
                new Scalar(0, 0, 0, 0), true, false, CV_32F);
        resized.release();

        net.setInput(blob);
        Mat embeddingMat = net.forward();
        blob.release();

        float[] embedding = new float[EMBEDDING_DIM];
        try {
            new FloatPointer(embeddingMat).get(embedding);
        } finally {
            embeddingMat.release();
        }

        return embedding;
    }
}
