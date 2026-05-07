package com.example.lfia.ui;

import android.app.AlertDialog;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ListView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.lfia.R;
import com.example.lfia.db.DatabaseHelper;
import com.example.lfia.model.Marker;

import java.util.ArrayList;
import java.util.List;

public class MarkerManageActivity extends AppCompatActivity {

    private ListView listView;
    private DatabaseHelper db;
    private List<Marker> markers = new ArrayList<>();
    private ArrayAdapter<String> adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_marker_manage);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("Marker Management");
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        db = DatabaseHelper.getInstance(this);
        listView = findViewById(R.id.list_markers);

        findViewById(R.id.btn_add_marker).setOnClickListener(v -> showAddMarkerDialog());

        listView.setOnItemLongClickListener((parent, view, position, id) -> {
            new AlertDialog.Builder(this)
                    .setTitle("Options")
                    .setItems(new CharSequence[]{"Edit", "Delete"}, (dialog, which) -> {
                        if (which == 0) {
                            showEditMarkerDialog(position);
                        } else {
                            new AlertDialog.Builder(this)
                                    .setTitle("Delete Marker")
                                    .setMessage("Delete \"" + markers.get(position).getName() + "\" and all related data?")
                                    .setPositiveButton("Delete", (d, w) -> {
                                        db.deleteMarker(markers.get(position).getId());
                                        loadMarkers();
                                    })
                                    .setNegativeButton("Cancel", null)
                                    .show();
                        }
                    })
                    .show();
            return true;
        });

        loadMarkers();
    }

    private void loadMarkers() {
        markers = db.getAllMarkers();
        List<String> names = new ArrayList<>();
        for (Marker m : markers) {
            names.add(m.getName());
        }
        adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, names);
        listView.setAdapter(adapter);
    }

    private void showAddMarkerDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Add Marker");

        final EditText input = new EditText(this);
        input.setHint("Marker name (e.g., CRP, hCG)");
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        builder.setView(input);

        builder.setPositiveButton("Add", (dialog, which) -> {
            String name = input.getText().toString().trim();
            if (!name.isEmpty()) {
                db.addMarker(name);
                loadMarkers();
            }
        });
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void showEditMarkerDialog(int position) {
        Marker marker = markers.get(position);

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Edit Marker");

        final EditText input = new EditText(this);
        input.setText(marker.getName());
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        builder.setView(input);

        builder.setPositiveButton("Save", (dialog, which) -> {
            String name = input.getText().toString().trim();
            if (!name.isEmpty()) {
                db.updateMarker(marker.getId(), name);
                loadMarkers();
            }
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
