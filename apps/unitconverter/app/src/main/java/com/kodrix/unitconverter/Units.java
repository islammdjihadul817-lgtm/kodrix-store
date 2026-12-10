package com.kodrix.unitconverter;

import java.math.BigDecimal;
import java.math.MathContext;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Every category and unit. Each unit converts to and from its category's base unit. */
public final class Units {

    private Units() {
    }

    public static class Unit {
        public final String name;
        public final String symbol;
        private final double factor;     // how many base units one of this unit is

        Unit(String name, String symbol, double factor) {
            this.name = name;
            this.symbol = symbol;
            this.factor = factor;
        }

        public double toBase(double v) {
            return v * factor;
        }

        public double fromBase(double v) {
            return v / factor;
        }
    }

    /** Temperatures aren't a simple multiply, so they get their own formulas (base = Celsius). */
    static class Temperature extends Unit {
        Temperature(String name, String symbol) {
            super(name, symbol, 1);
        }

        @Override
        public double toBase(double v) {
            if (symbol.equals("°F")) return (v - 32) * 5 / 9;
            if (symbol.equals("K")) return v - 273.15;
            return v;
        }

        @Override
        public double fromBase(double c) {
            if (symbol.equals("°F")) return c * 9 / 5 + 32;
            if (symbol.equals("K")) return c + 273.15;
            return c;
        }
    }

    public static class Category {
        public final String name;
        public final Unit[] units;
        public final int defaultFrom;
        public final int defaultTo;

        Category(String name, int defaultFrom, int defaultTo, Unit... units) {
            this.name = name;
            this.units = units;
            this.defaultFrom = defaultFrom;
            this.defaultTo = defaultTo;
        }
    }

    public static final Category[] CATEGORIES = {
            new Category("Length", 3, 7,
                    new Unit("Millimeter", "mm", 0.001),
                    new Unit("Centimeter", "cm", 0.01),
                    new Unit("Meter", "m", 1),
                    new Unit("Kilometer", "km", 1000),
                    new Unit("Inch", "in", 0.0254),
                    new Unit("Foot", "ft", 0.3048),
                    new Unit("Yard", "yd", 0.9144),
                    new Unit("Mile", "mi", 1609.344),
                    new Unit("Nautical mile", "nmi", 1852)),
            new Category("Weight", 2, 5,
                    new Unit("Milligram", "mg", 0.000001),
                    new Unit("Gram", "g", 0.001),
                    new Unit("Kilogram", "kg", 1),
                    new Unit("Tonne", "t", 1000),
                    new Unit("Ounce", "oz", 0.028349523125),
                    new Unit("Pound", "lb", 0.45359237),
                    new Unit("Stone", "st", 6.35029318)),
            new Category("Temperature", 0, 1,
                    new Temperature("Celsius", "°C"),
                    new Temperature("Fahrenheit", "°F"),
                    new Temperature("Kelvin", "K")),
            new Category("Area", 0, 5,
                    new Unit("Square meter", "m²", 1),
                    new Unit("Square kilometer", "km²", 1000000),
                    new Unit("Square foot", "ft²", 0.09290304),
                    new Unit("Square inch", "in²", 0.00064516),
                    new Unit("Square mile", "mi²", 2589988.110336),
                    new Unit("Acre", "ac", 4046.8564224),
                    new Unit("Hectare", "ha", 10000),
                    new Unit("Decimal (shotangsho)", "dec", 40.468564224),
                    new Unit("Katha", "katha", 66.89),
                    new Unit("Bigha", "bigha", 1337.8)),
            new Category("Volume", 1, 7,
                    new Unit("Milliliter", "mL", 0.001),
                    new Unit("Liter", "L", 1),
                    new Unit("Cubic meter", "m³", 1000),
                    new Unit("Teaspoon", "tsp", 0.00492892159375),
                    new Unit("Tablespoon", "tbsp", 0.01478676478125),
                    new Unit("Cup", "cup", 0.2365882365),
                    new Unit("Fluid ounce", "fl oz", 0.0295735295625),
                    new Unit("Gallon (US)", "gal", 3.785411784)),
            new Category("Speed", 1, 2,
                    new Unit("Meter per second", "m/s", 1),
                    new Unit("Kilometer per hour", "km/h", 1 / 3.6),
                    new Unit("Mile per hour", "mph", 0.44704),
                    new Unit("Knot", "kn", 1852.0 / 3600),
                    new Unit("Foot per second", "ft/s", 0.3048)),
            new Category("Time", 3, 2,
                    new Unit("Millisecond", "ms", 0.001),
                    new Unit("Second", "s", 1),
                    new Unit("Minute", "min", 60),
                    new Unit("Hour", "h", 3600),
                    new Unit("Day", "d", 86400),
                    new Unit("Week", "wk", 604800),
                    new Unit("Month", "mo", 2629746),
                    new Unit("Year", "yr", 31556952)),
            new Category("Data", 4, 3,
                    new Unit("Bit", "b", 0.125),
                    new Unit("Byte", "B", 1),
                    new Unit("Kilobyte", "KB", 1024),
                    new Unit("Megabyte", "MB", 1048576),
                    new Unit("Gigabyte", "GB", 1073741824),
                    new Unit("Terabyte", "TB", 1099511627776.0)),
    };

    public static double convert(double value, Unit from, Unit to) {
        return to.fromBase(from.toBase(value));
    }

    /** "1,234.5678", or "1.2346e15" for huge / tiny numbers. */
    public static String format(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return "—";
        if (v == 0) return "0";
        double abs = Math.abs(v);
        if (abs >= 1e12 || abs < 1e-6) {
            String t = String.format(Locale.US, "%.4e", v);
            String mantissa = new BigDecimal(t.substring(0, t.indexOf('e'))).stripTrailingZeros().toPlainString();
            return mantissa + "e" + Integer.parseInt(t.substring(t.indexOf('e') + 1));
        }
        BigDecimal rounded = new BigDecimal(v).round(new MathContext(10)).stripTrailingZeros();
        DecimalFormat df = new DecimalFormat("#,##0.##########", DecimalFormatSymbols.getInstance(Locale.US));
        String r = df.format(rounded);
        return r.equals("-0") ? "0" : r;
    }
}
