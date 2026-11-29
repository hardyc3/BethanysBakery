package com.bethanysbakery.admin;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.TextView;

import androidx.activity.ComponentActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;

import com.google.mlkit.vision.barcode.BarcodeScanning;
import com.google.mlkit.vision.barcode.BarcodeScannerOptions;
import com.google.mlkit.vision.barcode.common.Barcode;
import com.google.mlkit.vision.common.InputImage;

import java.nio.ByteBuffer;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

public final class QrScannerActivity extends ComponentActivity {

    public static final String EXTRA_QR_PAYLOAD = "qrPayload";

    private static final int REQUEST_CAMERA = 2001;

    private PreviewView previewView;
    private TextView cameraMessage;
    private Button grantCamera;
    private ProcessCameraProvider cameraProvider;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE);
        setContentView(R.layout.activity_qr_scanner);

        previewView = findViewById(R.id.previewView);
        cameraMessage = findViewById(R.id.cameraMessage);
        grantCamera = findViewById(R.id.grantCamera);
        grantCamera.setOnClickListener(view -> requestCameraPermission());
        findViewById(R.id.cancelScan).setOnClickListener(view -> finish());

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        } else {
            previewView.setVisibility(android.view.View.GONE);
            grantCamera.setVisibility(android.view.View.VISIBLE);
            cameraMessage.setText("Camera access is needed to scan the pairing QR.");
            requestCameraPermission();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQUEST_CAMERA) return;
        boolean granted = grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
        if (!granted) return;
        grantCamera.setVisibility(android.view.View.GONE);
        previewView.setVisibility(android.view.View.VISIBLE);
        cameraMessage.setText("Hold the QR code inside the frame. Manual entry is also available.");
        startCamera();
    }

    @Override
    protected void onDestroy() {
        if (cameraProvider != null) cameraProvider.unbindAll();
        super.onDestroy();
    }

    private void requestCameraPermission() {
        requestPermissions(new String[]{Manifest.permission.CAMERA}, REQUEST_CAMERA);
    }

    private void startCamera() {
        ProcessCameraProvider.getInstance(this).addListener(() -> {
            try {
                cameraProvider = ProcessCameraProvider.getInstance(this).get();
                Preview preview = new Preview.Builder().build();
                preview.setSurfaceProvider(previewView.getSurfaceProvider());
                ImageAnalysis analysis = new ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build();
                analysis.setAnalyzer(ContextCompat.getMainExecutor(this), new QrAnalyzer(this::onQrScanned));
                cameraProvider.unbindAll();
                cameraProvider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis);
            } catch (ExecutionException | InterruptedException e) {
                Thread.currentThread().interrupt();
                cameraMessage.setText("Camera could not start. Use manual entry instead.");
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void onQrScanned(String payload) {
        Intent result = new Intent();
        result.putExtra(EXTRA_QR_PAYLOAD, payload);
        setResult(RESULT_OK, result);
        finish();
    }

    private static final class QrAnalyzer implements ImageAnalysis.Analyzer {
        private final com.google.mlkit.vision.barcode.BarcodeScanner scanner = BarcodeScanning.getClient(
                new BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build());
        private final AtomicBoolean handled = new AtomicBoolean(false);
        private final Consumer<String> result;

        private QrAnalyzer(Consumer<String> result) {
            this.result = result;
        }

        @Override
        public void analyze(ImageProxy image) {
            if (handled.get()) {
                image.close();
                return;
            }
            Bitmap bitmap = yPlaneBitmap(image);
            if (bitmap == null) {
                image.close();
                return;
            }
            InputImage input = InputImage.fromBitmap(bitmap, image.getImageInfo().getRotationDegrees());
            scanner.process(input)
                    .addOnSuccessListener(barcodes -> {
                        if (barcodes.isEmpty()) return;
                        String raw = barcodes.get(0).getRawValue();
                        if (raw != null && handled.compareAndSet(false, true)) result.accept(raw);
                    })
                    .addOnCompleteListener(task -> image.close());
        }

        private static Bitmap yPlaneBitmap(ImageProxy image) {
            if (image.getPlanes().length == 0) return null;
            ImageProxy.PlaneProxy plane = image.getPlanes()[0];
            int width = image.getWidth();
            int height = image.getHeight();
            int[] pixels = new int[width * height];
            byte[] row = new byte[plane.getRowStride()];
            ByteBuffer buffer = plane.getBuffer().duplicate();
            buffer.rewind();
            for (int y = 0; y < height; y++) {
                buffer.position(y * plane.getRowStride());
                buffer.get(row, 0, plane.getRowStride());
                int base = y * width;
                for (int x = 0; x < width; x++) {
                    int gray = row[x] & 0xFF;
                    pixels[base + x] = 0xFF000000 | (gray << 16) | (gray << 8) | gray;
                }
            }
            return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888);
        }
    }
}
