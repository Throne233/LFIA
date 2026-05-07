package com.example.lfia;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;

import androidx.appcompat.app.AppCompatActivity;

import com.example.lfia.ui.CalibrationActivity;
import com.example.lfia.ui.MeasurementActivity;
import com.example.lfia.ui.MarkerManageActivity;
import com.example.lfia.ui.RangeLabelActivity;

public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        Button btnCalibration = findViewById(R.id.btn_calibration);
        Button btnMeasurement = findViewById(R.id.btn_measurement);
        Button btnMarker = findViewById(R.id.btn_marker_manage);
        Button btnRangeLabel = findViewById(R.id.btn_range_label);

        btnCalibration.setOnClickListener(v -> {
            Intent intent = new Intent(this, CalibrationActivity.class);
            startActivity(intent);
        });

        btnMeasurement.setOnClickListener(v -> {
            Intent intent = new Intent(this, MeasurementActivity.class);
            startActivity(intent);
        });

        btnMarker.setOnClickListener(v -> {
            Intent intent = new Intent(this, MarkerManageActivity.class);
            startActivity(intent);
        });

        btnRangeLabel.setOnClickListener(v -> {
            Intent intent = new Intent(this, RangeLabelActivity.class);
            startActivity(intent);
        });
    }
}
