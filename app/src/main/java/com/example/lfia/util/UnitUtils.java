package com.example.lfia.util;

import java.util.Locale;

public class UnitUtils {

    public static final String UNIT_PG_ML = "pg/mL";
    public static final String UNIT_NG_ML = "ng/mL";
    public static final String UNIT_UG_ML = "\u03BCg/mL";

    public static final String[] UNITS = {UNIT_PG_ML, UNIT_NG_ML, UNIT_UG_ML};

    public static double toBaseUnit(double value, String unit) {
        switch (unit) {
            case UNIT_PG_ML:
                return value / 1000.0;
            case UNIT_UG_ML:
                return value * 1000.0;
            default:
                return value;
        }
    }

    public static double fromBaseUnit(double value, String unit) {
        switch (unit) {
            case UNIT_PG_ML:
                return value * 1000.0;
            case UNIT_UG_ML:
                return value / 1000.0;
            default:
                return value;
        }
    }

    public static double convert(double value, String fromUnit, String toUnit) {
        double base = toBaseUnit(value, fromUnit);
        return fromBaseUnit(base, toUnit);
    }

    public static String formatConcentration(double concentration, String unit) {
        if (concentration < 0) return "N/A";
        if (concentration >= 1e6) {
            return String.format(Locale.getDefault(), "%.2f %s", concentration / 1e6, unit);
        } else if (concentration >= 1e3) {
            return String.format(Locale.getDefault(), "%.2f %s", concentration / 1e3, unit);
        } else if (concentration >= 1) {
            return String.format(Locale.getDefault(), "%.2f %s", concentration, unit);
        } else {
            return String.format(Locale.getDefault(), "%.4f %s", concentration, unit);
        }
    }
}
