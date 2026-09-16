package com.smartattendance.recognition;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.bytedeco.javacpp.FloatPointer;
import org.bytedeco.opencv.opencv_core.Mat;
import org.bytedeco.opencv.opencv_core.Rect;
import org.bytedeco.opencv.opencv_core.Scalar;
import org.bytedeco.opencv.opencv_core.Size;
import org.bytedeco.opencv.opencv_dnn.Net;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import static org.bytedeco.opencv.global.opencv_core.CV_32F;
import static org.bytedeco.opencv.global.opencv_dnn.blobFromImage;
import static org.bytedeco.opencv.global.opencv_dnn.readNetFromCaffe;

/**
 * Detects and crops a face from an image using the ResNet-10 SSD model.
 *
 * <p>Model files required in {@code face.model.path}:
 * <ul>
 *   <li>{@code deploy.prototxt} — network architecture definition</li>
 *   <li>{@code res10_300x300_ssd_iter_140000.caffemodel} — pretrained weights</li>
 * </ul>
 *
 * <p>If model files are absent, {@link #isAvailable()} returns {@code false} and
 * the application continues to start normally — face recognition is simply unavailable.
 */
@Service
@Slf4j
public class FaceDetector {

    private static final double DETECTION_CONFIDENCE_THRESHOLD = 0.5;
    private static final int BLOB_SIZE = 300;
    // Mean subtraction values for the SSD face model (BGR order)
    private static final Scalar SSD_MEAN = new Scalar(104.0, 177.0, 123.0, 0.0);

    @Value("${face.model.path}")
    private String modelPath;

    private Net net;
    private boolean available = false;

    @PostConstruct
    public void init() {
        String protoPath  = modelPath + "deploy.prototxt";
        String modelFile  = modelPath + "res10_300x300_ssd_iter_140000.caffemodel";
        try {
            net = readNetFromCaffe(protoPath, modelFile);
            if (net.empty()) {
                log.warn("FaceDetector: model loaded but net is empty — face detection unavailable.");
                return;
            }
            available = true;
            log.info("FaceDetector: SSD model loaded successfully from {}", modelPath);
        } catch (Exception e) {
            log.warn("FaceDetector: model files not found at '{}' — face detection unavailable. " +
                     "Place deploy.prototxt and res10_300x300_ssd_iter_140000.caffemodel in the models/ directory.",
                     modelPath);
        }
    }

    public boolean isAvailable() {
        return available;
    }

    /**
     * Detects the most prominent face in the image and returns the cropped face region.
     *
     * @param image the decoded BGR image Mat
     * @return a cropped Mat containing the face, or {@code null} if no face was detected
     */
    public Mat detectAndCrop(Mat image) {
        Mat blob = blobFromImage(image, 1.0, new Size(BLOB_SIZE, BLOB_SIZE), SSD_MEAN, false, false, CV_32F);
        net.setInput(blob);
        Mat detections = net.forward();
        blob.release();

        // detections shape: [1, 1, N, 7]  — each detection: [img_id, class, conf, x1, y1, x2, y2]
        int numDetections = (int)(detections.total() / 7);
        float[] data = new float[(int) detections.total()];
        new FloatPointer(detections).get(data);
        detections.release();

        double bestConfidence = 0.0;
        float bestX1 = 0, bestY1 = 0, bestX2 = 0, bestY2 = 0;

        for (int i = 0; i < numDetections; i++) {
            float confidence = data[i * 7 + 2];
            if (confidence > bestConfidence) {
                bestConfidence = confidence;
                bestX1 = data[i * 7 + 3];
                bestY1 = data[i * 7 + 4];
                bestX2 = data[i * 7 + 5];
                bestY2 = data[i * 7 + 6];
            }
        }

        if (bestConfidence < DETECTION_CONFIDENCE_THRESHOLD) {
            return null;
        }

        return cropFaceRegion(image, bestX1, bestY1, bestX2, bestY2);
    }

    private Mat cropFaceRegion(Mat image, float x1, float y1, float x2, float y2) {
        int imgWidth  = image.cols();
        int imgHeight = image.rows();

        int x = Math.max(0, (int)(x1 * imgWidth));
        int y = Math.max(0, (int)(y1 * imgHeight));
        int w = Math.min((int)((x2 - x1) * imgWidth),  imgWidth  - x);
        int h = Math.min((int)((y2 - y1) * imgHeight), imgHeight - y);

        if (w <= 0 || h <= 0) {
            return null;
        }

        // clone() makes the Mat contiguous and independent of the source image.
        // The ROI view must be explicitly released after cloning to avoid a native handle leak.
        Mat roi = new Mat(image, new Rect(x, y, w, h));
        try {
            return roi.clone();
        } finally {
            roi.release();
        }
    }
}
