package com.smartattendance.recognition;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.bytedeco.javacpp.FloatPointer;
import org.bytedeco.opencv.opencv_core.Mat;
import org.bytedeco.opencv.opencv_objdetect.FaceRecognizerSF;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class FaceEmbeddingExtractor {

    public static final int EMBEDDING_DIM = 128;

    @Value("${face.model.path}")
    private String modelPath;

    private FaceRecognizerSF recognizer;
    private boolean available = false;

    @PostConstruct
    public void init() {
        String modelFile = modelPath + "face_recognition_sface_2021dec.onnx";
        try {
            recognizer = FaceRecognizerSF.create(modelFile, "");
            available = true;
            log.info("FaceEmbeddingExtractor: FaceRecognizerSF (SFace) loaded from {}", modelPath);
        } catch (Exception e) {
            log.warn("FaceEmbeddingExtractor: could not load SFace from '{}' — embedding unavailable.", modelFile, e);
        }
    }

    public boolean isAvailable() {
        return available;
    }

    public synchronized float[] extractEmbedding(Mat srcImage, Mat faceRow) {
        Mat aligned = new Mat();
        recognizer.alignCrop(srcImage, faceRow, aligned);

        Mat feature = new Mat();
        recognizer.feature(aligned, feature);
        aligned.release();

        int dim = (int) feature.total();
        float[] embedding = new float[dim];
        try {
            new FloatPointer(feature.data()).get(embedding);
        } finally {
            feature.release();
        }

        if (dim > 0) {
            log.info("SFace embedding: dim={} first4=[{},{},{},{}]",
                    dim,
                    String.format("%.4f", embedding[0]),
                    String.format("%.4f", dim > 1 ? embedding[1] : 0f),
                    String.format("%.4f", dim > 2 ? embedding[2] : 0f),
                    String.format("%.4f", dim > 3 ? embedding[3] : 0f));
        }

        return embedding;
    }
}
