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
import com.example.lfia.view.RoiSelectView.Region;
import com.example.lfia.view.RoiSelectView.RoiMode;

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
    private LinearLayout layoutEdge;
    private SeekBar edgeSlider;
    private final AutoSelection autoT = new AutoSelection();
    private final AutoSelection autoC = new AutoSelection();

    private static final class AutoSelection {
        TSpotDetector.Selection spot;
        int edgeLevel;
    }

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
        layoutEdge = findViewById(R.id.layout_auto_edge);
        edgeSlider = findViewById(R.id.auto_edge);
        edgeSlider.setMax(TSpotDetector.MAX_EDGE_LEVEL);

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
        Button btnAutoC = findViewById(R.id.btn_auto_c);
        Button btnConfirm = findViewById(R.id.btn_confirm_roi);

        btnCamera.setOnClickListener(v -> openCamera());
        btnGallery.setOnClickListener(v -> openGallery());
        btnTLine.setOnClickListener(v -> selectManual(Region.T));
        btnCLine.setOnClickListener(v -> selectManual(Region.C));
        btnAutoT.setOnClickListener(v -> beginAutomatic(Region.T));
        btnAutoC.setOnClickListener(v -> beginAutomatic(Region.C));
        btnConfirm.setOnClickListener(v -> confirmSelection());

        roiSelectView.setOnRoiChangedListener((roiMode, rectF) -> updateGrayValues());
        roiSelectView.setOnImageTapListener(this::selectSpot);
        edgeSlider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int level, boolean fromUser) {
                Region region = roiSelectView.getAutomaticRegion();
                if (!fromUser || region == null) return;
                AutoSelection state = autoSelection(region);
                if (state.spot == null) return;
                TSpotDetector.Mask mask = state.spot.trace(level);
                if (mask == null) {
                    if (roiSelectView.getAutoMask(region) == null) {
                        state.edgeLevel = level;
                        return;
                    }
                    seekBar.setProgress(state.edgeLevel);
                    Toast.makeText(RoiSelectActivity.this, R.string.roi_auto_edge_unclear,
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                state.edgeLevel = level;
                roiSelectView.setAutoMask(region, mask);
                showContourControls(region);
                updateGrayValues();
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        showImageSourceDialog();
    }

    private AutoSelection autoSelection(Region region) {
        return region == Region.T ? autoT : autoC;
    }

    private void selectManual(Region region) {
        boolean wasAutomatic = roiSelectView.isAutoEnabled(region);
        roiSelectView.setCurrentMode(region == Region.T ? RoiMode.T_LINE : RoiMode.C_LINE);
        autoSelection(region).spot = null;
        layoutEdge.setVisibility(LinearLayout.GONE);
        tvMode.setText(region == Region.T ? R.string.manual_t_circle : R.string.manual_c_rectangle);
        if (wasAutomatic) updateGrayValues();
    }

    private void beginAutomatic(Region region) {
        if (currentBitmap == null) {
            Toast.makeText(this, R.string.roi_auto_image_required, Toast.LENGTH_SHORT).show();
            return;
        }
        roiSelectView.setCurrentMode(region == Region.T ? RoiMode.AUTO_T : RoiMode.AUTO_C);
        AutoSelection state = autoSelection(region);
        if (state.spot == null) {
            layoutEdge.setVisibility(LinearLayout.GONE);
            tvMode.setText(getString(R.string.roi_auto_tap, region.name()));
        } else {
            edgeSlider.setProgress(state.edgeLevel);
            showContourControls(region);
        }
        updateGrayValues();
    }

    private void selectSpot(float x, float y) {
        Region region = roiSelectView.getAutomaticRegion();
        if (region == null || currentBitmap == null) return;
        AutoSelection state = autoSelection(region);
        state.spot = TSpotDetector.findNear(currentBitmap, x, y);
        state.edgeLevel = TSpotDetector.DEFAULT_EDGE_LEVEL;
        roiSelectView.setAutoMask(region, state.spot == null ? null : state.spot.trace(state.edgeLevel));
        if (state.spot == null) {
            layoutEdge.setVisibility(LinearLayout.GONE);
            tvMode.setText(getString(R.string.roi_auto_weak, region.name()));
        } else {
            edgeSlider.setProgress(state.edgeLevel);
            showContourControls(region);
        }
        updateGrayValues();
    }

    private void showContourControls(Region region) {
        layoutEdge.setVisibility(LinearLayout.VISIBLE);
        edgeSlider.setContentDescription(getString(R.string.roi_auto_edge_control, region.name()));
        tvMode.setText(getString(roiSelectView.getAutoMask(region) == null
                ? R.string.roi_auto_try_wider : R.string.roi_auto_adjust, region.name()));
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
                boolean hadAuto = roiSelectView.isAutoEnabled(Region.T) || roiSelectView.isAutoEnabled(Region.C);
                if (hadAuto) resetAutomaticSelections();
                roiSelectView.setBitmap(currentBitmap);
                if (hadAuto) updateGrayValues();
            }
        } catch (Exception e) {
            Toast.makeText(this, "Failed to load image: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void resetAutomaticSelections() {
        autoT.spot = null;
        autoC.spot = null;
        layoutEdge.setVisibility(LinearLayout.GONE);
        if (roiSelectView.getAutomaticRegion() != null) {
            roiSelectView.setCurrentMode(RoiMode.NONE);
            tvMode.setText(R.string.roi_auto_pan_zoom);
        }
    }

    private void updateGrayValues() {
        if (currentBitmap == null) return;

        boolean needsT = needsSelection(Region.T);
        boolean needsC = needsSelection(Region.C);
        double tGray = needsT ? 0 : computeGray(Region.T);
        double cGray = needsC ? 0 : computeGray(Region.C);
        tvTGray.setText(needsT ? "T Gray: --" : formatGray(Region.T, tGray));
        tvCGray.setText(needsC ? "C Gray: --" : formatGray(Region.C, cGray));
        if (needsT || needsC) {
            tvSignal.setText("Signal (T/C): --");
            return;
        }
        double signal = ImageUtils.computeSignal(tGray, cGray);
        tvSignal.setText(String.format("Signal (T/C): %.4f", signal));
    }

    private String formatGray(Region region, double gray) {
        return String.format("%s Gray: %.2f  Intensity: %.2f", region.name(),
                gray, ImageUtils.computeIntensity(gray));
    }

    private double computeGray(Region region) {
        TSpotDetector.Mask mask = roiSelectView.getAutoMask(region);
        if (mask != null) return mask.meanGray;
        if (region == Region.T) {
            return ImageUtils.computeCircleMeanGray(currentBitmap, roiSelectView.getTCircleImageCoords());
        }
        RectF roi = roiSelectView.getCRoiImageCoords();
        Rect rect = new Rect((int) roi.left, (int) roi.top, (int) roi.right, (int) roi.bottom);
        return ImageUtils.computeMeanGray(currentBitmap, rect);
    }

    private boolean needsSelection(Region region) {
        return roiSelectView.isAutoEnabled(region) && roiSelectView.getAutoMask(region) == null;
    }

    private void confirmSelection() {
        if (currentBitmap == null) {
            Toast.makeText(this, "Please select an image first", Toast.LENGTH_SHORT).show();
            return;
        }
        for (Region region : Region.values()) {
            if (needsSelection(region)) {
                Toast.makeText(this, getString(R.string.roi_auto_weak, region.name()), Toast.LENGTH_SHORT).show();
                return;
            }
        }

        double tGray = computeGray(Region.T);
        double cGray = computeGray(Region.C);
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
