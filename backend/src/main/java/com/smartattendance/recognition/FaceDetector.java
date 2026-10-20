package com.smartattendance.recognition;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.bytedeco.javacpp.indexer.FloatIndexer;
import org.bytedeco.opencv.opencv_core.Mat;
import org.bytedeco.opencv.opencv_core.Rect;
import org.bytedeco.opencv.opencv_core.Size;
import org.bytedeco.opencv.opencv_objdetect.FaceDetectorYN;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import static org.bytedeco.opencv.global.opencv_imgproc.resize;

/**
 * Detects and crops a face from an image using the YuNet model.
 *
 * <p>Model file required in {@code face.model.path}:
 * <ul>
 *   <li>{@code face_detection_yunet_2023mar.onnx} — lightweight ONNX face detector (~227 KB)</li>
 * </ul>
 *
 * <p>If the model file is absent, {@link #isAvailable()} returns {@code false} and
 * the application continues to start normally — face recognition is simply unavailable.
 */
@Service
@Slf4j
public class FaceDetector {

    private static final float SCORE_THRESHOLD = 0.9f;
    private static final float NMS_THRESHOLD   = 0.3f;
    private static final int   TOP_K           = 5000;
    /** Fixed detection input size — avoids setInputSize() issues in OpenCV 4.7.0. */
    private static final int DETECT_SIZE = 640;

    @Value("${face.model.path}")
    private String modelPath;

    private FaceDetectorYN detector;
    private boolean available = false;

    @PostConstruct
    public void init() {
        String modelFile = modelPath + "face_detection_yunet_2023mar.onnx";
        try {
            // Initial input size is updated per-image in detectAndCrop()
            // backend_id=0 (default CPU), target_id=0 (CPU)
            detector = FaceDetectorYN.create(modelFile, "",
                                              new Size(DETECT_SIZE, DETECT_SIZE),
                                              SCORE_THRESHOLD, NMS_THRESHOLD, TOP_K, 0, 0);
            available = true;
            log.info("FaceDetector: YuNet model loaded from {}", modelPath);
        } catch (Exception e) {
            log.warn("FaceDetector: YuNet model not found at '{}' — face detection unavailable. " +
                     "Place face_detection_yunet_2023mar.onnx in the models/ directory.", modelFile);
        }
    }

    public boolean isAvailable() {
        return available;
    }

    /**
     * Detects the most prominent face in the image and returns the cropped face region.
     *
     * <p>The image is always resized to {@value #DETECT_SIZE}×{@value #DETECT_SIZE} for
     * detection to avoid OpenCV 4.7.0 compatibility issues with dynamic input sizes.
     * Bounding boxes are scaled back to the original image coordinates before cropping.
     *
     * @param image the decoded BGR image Mat
     * @return a cropped Mat containing the face, or {@code null} if no face was detected
     */
    public Mat detectAndCrop(Mat image) {
        int origW = image.cols();
        int origH = image.rows();

        Mat input = new Mat();
        resize(image, input, new Size(DETECT_SIZE, DETECT_SIZE));

        Mat faces = new Mat();
        int numFaces;
        try {
            numFaces = detector.detect(input, faces);
        } catch (Exception e) {
            // YuNet 2023 uses ONNX ops not fully supported by OpenCV 4.7.0 on some platforms.
            // Return null so the caller falls back to full-image embedding.
            log.debug("FaceDetector: YuNet inference failed — falling back to full image.", e);
            input.release();
            faces.release();
            return null;
        }
        input.release();

        if (numFaces < 1 || faces.empty()) {
            faces.release();
            return null;
        }

        // Output shape: [numFaces × 15]
        // Columns: x1, y1, w, h, lm0x..lm4y, score (col 14)
        FloatIndexer idx = faces.createIndexer();
        int bestRow = 0;
        float bestScore = idx.get(0L, 14L);
        for (int i = 1; i < numFaces; i++) {
            float score = idx.get((long) i, 14L);
            if (score > bestScore) {
                bestScore = score;
                bestRow = i;
            }
        }

        // Scale bounding box from 640×640 back to original image coordinates
        float scaleX = (float) origW / DETECT_SIZE;
        float scaleY = (float) origH / DETECT_SIZE;
        int x = Math.max(0, (int) (idx.get((long) bestRow, 0L) * scaleX));
        int y = Math.max(0, (int) (idx.get((long) bestRow, 1L) * scaleY));
        int w = (int) (idx.get((long) bestRow, 2L) * scaleX);
        int h = (int) (idx.get((long) bestRow, 3L) * scaleY);
        idx.release();
        faces.release();

        return cropFaceRegion(image, x, y, w, h);
    }

    private Mat cropFaceRegion(Mat image, int x, int y, int w, int h) {
        w = Math.min(w, image.cols() - x);
        h = Math.min(h, image.rows() - y);
        if (w <= 0 || h <= 0) {
            return null;
        }
        Mat roi = new Mat(image, new Rect(x, y, w, h));
        try {
            return roi.clone();
        } finally {
            roi.release();
        }
    }
}
