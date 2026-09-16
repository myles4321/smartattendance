package com.smartattendance.service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

@Service
public class QRCodeService {

    private static final int QR_SIZE_PX = 300;

    @Value("${checkin.base-url}")
    private String checkinBaseUrl;

    /**
     * Generates a 300×300 PNG QR code whose payload is the student check-in URL
     * for the given session token.
     */
    public byte[] generateQRCode(String sessionToken) {
        String checkInUrl = checkinBaseUrl + "/checkin/" + sessionToken;
        try {
            BitMatrix matrix = new QRCodeWriter()
                    .encode(checkInUrl, BarcodeFormat.QR_CODE, QR_SIZE_PX, QR_SIZE_PX);

            ByteArrayOutputStream output = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", output);
            return output.toByteArray();
        } catch (WriterException | IOException e) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR, "Failed to generate QR code");
        }
    }
}
