package com.example.lfia.ui;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.lfia.R;
import com.example.lfia.db.DatabaseHelper;
import com.example.lfia.model.DataPoint;
import com.example.lfia.model.FitParam;
import com.example.lfia.model.Marker;
import com.example.lfia.math.FourPLFitter;
import com.example.lfia.view.CurveChartView;

import java.util.ArrayList;
import java.util.List;

public class CalibrationActivity extends AppCompatActivity {

    private Spinner spinnerMarker;
    private ListView listViewPoints;
    private CurveChartView chartView;
    private TextView tvFitResult;
    private TextView tvNoData;

    private DatabaseHelper db;
    private List<Marker> markers = new ArrayList<>();
    private List<DataPoint> currentPoints = new ArrayList<>();
    private ArrayAdapter<String> pointAdapter;
    private long selectedMarkerId = -1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_calibration);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("Standard Curve Calibration");
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        db = DatabaseHelper.getInstance(this);

        spinnerMarker = findViewById(R.id.spinner_marker);
        listViewPoints = findViewById(R.id.list_data_points);
        chartView = findViewById(R.id.chart_view);
        tvFitResult = findViewById(R.id.tv_fit_result);
        tvNoData = findViewById(R.id.tv_no_data);

        findViewById(R.id.btn_add_point).setOnClickListener(v -> showAddPointDialog());
        findViewById(R.id.btn_add_from_image).setOnClickListener(v -> openImageForCalibration());
        findViewById(R.id.btn_refit).setOnClickListener(v -> performFit());

        loadMarkers();

        spinnerMarker.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < markers.size()) {
                    selectedMarkerId = markers.get(position).getId();
                    loadCalibrationData();
                }
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) {
                selectedMarkerId = -1;
            }
        });
    }

    private void loadMarkers() {
        markers = db.getAllMarkers();
        List<String> names = new ArrayList<>();
        for (Marker m : markers) {
            names.add(m.getName());
        }

        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, names);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerMarker.setAdapter(adapter);

        if (markers.isEmpty()) {
            tvNoData.setVisibility(View.VISIBLE);
            tvNoData.setText("No markers. Please add a marker first.");
        }
    }

    private void loadCalibrationData() {
        if (selectedMarkerId < 0) return;

        currentPoints = db.getDataPointsByMarker(selectedMarkerId);
        List<String> displays = new ArrayList<>();
        for (DataPoint dp : currentPoints) {
            displays.add(String.format("C=%.4f  Signal=%.4f", dp.getConcentration(), dp.getSignal()));
        }

        pointAdapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, displays);
        listViewPoints.setAdapter(pointAdapter);

        listViewPoints.setOnItemLongClickListener((parent, view, position, id) -> {
            new AlertDialog.Builder(this)
                    .setTitle("Options")
                    .setItems(new CharSequence[]{"Edit", "Delete"}, (dialog, which) -> {
                        if (which == 0) {
                            showEditPointDialog(position);
                        } else {
                            db.deleteDataPoint(currentPoints.get(position).getId());
                            loadCalibrationData();
                            performFit();
                        }
                    })
                    .show();
            return true;
        });

        if (currentPoints.isEmpty()) {
            tvNoData.setVisibility(View.VISIBLE);
            tvNoData.setText("No data points. Add points manually or from image.");
        } else {
            tvNoData.setVisibility(View.GONE);
        }

        performFit();
    }

    private void showAddPointDialog() {
        if (selectedMarkerId < 0) {
            new AlertDialog.Builder(this).setMessage("Please select a marker first.").setPositiveButton("OK", null).show();
            return;
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Add Standard Data Point");

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(50, 40, 50, 40);

        final EditText etConc = new EditText(this);
        etConc.setHint("Concentration");
        etConc.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        layout.addView(etConc);

        final Spinner spinnerUnit = new Spinner(this);
        String[] units = {"ng/mL", "pg/mL", "\u03BCg/mL"};
        ArrayAdapter<String> unitAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, units);
        unitAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerUnit.setAdapter(unitAdapter);
        layout.addView(spinnerUnit);

        final EditText etSignal = new EditText(this);
        etSignal.setHint("Signal (T/C ratio)");
        etSignal.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        layout.addView(etSignal);

        builder.setView(layout);

        builder.setPositiveButton("Add", (dialog, which) -> {
            String concStr = etConc.getText().toString().trim();
            String signalStr = etSignal.getText().toString().trim();
            if (concStr.isEmpty() || signalStr.isEmpty()) return;

            double conc = Double.parseDouble(concStr);
            double signal = Double.parseDouble(signalStr);

            DataPoint dp = new DataPoint(selectedMarkerId, conc, signal);
            db.addDataPoint(dp);
            loadCalibrationData();
            performFit();
        });

        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void showEditPointDialog(int position) {
        DataPoint dp = currentPoints.get(position);

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Edit Data Point");

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(50, 40, 50, 40);

        final EditText etConc = new EditText(this);
        etConc.setText(String.valueOf(dp.getConcentration()));
        etConc.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        layout.addView(etConc);

        final EditText etSignal = new EditText(this);
        etSignal.setText(String.valueOf(dp.getSignal()));
        etSignal.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        layout.addView(etSignal);

        builder.setView(layout);

        builder.setPositiveButton("Save", (dialog, which) -> {
            String concStr = etConc.getText().toString().trim();
            String signalStr = etSignal.getText().toString().trim();
            if (concStr.isEmpty() || signalStr.isEmpty()) return;

            dp.setConcentration(Double.parseDouble(concStr));
            dp.setSignal(Double.parseDouble(signalStr));
            db.updateDataPoint(dp);
            loadCalibrationData();
            performFit();
        });

        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void openImageForCalibration() {
        if (selectedMarkerId < 0) {
            new AlertDialog.Builder(this).setMessage("Please select a marker first.").setPositiveButton("OK", null).show();
            return;
        }
        Intent intent = new Intent(this, RoiSelectActivity.class);
        intent.putExtra("mode", "calibration");
        intent.putExtra("marker_id", selectedMarkerId);
        startActivity(intent);
    }

    private void performFit() {
        if (currentPoints.size() < 4) {
            tvFitResult.setText("Need at least 4 data points for 4PL fitting.\nCurrent: " + currentPoints.size() + " points");
            chartView.setData(currentPoints, null);
            return;
        }

        FitParam fp = FourPLFitter.fit(currentPoints);
        if (fp != null) {
            db.saveFitParam(fp);
            tvFitResult.setText(fp.toString());
        } else {
            tvFitResult.setText("Fitting failed. Check data quality.");
        }

        chartView.setData(currentPoints, fp);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (selectedMarkerId >= 0) {
            loadCalibrationData();
        }
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}
