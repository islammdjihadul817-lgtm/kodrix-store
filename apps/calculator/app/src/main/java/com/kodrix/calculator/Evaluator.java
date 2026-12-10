package com.kodrix.calculator;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.Locale;

/**
 * Evaluates what the user typed, e.g. "2×(3+4)−√(16)÷2".
 * A small recursive-descent parser:
 *   expression := term (('+' | '−') term)*
 *   term       := unary (('×' | '÷') unary | implicit-multiply unary)*
 *   unary      := ('−' | '+') unary | power
 *   power      := postfix ('^' unary)?
 *   postfix    := primary ('%' | '!')*
 *   primary    := number | π | e | function '(' expression ')' | '(' expression ')'
 * Missing closing brackets are allowed, so "√(16" works while you type.
 */
public final class Evaluator {

    public static class DivideByZero extends ArithmeticException {
        DivideByZero() {
            super("divide by zero");
        }
    }

    private final String s;
    private final boolean degrees;
    private int pos = 0;

    private Evaluator(String input, boolean degrees) {
        this.s = input;
        this.degrees = degrees;
    }

    /** Returns the value or throws ArithmeticException / IllegalArgumentException. */
    public static double evaluate(String input, boolean degrees) {
        Evaluator p = new Evaluator(input.replace(" ", ""), degrees);
        if (p.s.isEmpty()) throw new IllegalArgumentException("empty");
        double v = p.expression();
        if (p.pos < p.s.length()) throw new IllegalArgumentException("unexpected " + p.s.charAt(p.pos));
        if (Double.isNaN(v) || Double.isInfinite(v)) throw new ArithmeticException("not a number");
        return v;
    }

    /** Nice text for a result: up to 12 significant digits, no trailing zeros, scientific when huge or tiny. */
    public static String format(double v) {
        if (v == 0) return "0";
        double abs = Math.abs(v);
        if (abs >= 1e15 || abs < 1e-9) {
            String t = String.format(Locale.US, "%.8e", v);          // 1.23450000e+20
            String mantissa = t.substring(0, t.indexOf('e'));
            String exp = t.substring(t.indexOf('e') + 1);
            mantissa = new BigDecimal(mantissa).stripTrailingZeros().toPlainString();
            return mantissa + "e" + Integer.parseInt(exp);
        }
        String r = new BigDecimal(v).round(new MathContext(12)).stripTrailingZeros().toPlainString();
        return r.equals("-0") ? "0" : r;
    }

    // ---------------------------------------------------------------- grammar

    private double expression() {
        double v = term();
        while (pos < s.length()) {
            char c = s.charAt(pos);
            if (c == '+') { pos++; v += term(); }
            else if (c == '−' || c == '-') { pos++; v -= term(); }
            else break;
        }
        return v;
    }

    private double term() {
        double v = unary();
        while (pos < s.length()) {
            char c = s.charAt(pos);
            if (c == '×' || c == '*') {
                pos++;
                v *= unary();
            } else if (c == '÷' || c == '/') {
                pos++;
                double d = unary();
                if (d == 0) throw new DivideByZero();
                v /= d;
            } else if (startsPrimary(c)) {
                v *= unary();                          // 2π, 3(4+1), (2)(3), 2sin(30)
            } else {
                break;
            }
        }
        return v;
    }

    private double unary() {
        if (pos < s.length()) {
            char c = s.charAt(pos);
            if (c == '−' || c == '-') { pos++; return -unary(); }
            if (c == '+') { pos++; return unary(); }
        }
        return power();
    }

    private double power() {
        double base = postfix();
        if (pos < s.length() && s.charAt(pos) == '^') {
            pos++;
            return Math.pow(base, unary());            // right-associative: 2^3^2 = 2^9
        }
        return base;
    }

    private double postfix() {
        double v = primary();
        while (pos < s.length()) {
            char c = s.charAt(pos);
            if (c == '%') { pos++; v /= 100; }
            else if (c == '!') { pos++; v = factorial(v); }
            else break;
        }
        return v;
    }

    private double primary() {
        if (pos >= s.length()) throw new IllegalArgumentException("incomplete");
        char c = s.charAt(pos);
        if (c == '(') {
            pos++;
            double v = expression();
            closeBracket();
            return v;
        }
        if (Character.isDigit(c) || c == '.') return number();
        if (c == 'π') { pos++; return Math.PI; }
        if (c == '√') { pos++; return checkedSqrt(primaryOrBracket()); }
        if (s.startsWith("sin", pos)) { pos += 3; return Math.sin(toRad(primaryOrBracket())); }
        if (s.startsWith("cos", pos)) { pos += 3; return Math.cos(toRad(primaryOrBracket())); }
        if (s.startsWith("tan", pos)) { pos += 3; return tan(primaryOrBracket()); }
        if (s.startsWith("ln", pos)) { pos += 2; return checkedLog(primaryOrBracket(), false); }
        if (s.startsWith("log", pos)) { pos += 3; return checkedLog(primaryOrBracket(), true); }
        if (c == 'e') { pos++; return Math.E; }
        throw new IllegalArgumentException("unexpected " + c);
    }

    private double primaryOrBracket() {
        if (pos < s.length() && s.charAt(pos) == '(') {
            pos++;
            double v = expression();
            closeBracket();
            return v;
        }
        return postfix();
    }

    private void closeBracket() {
        if (pos < s.length() && s.charAt(pos) == ')') pos++;   // a missing ')' at the end is fine
        else if (pos < s.length()) throw new IllegalArgumentException("expected )");
    }

    private double number() {
        int start = pos;
        while (pos < s.length() && (Character.isDigit(s.charAt(pos)) || s.charAt(pos) == '.')) pos++;
        // scientific notation coming from a previous result, e.g. 1.5e20
        if (pos < s.length() && s.charAt(pos) == 'e' && pos + 1 < s.length()
                && (Character.isDigit(s.charAt(pos + 1)) || s.charAt(pos + 1) == '-' || s.charAt(pos + 1) == '−')) {
            pos++;
            if (s.charAt(pos) == '-' || s.charAt(pos) == '−') pos++;
            while (pos < s.length() && Character.isDigit(s.charAt(pos))) pos++;
        }
        String n = s.substring(start, pos).replace('−', '-');
        if (n.equals(".")) throw new IllegalArgumentException("lonely dot");
        return Double.parseDouble(n);
    }

    private boolean startsPrimary(char c) {
        return c == '(' || c == 'π' || c == '√' || c == 'e' || c == 's' || c == 'c' || c == 't' || c == 'l'
                || Character.isDigit(c) || c == '.';
    }

    // ---------------------------------------------------------------- maths helpers

    private double toRad(double v) {
        return degrees ? Math.toRadians(v) : v;
    }

    private double tan(double v) {
        if (degrees && Math.abs(v % 180) == 90) throw new ArithmeticException("tan undefined");
        return Math.tan(toRad(v));
    }

    private static double checkedSqrt(double v) {
        if (v < 0) throw new ArithmeticException("negative root");
        return Math.sqrt(v);
    }

    private static double checkedLog(double v, boolean base10) {
        if (v <= 0) throw new ArithmeticException("log of zero or less");
        return base10 ? Math.log10(v) : Math.log(v);
    }

    private static double factorial(double v) {
        if (v < 0 || v != Math.floor(v) || v > 170) throw new ArithmeticException("factorial");
        double r = 1;
        for (int i = 2; i <= (int) v; i++) r *= i;
        return r;
    }
}
