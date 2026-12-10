package com.example.lfia.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Rect;
import android.graphics.RectF;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.lfia.R;
import com.example.lfia.db.DatabaseHelper;
import com.example.lfia.model.DataPoint;
import com.example.lfia.util.ImageUtils;
import com.example.lfia.util.TSpotDetector;
import com.example.lfia.view.RoiSelectView;

import java.io.InputStream;

public class RoiSelectActivity extends AppCompatActivity {

    private static final int REQUEST_CAMERA = 1001;
    private static final int REQUEST_GALLERY = 1002;

    private RoiSelectView roiSelectView;
    private TextView tvMode;
    private TextView tvTGray;
    private TextView tvCGray;
    private TextView tvSignal;
    private LinearLayout layoutConcInput;
    private EditText etConcentration;
    private LinearLayout layoutTEdge;
    private SeekBar tEdge;
    private TSpotDetector.Selection tSpot;
    private int appliedEdgeLevel;

    private String mode;
    private long markerId;
    private Bitmap currentBitmap;
    private DatabaseHelper db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_roi_select);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("ROI Selection");
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        db = DatabaseHelper.getInstance(this);

        mode = getIntent().getStringExtra("mode");
        markerId = getIntent().getLongExtra("marker_id", -1);

        roiSelectView = findViewById(R.id.roi_select_view);
        tvMode = findViewById(R.id.tv_roi_mode);
        tvTGray = findViewById(R.id.tv_t_gray);
        tvCGray = findViewById(R.id.tv_c_gray);
        tvSignal = findViewById(R.id.tv_signal);
        layoutConcInput = findViewById(R.id.layout_conc_input);
        etConcentration = findViewById(R.id.et_concentration);
        layoutTEdge = findViewById(R.id.layout_t_edge);
        tEdge = findViewById(R.id.t_edge);
        tEdge.setMax(TSpotDetector.MAX_EDGE_LEVEL);

        if ("calibration".equals(mode)) {
            layoutConcInput.setVisibility(LinearLayout.VISIBLE);
        } else {
            layoutConcInput.setVisibility(LinearLayout.GONE);
        }

        Button btnCamera = findViewById(R.id.btn_camera);
        Button btnGallery = findViewById(R.id.btn_gallery);
        Button btnTLine = findViewById(R.id.btn_select_t);
        Button btnCLine = findViewById(R.id.btn_select_c);
        Button btnAutoT = findViewById(R.id.btn_auto_t);
        Button btnConfirm = findViewById(R.id.btn_confirm_roi);

        btnCamera.setOnClickListener(v -> openCamera());
        btnGallery.setOnClickListener(v -> openGallery());
        btnTLine.setOnClickListener(v -> {
            boolean hadAutoT = roiSelectView.isAutoTEnabled();
            roiSelectView.setCurrentMode(RoiSelectView.RoiMode.T_LINE);
            tSpot = null;
            layoutTEdge.setVisibility(LinearLayout.GONE);
            tvMode.setText("Mode: Selecting T Line");
            if (hadAutoT) updateGrayValues();
        });
        btnCLine.setOnClickListener(v -> {
            roiSelectView.setCurrentMode(RoiSelectView.RoiMode.C_LINE);
            layoutTEdge.setVisibility(LinearLayout.GONE);
            tvMode.setText("Mode: Selecting C Line");
        });
        btnAutoT.setOnClickListener(v -> {
            if (currentBitmap == null) {
                Toast.makeText(this, R.string.auto_t_image_required, Toast.LENGTH_SHORT).show();
                return;
            }
            roiSelectView.setCurrentMode(RoiSelectView.RoiMode.AUTO_T);
            if (roiSelectView.getTMask() == null) {
                tvMode.setText(R.string.auto_t_tap);
                updateGrayValues();
            } else {
                showTContourControls();
            }
        });
        btnConfirm.setOnClickListener(v -> confirmSelection());

        roiSelectView.setOnRoiChangedListener((roiMode, rectF) -> updateGrayValues());
        roiSelectView.setOnImageTapListener(this::selectTSpot);
        tEdge.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int level, boolean fromUser) {
                if (!fromUser || tSpot == null) return;
                TSpotDetector.Mask mask = tSpot.trace(level);
                if (mask == null) {
                    seekBar.setProgress(appliedEdgeLevel);
                    Toast.makeText(RoiSelectActivity.this, R.string.auto_t_edge_unclear,
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                appliedEdgeLevel = level;
                roiSelectView.setTMask(mask);
                updateGrayValues();
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        showImageSourceDialog();
    }

    private void selectTSpot(float x, float y) {
        tSpot = TSpotDetector.findNear(currentBitmap, x, y);
        TSpotDetector.Mask mask = null;
        if (tSpot != null) {
            for (int level = TSpotDetector.DEFAULT_EDGE_LEVEL; level >= 0 && mask == null; level--) {
                mask = tSpot.trace(level);
                if (mask != null) appliedEdgeLevel = level;
            }
        }
        roiSelectView.setTMask(mask);
        if (mask == null) {
            tSpot = null;
            layoutTEdge.setVisibility(LinearLayout.GONE);
            tvMode.setText(R.string.auto_t_weak);
        } else {
            tEdge.setProgress(appliedEdgeLevel);
            showTContourControls();
        }
        updateGrayValues();
    }

    private void showTContourControls() {
        layoutTEdge.setVisibility(LinearLayout.VISIBLE);
        tvMode.setText(R.string.auto_t_adjust);
    }

    private void showImageSourceDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Select Image Source")
                .setItems(new CharSequence[]{"Camera", "Gallery"}, (dialog, which) -> {
                    if (which == 0) openCamera();
                    else openGallery();
                })
                .setCancelable(false)
                .show();
    }

    private void openCamera() {
        Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        if (intent.resolveActivity(getPackageManager()) != null) {
            startActivityForResult(intent, REQUEST_CAMERA);
        } else {
            Toast.makeText(this, "No camera available", Toast.LENGTH_SHORT).show();
        }
    }

    private void openGallery() {
        Intent intent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        intent.setType("image/*");
        startActivityForResult(intent, REQUEST_GALLERY);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != Activity.RESULT_OK || data == null) return;

        try {
            Bitmap bitmap = null;
            if (requestCode == REQUEST_CAMERA) {
                bitmap = (Bitmap) data.getExtras().get("data");
            } else if (requestCode == REQUEST_GALLERY) {
                Uri uri = data.getData();
                InputStream is = getContentResolver().openInputStream(uri);
                bitmap = BitmapFactory.decodeStream(is);
                if (is != null) is.close();
            }

            if (bitmap != null) {
                int maxDim = 2048;
                float scale = 1f;
                if (bitmap.getWidth() > maxDim || bitmap.getHeight() > maxDim) {
                    scale = Math.min((float) maxDim / bitmap.getWidth(), (float) maxDim / bitmap.getHeight());
                }
                if (scale < 1f) {
                    bitmap = Bitmap.createScaledBitmap(bitmap,
                            (int) (bitmap.getWidth() * scale),
                            (int) (bitmap.getHeight() * scale), true);
                }

                currentBitmap = bitmap.copy(Bitmap.Config.ARGB_8888, false);
                bitmap.recycle();
                boolean hadAutoT = roiSelectView.isAutoTEnabled();
                if (hadAutoT) resetAutoT();
                roiSelectView.setBitmap(currentBitmap);
                if (hadAutoT) updateGrayValues();
            }
        } catch (Exception e) {
            Toast.makeText(this, "Failed to load image: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void resetAutoT() {
        tSpot = null;
        layoutTEdge.setVisibility(LinearLayout.GONE);
        if (roiSelectView.isPickingTSpot()) {
            roiSelectView.setCurrentMode(RoiSelectView.RoiMode.NONE);
            tvMode.setText(R.string.auto_t_pan_zoom);
        }
    }

    private void updateGrayValues() {
        if (currentBitmap == null) return;

        RectF cRoiImg = roiSelectView.getCRoiImageCoords();

        Rect cRect = new Rect((int) cRoiImg.left, (int) cRoiImg.top, (int) cRoiImg.right, (int) cRoiImg.bottom);

        double cGray = ImageUtils.computeMeanGray(currentBitmap, cRect);
        tvCGray.setText(String.format("C Gray: %.2f  Intensity: %.2f", cGray, ImageUtils.computeIntensity(cGray)));
        if (needsTSelection()) {
            tvTGray.setText("T Gray: --");
            tvSignal.setText("Signal (T/C): --");
            return;
        }
        double tGray = computeTGray();
        double signal = ImageUtils.computeSignal(tGray, cGray);
        tvTGray.setText(String.format("T Gray: %.2f  Intensity: %.2f", tGray, ImageUtils.computeIntensity(tGray)));
        tvSignal.setText(String.format("Signal (T/C): %.4f", signal));
    }

    private double computeTGray() {
        TSpotDetector.Mask mask = roiSelectView.getTMask();
        if (mask != null) return mask.meanGray;
        RectF roi = roiSelectView.getTRoiImageCoords();
        Rect rect = new Rect((int) roi.left, (int) roi.top, (int) roi.right, (int) roi.bottom);
        return ImageUtils.computeMeanGray(currentBitmap, rect);
    }

    private boolean needsTSelection() {
        return roiSelectView.isAutoTEnabled() && roiSelectView.getTMask() == null;
    }

    private void confirmSelection() {
        if (currentBitmap == null) {
            Toast.makeText(this, "Please select an image first", Toast.LENGTH_SHORT).show();
            return;
        }
        if (needsTSelection()) {
            Toast.makeText(this, R.string.auto_t_weak, Toast.LENGTH_SHORT).show();
            return;
        }

        RectF cRoiImg = roiSelectView.getCRoiImageCoords();

        Rect cRect = new Rect((int) cRoiImg.left, (int) cRoiImg.top, (int) cRoiImg.right, (int) cRoiImg.bottom);

        double tGray = computeTGray();
        double cGray = ImageUtils.computeMeanGray(currentBitmap, cRect);
        double signal = ImageUtils.computeSignal(tGray, cGray);

        if ("calibration".equals(mode)) {
            String concStr = etConcentration.getText().toString().trim();
            if (concStr.isEmpty()) {
                Toast.makeText(this, "Please enter concentration value", Toast.LENGTH_SHORT).show();
                return;
            }
            double concentration = Double.parseDouble(concStr);
            DataPoint dp = new DataPoint(markerId, concentration, signal);
            db.addDataPoint(dp);
            Toast.makeText(this, String.format("Data point added: C=%.4f, Signal=%.4f", concentration, signal), Toast.LENGTH_SHORT).show();
            finish();
        } else {
            Intent resultIntent = new Intent();
            resultIntent.putExtra("t_gray", tGray);
            resultIntent.putExtra("c_gray", cGray);
            resultIntent.putExtra("signal", signal);
            setResult(RESULT_OK, resultIntent);
            finish();
        }
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}
