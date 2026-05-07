package com.example.lfia.db;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.example.lfia.model.DataPoint;
import com.example.lfia.model.FitParam;
import com.example.lfia.model.Marker;
import com.example.lfia.model.RangeLabel;

import java.util.ArrayList;
import java.util.List;

public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "lfia.db";
    private static final int DATABASE_VERSION = 1;

    private static final String TABLE_MARKER = "Marker";
    private static final String TABLE_DATA_POINT = "DataPoint";
    private static final String TABLE_FIT_PARAM = "FitParam";
    private static final String TABLE_RANGE_LABEL = "RangeLabel";

    private static DatabaseHelper instance;

    public static synchronized DatabaseHelper getInstance(Context context) {
        if (instance == null) {
            instance = new DatabaseHelper(context.getApplicationContext());
        }
        return instance;
    }

    private DatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE_MARKER + " (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL)");
        db.execSQL("CREATE TABLE " + TABLE_DATA_POINT + " (id INTEGER PRIMARY KEY AUTOINCREMENT, marker_id INTEGER, concentration REAL, signal REAL, image_path TEXT, t_roi TEXT, c_roi TEXT, FOREIGN KEY(marker_id) REFERENCES " + TABLE_MARKER + "(id))");
        db.execSQL("CREATE TABLE " + TABLE_FIT_PARAM + " (marker_id INTEGER PRIMARY KEY, A REAL, B REAL, C REAL, D REAL, R2 REAL, FOREIGN KEY(marker_id) REFERENCES " + TABLE_MARKER + "(id))");
        db.execSQL("CREATE TABLE " + TABLE_RANGE_LABEL + " (id INTEGER PRIMARY KEY AUTOINCREMENT, marker_id INTEGER, min REAL, max REAL, label TEXT, FOREIGN KEY(marker_id) REFERENCES " + TABLE_MARKER + "(id))");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_RANGE_LABEL);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_FIT_PARAM);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_DATA_POINT);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_MARKER);
        onCreate(db);
    }

    // ==================== Marker CRUD ====================

    public long addMarker(String name) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("name", name);
        return db.insert(TABLE_MARKER, null, values);
    }

    public List<Marker> getAllMarkers() {
        List<Marker> markers = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.query(TABLE_MARKER, null, null, null, null, null, "id DESC");
        if (cursor.moveToFirst()) {
            do {
                Marker m = new Marker(cursor.getLong(0), cursor.getString(1));
                markers.add(m);
            } while (cursor.moveToNext());
        }
        cursor.close();
        return markers;
    }

    public Marker getMarker(long id) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.query(TABLE_MARKER, null, "id=?", new String[]{String.valueOf(id)}, null, null, null);
        Marker marker = null;
        if (cursor.moveToFirst()) {
            marker = new Marker(cursor.getLong(0), cursor.getString(1));
        }
        cursor.close();
        return marker;
    }

    public int updateMarker(long id, String name) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("name", name);
        return db.update(TABLE_MARKER, values, "id=?", new String[]{String.valueOf(id)});
    }

    public int deleteMarker(long id) {
        SQLiteDatabase db = getWritableDatabase();
        db.delete(TABLE_DATA_POINT, "marker_id=?", new String[]{String.valueOf(id)});
        db.delete(TABLE_FIT_PARAM, "marker_id=?", new String[]{String.valueOf(id)});
        db.delete(TABLE_RANGE_LABEL, "marker_id=?", new String[]{String.valueOf(id)});
        return db.delete(TABLE_MARKER, "id=?", new String[]{String.valueOf(id)});
    }

    // ==================== DataPoint CRUD ====================

    public long addDataPoint(DataPoint dp) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("marker_id", dp.getMarkerId());
        values.put("concentration", dp.getConcentration());
        values.put("signal", dp.getSignal());
        values.put("image_path", dp.getImagePath() != null ? dp.getImagePath() : "");
        values.put("t_roi", dp.getTRoiRect() != null ? dp.getTRoiRect() : "");
        values.put("c_roi", dp.getCRoiRect() != null ? dp.getCRoiRect() : "");
        return db.insert(TABLE_DATA_POINT, null, values);
    }

    public List<DataPoint> getDataPointsByMarker(long markerId) {
        List<DataPoint> points = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.query(TABLE_DATA_POINT, null, "marker_id=?", new String[]{String.valueOf(markerId)}, null, null, "concentration ASC");
        if (cursor.moveToFirst()) {
            do {
                DataPoint dp = new DataPoint();
                dp.setId(cursor.getLong(0));
                dp.setMarkerId(cursor.getLong(1));
                dp.setConcentration(cursor.getDouble(2));
                dp.setSignal(cursor.getDouble(3));
                dp.setImagePath(cursor.getString(4));
                dp.setTRoiRect(cursor.getString(5));
                dp.setCRoiRect(cursor.getString(6));
                points.add(dp);
            } while (cursor.moveToNext());
        }
        cursor.close();
        return points;
    }

    public int updateDataPoint(DataPoint dp) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("concentration", dp.getConcentration());
        values.put("signal", dp.getSignal());
        values.put("image_path", dp.getImagePath() != null ? dp.getImagePath() : "");
        values.put("t_roi", dp.getTRoiRect() != null ? dp.getTRoiRect() : "");
        values.put("c_roi", dp.getCRoiRect() != null ? dp.getCRoiRect() : "");
        return db.update(TABLE_DATA_POINT, values, "id=?", new String[]{String.valueOf(dp.getId())});
    }

    public int deleteDataPoint(long id) {
        SQLiteDatabase db = getWritableDatabase();
        return db.delete(TABLE_DATA_POINT, "id=?", new String[]{String.valueOf(id)});
    }

    // ==================== FitParam CRUD ====================

    public long saveFitParam(FitParam fp) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("marker_id", fp.getMarkerId());
        values.put("A", fp.getA());
        values.put("B", fp.getB());
        values.put("C", fp.getC());
        values.put("D", fp.getD());
        values.put("R2", fp.getR2());
        db.delete(TABLE_FIT_PARAM, "marker_id=?", new String[]{String.valueOf(fp.getMarkerId())});
        return db.insert(TABLE_FIT_PARAM, null, values);
    }

    public FitParam getFitParam(long markerId) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.query(TABLE_FIT_PARAM, null, "marker_id=?", new String[]{String.valueOf(markerId)}, null, null, null);
        FitParam fp = null;
        if (cursor.moveToFirst()) {
            fp = new FitParam();
            fp.setMarkerId(cursor.getLong(0));
            fp.setA(cursor.getDouble(1));
            fp.setB(cursor.getDouble(2));
            fp.setC(cursor.getDouble(3));
            fp.setD(cursor.getDouble(4));
            fp.setR2(cursor.getDouble(5));
        }
        cursor.close();
        return fp;
    }

    // ==================== RangeLabel CRUD ====================

    public long addRangeLabel(RangeLabel rl) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("marker_id", rl.getMarkerId());
        values.put("min", rl.getMin());
        values.put("max", rl.getMax());
        values.put("label", rl.getLabel());
        return db.insert(TABLE_RANGE_LABEL, null, values);
    }

    public List<RangeLabel> getRangeLabelsByMarker(long markerId) {
        List<RangeLabel> labels = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.query(TABLE_RANGE_LABEL, null, "marker_id=?", new String[]{String.valueOf(markerId)}, null, null, "min ASC");
        if (cursor.moveToFirst()) {
            do {
                RangeLabel rl = new RangeLabel();
                rl.setId(cursor.getLong(0));
                rl.setMarkerId(cursor.getLong(1));
                rl.setMin(cursor.getDouble(2));
                rl.setMax(cursor.getDouble(3));
                rl.setLabel(cursor.getString(4));
                labels.add(rl);
            } while (cursor.moveToNext());
        }
        cursor.close();
        return labels;
    }

    public int updateRangeLabel(RangeLabel rl) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("min", rl.getMin());
        values.put("max", rl.getMax());
        values.put("label", rl.getLabel());
        return db.update(TABLE_RANGE_LABEL, values, "id=?", new String[]{String.valueOf(rl.getId())});
    }

    public int deleteRangeLabel(long id) {
        SQLiteDatabase db = getWritableDatabase();
        return db.delete(TABLE_RANGE_LABEL, "id=?", new String[]{String.valueOf(id)});
    }
}
