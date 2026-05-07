package com.example.lfia.ui;

import android.app.AlertDialog;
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
import com.example.lfia.model.Marker;
import com.example.lfia.model.RangeLabel;

import java.util.ArrayList;
import java.util.List;

public class RangeLabelActivity extends AppCompatActivity {

    private Spinner spinnerMarker;
    private ListView listView;
    private TextView tvEmpty;

    private DatabaseHelper db;
    private List<Marker> markers = new ArrayList<>();
    private List<RangeLabel> currentLabels = new ArrayList<>();
    private long selectedMarkerId = -1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_range_label);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("Concentration Range Labels");
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        db = DatabaseHelper.getInstance(this);

        spinnerMarker = findViewById(R.id.spinner_marker);
        listView = findViewById(R.id.list_range_labels);
        tvEmpty = findViewById(R.id.tv_empty);

        findViewById(R.id.btn_add_range).setOnClickListener(v -> showAddRangeDialog());

        listView.setOnItemLongClickListener((parent, view, position, id) -> {
            new AlertDialog.Builder(this)
                    .setTitle("Options")
                    .setItems(new CharSequence[]{"Edit", "Delete"}, (dialog, which) -> {
                        if (which == 0) {
                            showEditRangeDialog(position);
                        } else {
                            db.deleteRangeLabel(currentLabels.get(position).getId());
                            loadLabels();
                        }
                    })
                    .show();
            return true;
        });

        loadMarkers();

        spinnerMarker.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < markers.size()) {
                    selectedMarkerId = markers.get(position).getId();
                    loadLabels();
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
            tvEmpty.setVisibility(View.VISIBLE);
            tvEmpty.setText("No markers. Please add a marker first.");
        }
    }

    private void loadLabels() {
        if (selectedMarkerId < 0) return;

        currentLabels = db.getRangeLabelsByMarker(selectedMarkerId);
        List<String> displays = new ArrayList<>();
        for (RangeLabel rl : currentLabels) {
            displays.add(String.format("%.2f ~ %.2f  :  %s", rl.getMin(), rl.getMax(), rl.getLabel()));
        }

        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, displays);
        listView.setAdapter(adapter);

        tvEmpty.setVisibility(currentLabels.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void showAddRangeDialog() {
        if (selectedMarkerId < 0) {
            new AlertDialog.Builder(this).setMessage("Please select a marker first.").setPositiveButton("OK", null).show();
            return;
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Add Range Label");

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(50, 40, 50, 40);

        final EditText etMin = new EditText(this);
        etMin.setHint("Min concentration");
        etMin.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        layout.addView(etMin);

        final EditText etMax = new EditText(this);
        etMax.setHint("Max concentration");
        etMax.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        layout.addView(etMax);

        final Spinner spinnerUnit = new Spinner(this);
        String[] units = {"ng/mL", "pg/mL", "\u03BCg/mL"};
        ArrayAdapter<String> unitAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, units);
        unitAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerUnit.setAdapter(unitAdapter);
        layout.addView(spinnerUnit);

        final EditText etLabel = new EditText(this);
        etLabel.setHint("Label (e.g., Normal, Mild, Severe)");
        etLabel.setInputType(InputType.TYPE_CLASS_TEXT);
        layout.addView(etLabel);

        builder.setView(layout);

        builder.setPositiveButton("Add", (dialog, which) -> {
            String minStr = etMin.getText().toString().trim();
            String maxStr = etMax.getText().toString().trim();
            String label = etLabel.getText().toString().trim();
            if (minStr.isEmpty() || maxStr.isEmpty() || label.isEmpty()) return;

            double min = Double.parseDouble(minStr);
            double max = Double.parseDouble(maxStr);

            RangeLabel rl = new RangeLabel(selectedMarkerId, min, max, label);
            db.addRangeLabel(rl);
            loadLabels();
        });

        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void showEditRangeDialog(int position) {
        RangeLabel rl = currentLabels.get(position);

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Edit Range Label");

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(50, 40, 50, 40);

        final EditText etMin = new EditText(this);
        etMin.setText(String.valueOf(rl.getMin()));
        etMin.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        layout.addView(etMin);

        final EditText etMax = new EditText(this);
        etMax.setText(String.valueOf(rl.getMax()));
        etMax.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        layout.addView(etMax);

        final EditText etLabel = new EditText(this);
        etLabel.setText(rl.getLabel());
        etLabel.setInputType(InputType.TYPE_CLASS_TEXT);
        layout.addView(etLabel);

        builder.setView(layout);

        builder.setPositiveButton("Save", (dialog, which) -> {
            String minStr = etMin.getText().toString().trim();
            String maxStr = etMax.getText().toString().trim();
            String label = etLabel.getText().toString().trim();
            if (minStr.isEmpty() || maxStr.isEmpty() || label.isEmpty()) return;

            rl.setMin(Double.parseDouble(minStr));
            rl.setMax(Double.parseDouble(maxStr));
            rl.setLabel(label);
            db.updateRangeLabel(rl);
            loadLabels();
        });

        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}
