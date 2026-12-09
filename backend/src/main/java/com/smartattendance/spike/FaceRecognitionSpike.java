package com.smartattendance.spike;

import org.bytedeco.javacpp.Loader;
import org.bytedeco.opencv.global.opencv_core;
import org.bytedeco.opencv.opencv_core.Mat;
import org.bytedeco.opencv.opencv_core.Scalar;

/**
 * Phase 0 face recognition spike.
 *
 * This is NOT part of the Spring Boot application. It is a standalone main()
 * that validates JavaCV + OpenCV are correctly set up on this machine before
 * any recognition code is built around them.
 *
 * Run it directly:
 *   mvn compile exec:java -Dexec.mainClass="com.smartattendance.spike.FaceRecognitionSpike"
 *
 * Expected output:
 *   [SPIKE] Loading OpenCV native library...
 *   [SPIKE] OpenCV loaded successfully.
 *   [SPIKE] OpenCV version: 4.x.x
 *   [SPIKE] Created test Mat: 100x100, type=16, channels=3
 *   [SPIKE] Mat is not empty: true
 *   [SPIKE] Face recognition spike PASSED - JavaCV is ready.
 */
public class FaceRecognitionSpike {

    public static void main(String[] args) {
        System.out.println("[SPIKE] Loading OpenCV native library...");

        try {
            // Load the native OpenCV core library via JavaCV's Loader.
            // This is exactly what FaceDetector and FaceEmbeddingExtractor will do in Phase 6.
            // If this throws, JavaCV or the native library is not set up correctly.
            Loader.load(opencv_core.class);
            System.out.println("[SPIKE] OpenCV loaded successfully.");
            System.out.println("[SPIKE] OpenCV version: " + opencv_core.CV_VERSION);

            // Create a simple 100x100 BGR Mat (3-channel colour image) filled with zeros.
            // This confirms the native memory allocation works correctly.
            Mat testMat = new Mat(100, 100, opencv_core.CV_8UC3, new Scalar(0, 128, 255, 0));
            System.out.println("[SPIKE] Created test Mat: "
                + testMat.rows() + "x" + testMat.cols()
                + ", type=" + testMat.type()
                + ", channels=" + testMat.channels());
            System.out.println("[SPIKE] Mat is not empty: " + !testMat.empty());

            // Release native memory explicitly (good practice for Mat objects)
            testMat.release();

            System.out.println("[SPIKE] Face recognition spike PASSED - JavaCV is ready.");

        } catch (Exception e) {
            System.err.println("[SPIKE] FAILED - JavaCV could not load the OpenCV native library.");
            System.err.println("[SPIKE] Error: " + e.getMessage());
            System.err.println("[SPIKE] Check that opencv-platform is in pom.xml and Maven dependencies are resolved.");
            e.printStackTrace();
            System.exit(1);
        }
    }
}
