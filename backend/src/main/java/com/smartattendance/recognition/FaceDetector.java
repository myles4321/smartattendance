package com.smartattendance.recognition;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.bytedeco.javacpp.FloatPointer;
import org.bytedeco.opencv.opencv_core.Mat;
import org.bytedeco.opencv.opencv_core.Rect;
import org.bytedeco.opencv.opencv_core.RectVector;
import org.bytedeco.opencv.opencv_core.Size;
import org.bytedeco.opencv.opencv_imgproc.CLAHE;
import org.bytedeco.opencv.opencv_objdetect.CascadeClassifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import static org.bytedeco.opencv.global.opencv_core.CV_32F;
import static org.bytedeco.opencv.global.opencv_imgproc.COLOR_BGR2GRAY;
import static org.bytedeco.opencv.global.opencv_imgproc.createCLAHE;
import static org.bytedeco.opencv.global.opencv_imgproc.cvtColor;

@Service
@Slf4j
public class FaceDetector {

    private static final int    MIN_FACE_PX      = 60;
    private static final double CLAHE_CLIP_LIMIT = 2.0;
    private static final int    CLAHE_TILE_SIZE  = 8;

    @Value("${face.model.path}")
    private String modelPath;

    private CascadeClassifier cascade;
    private boolean available = false;

    public record DetectionResult(Mat processedImage, Mat faceRow) {}

    @PostConstruct
    public void init() {
        String cascadePath = modelPath + "haarcascade_frontalface_default.xml";
        try {
            cascade = new CascadeClassifier(cascadePath);
            if (cascade.empty()) {
                log.warn("FaceDetector: cascade is empty — detection unavailable.");
                return;
            }
            available = true;
            log.info("FaceDetector: Haar cascade loaded from {}", modelPath);
        } catch (Exception e) {
            log.warn("FaceDetector: could not load cascade from '{}'.", cascadePath, e);
        }
    }

    public boolean isAvailable() {
        return available;
    }

    public synchronized DetectionResult detect(Mat image) {
        Mat gray = new Mat();
        cvtColor(image, gray, COLOR_BGR2GRAY);

        Mat enhanced = new Mat();
        try (CLAHE clahe = createCLAHE(CLAHE_CLIP_LIMIT, new Size(CLAHE_TILE_SIZE, CLAHE_TILE_SIZE))) {
            clahe.apply(gray, enhanced);
        }
        gray.release();

        RectVector faces = new RectVector();
        cascade.detectMultiScale(enhanced, faces, 1.1, 4, 0,
                new Size(MIN_FACE_PX, MIN_FACE_PX), new Size());
        enhanced.release();

        log.info("FaceDetector: detected {} face(s) in {}×{} image",
                faces.size(), image.cols(), image.rows());

        if (faces.empty()) {
            return null;
        }

        // Pick the largest detected face (most likely the subject)
        Rect best = faces.get(0);
        for (long i = 1; i < faces.size(); i++) {
            Rect r = faces.get(i);
            if (r.width() * r.height() > best.width() * best.height()) best = r;
        }

        Mat faceRow = buildFaceRow(best.x(), best.y(), best.width(), best.height());
        return new DetectionResult(image.clone(), faceRow);
    }

    private Mat buildFaceRow(int x, int y, int w, int h) {
        Mat row = new Mat(1, 15, CV_32F);
        FloatPointer fp = new FloatPointer(row.data());
        fp.put(0,  x);
        fp.put(1,  y);
        fp.put(2,  w);
        fp.put(3,  h);
        fp.put(4,  x + 0.30f * w);  // right eye x
        fp.put(5,  y + 0.38f * h);  // right eye y
        fp.put(6,  x + 0.70f * w);  // left eye x
        fp.put(7,  y + 0.38f * h);  // left eye y
        fp.put(8,  x + 0.50f * w);  // nose tip x
        fp.put(9,  y + 0.57f * h);  // nose tip y
        fp.put(10, x + 0.35f * w);  // right mouth corner x
        fp.put(11, y + 0.73f * h);  // right mouth corner y
        fp.put(12, x + 0.65f * w);  // left mouth corner x
        fp.put(13, y + 0.73f * h);  // left mouth corner y
        fp.put(14, 1.0f);            // confidence score
        return row;
    }
}
