package com.smartattendance.recognition;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.bytedeco.opencv.opencv_core.Mat;
import org.bytedeco.opencv.opencv_core.Rect;
import org.bytedeco.opencv.opencv_core.RectVector;
import org.bytedeco.opencv.opencv_core.Size;
import org.bytedeco.opencv.opencv_objdetect.CascadeClassifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import static org.bytedeco.opencv.global.opencv_imgproc.COLOR_BGR2GRAY;
import static org.bytedeco.opencv.global.opencv_imgproc.cvtColor;

/**
 * Detects and crops a face from an image using the Haar cascade classifier.
 *
 * <p>Model file required in {@code face.model.path}:
 * <ul>
 *   <li>{@code haarcascade_frontalface_default.xml} — OpenCV Haar cascade for frontal faces</li>
 * </ul>
 *
 * <p>Haar cascade is used over deep-learning detectors because it is natively supported
 * by OpenCV 4.7.0 on all platforms with no ONNX compatibility concerns.
 *
 * <p>If the model file is absent, {@link #isAvailable()} returns {@code false} and
 * the application continues to start normally — face recognition is simply unavailable.
 */
@Service
@Slf4j
public class FaceDetector {

    // Minimum face size to detect — filters noise while catching faces at arm's length
    private static final int MIN_FACE_PX = 60;

    @Value("${face.model.path}")
    private String modelPath;

    private CascadeClassifier cascade;
    private boolean available = false;

    @PostConstruct
    public void init() {
        String cascadePath = modelPath + "haarcascade_frontalface_default.xml";
        try {
            cascade = new CascadeClassifier(cascadePath);
            if (cascade.empty()) {
                log.warn("FaceDetector: cascade loaded but is empty — face detection unavailable. " +
                         "Place haarcascade_frontalface_default.xml in the models/ directory.");
                return;
            }
            available = true;
            log.info("FaceDetector: Haar cascade loaded from {}", modelPath);
        } catch (Exception e) {
            log.warn("FaceDetector: could not load cascade from '{}' — face detection unavailable.", cascadePath);
        }
    }

    public boolean isAvailable() {
        return available;
    }

    /**
     * Detects the largest face in the image and returns the cropped face region.
     *
     * @param image the decoded BGR image Mat
     * @return a cropped Mat containing the face, or {@code null} if no face was detected
     */
    public Mat detectAndCrop(Mat image) {
        Mat gray = new Mat();
        cvtColor(image, gray, COLOR_BGR2GRAY);

        RectVector faces = new RectVector();
        // scaleFactor=1.1, minNeighbors=4, flags=0
        cascade.detectMultiScale(gray, faces, 1.1, 4, 0,
                new Size(MIN_FACE_PX, MIN_FACE_PX), new Size());
        gray.release();

        if (faces.empty()) {
            return null;
        }

        // Pick the largest detected face (most likely the subject)
        Rect best = faces.get(0);
        for (long i = 1; i < faces.size(); i++) {
            Rect r = faces.get(i);
            if (r.width() * r.height() > best.width() * best.height()) {
                best = r;
            }
        }

        return cropFaceRegion(image, best.x(), best.y(), best.width(), best.height());
    }

    private Mat cropFaceRegion(Mat image, int x, int y, int w, int h) {
        x = Math.max(0, x);
        y = Math.max(0, y);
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
