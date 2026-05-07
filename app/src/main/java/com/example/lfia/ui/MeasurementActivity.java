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
import com.example.lfia.math.ConcentrationSolver;
import com.example.lfia.model.DataPoint;
import com.example.lfia.model.FitParam;
import com.example.lfia.model.Marker;
import com.example.lfia.model.RangeLabel;
import com.example.lfia.util.UnitUtils;

import java.util.ArrayList;
import java.util.List;

public class MeasurementActivity extends AppCompatActivity {

    private static final int REQUEST_ROI_SELECT = 2001;

    private Spinner spinnerMarker;
    private TextView tvTGray;
    private TextView tvCGray;
    private TextView tvSignal;
    private TextView tvFitExpression;
    private TextView tvR2;
    private TextView tvConcentration;
    private TextView tvLabel;
    private TextView tvNoCurve;

    private DatabaseHelper db;
    private List<Marker> markers = new ArrayList<>();
    private long selectedMarkerId = -1;
    private FitParam currentFitParam;
    private double lastSignal = -1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_measurement);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("Measurement");
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        db = DatabaseHelper.getInstance(this);

        spinnerMarker = findViewById(R.id.spinner_marker);
        tvTGray = findViewById(R.id.tv_t_gray);
        tvCGray = findViewById(R.id.tv_c_gray);
        tvSignal = findViewById(R.id.tv_signal);
        tvFitExpression = findViewById(R.id.tv_fit_expression);
        tvR2 = findViewById(R.id.tv_r2);
        tvConcentration = findViewById(R.id.tv_concentration);
        tvLabel = findViewById(R.id.tv_label);
        tvNoCurve = findViewById(R.id.tv_no_curve);

        findViewById(R.id.btn_measure).setOnClickListener(v -> {
            if (selectedMarkerId < 0) {
                new AlertDialog.Builder(this).setMessage("Please select a marker.").setPositiveButton("OK", null).show();
                return;
            }
            currentFitParam = db.getFitParam(selectedMarkerId);
            if (currentFitParam == null) {
                new AlertDialog.Builder(this).setMessage("No calibration curve for this marker. Please calibrate first.").setPositiveButton("OK", null).show();
                return;
            }

            Intent intent = new Intent(this, RoiSelectActivity.class);
            intent.putExtra("mode", "measurement");
            intent.putExtra("marker_id", selectedMarkerId);
            startActivityForResult(intent, REQUEST_ROI_SELECT);
        });

        loadMarkers();

        spinnerMarker.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < markers.size()) {
                    selectedMarkerId = markers.get(position).getId();
                    updateCurveInfo();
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
            tvNoCurve.setVisibility(View.VISIBLE);
            tvNoCurve.setText("No markers. Please add a marker first.");
        }
    }

    private void updateCurveInfo() {
        currentFitParam = db.getFitParam(selectedMarkerId);
        if (currentFitParam != null) {
            tvNoCurve.setVisibility(View.GONE);
            tvFitExpression.setText(currentFitParam.toString());
            tvR2.setText(String.format("R\u00B2 = %.6f", currentFitParam.getR2()));
        } else {
            tvNoCurve.setVisibility(View.VISIBLE);
            tvNoCurve.setText("No calibration curve. Please calibrate first.");
            tvFitExpression.setText("");
            tvR2.setText("");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_ROI_SELECT && resultCode == RESULT_OK && data != null) {
            double tGray = data.getDoubleExtra("t_gray", 0);
            double cGray = data.getDoubleExtra("c_gray", 0);
            double signal = data.getDoubleExtra("signal", 0);

            tvTGray.setText(String.format("T Gray: %.2f", tGray));
            tvCGray.setText(String.format("C Gray: %.2f", cGray));
            tvSignal.setText(String.format("Signal (T/C): %.4f", signal));

            if (currentFitParam != null) {
                double concentration = ConcentrationSolver.solveConcentration(currentFitParam, signal);

                String unit = "ng/mL";
                tvConcentration.setText(UnitUtils.formatConcentration(concentration, unit));

                String label = findLabel(concentration);
                tvLabel.setText(label);

                tvFitExpression.setText(currentFitParam.toString());
                tvR2.setText(String.format("R\u00B2 = %.6f", currentFitParam.getR2()));
            }
        }
    }

    private String findLabel(double concentration) {
        List<RangeLabel> labels = db.getRangeLabelsByMarker(selectedMarkerId);
        for (RangeLabel rl : labels) {
            if (rl.contains(concentration)) {
                return rl.getLabel();
            }
        }
        return "Undefined range";
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}
