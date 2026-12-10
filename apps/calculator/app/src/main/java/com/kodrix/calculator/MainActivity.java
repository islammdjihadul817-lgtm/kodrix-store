package com.kodrix.calculator;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.HapticFeedbackConstants;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    private static final String OPERATORS = "+−×÷^";
    private static final int MAX_LENGTH = 120;
    private static final int MAX_HISTORY = 100;

    private TextView expressionView;
    private TextView previewView;
    private TextView angleView;
    private View sciPanel;
    private View mainKeys;
    private SharedPreferences prefs;

    private String expression = "";
    private boolean justEvaluated = false;
    private boolean degrees = true;
    private boolean scientific = false;
    private final List<String[]> history = new ArrayList<>();   // {expression, result}

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        prefs = getSharedPreferences("calculator", MODE_PRIVATE);
        expression = prefs.getString("expression", "");
        degrees = prefs.getBoolean("degrees", true);
        scientific = prefs.getBoolean("scientific", false);
        loadHistory();

        expressionView = findViewById(R.id.expression);
        previewView = findViewById(R.id.preview);
        angleView = findViewById(R.id.angle_mode);
        sciPanel = findViewById(R.id.sci_panel);
        mainKeys = findViewById(R.id.main_keys);

        wireKeys(findViewById(R.id.keypad));
        ((MaterialButton) findViewById(R.id.key_ac)).setTextColor(color(R.color.c_primary));

        findViewById(R.id.key_del).setOnLongClickListener(v -> {
            clearAll();
            return true;
        });
        findViewById(R.id.btn_sci).setOnClickListener(v -> {
            scientific = !scientific;
            applyScientific();
        });
        findViewById(R.id.btn_history).setOnClickListener(v -> showHistory());
        angleView.setOnClickListener(v -> {
            degrees = !degrees;
            angleView.setText(degrees ? "DEG" : "RAD");
            refresh();
        });
        findViewById(R.id.display).setOnLongClickListener(v -> {
            copy(currentResultOrExpression());
            return true;
        });

        angleView.setText(degrees ? "DEG" : "RAD");
        applyScientific();
        refresh();
    }

    @Override
    protected void onPause() {
        super.onPause();
        prefs.edit()
                .putString("expression", expression)
                .putBoolean("degrees", degrees)
                .putBoolean("scientific", scientific)
                .apply();
    }

    /** Every key carries its job in android:tag: text to insert, or "#ac", "#del", "#eq", "#neg". */
    private void wireKeys(View view) {
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) wireKeys(group.getChildAt(i));
        } else if (view instanceof MaterialButton && view.getTag() != null) {
            final String tag = view.getTag().toString();
            view.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                onKey(tag);
            });
        }
    }

    private void onKey(String key) {
        switch (key) {
            case "#ac": clearAll(); return;
            case "#del": backspace(); return;
            case "#eq": equals(); return;
            case "#neg": negate(); return;
            default: insert(key);
        }
    }

    // ---------------------------------------------------------------- editing

    private void insert(String t) {
        boolean isOperator = t.length() == 1 && OPERATORS.contains(t);
        boolean startsNumber = Character.isDigit(t.charAt(0)) || t.equals(".");

        if (justEvaluated) {
            // after "=": a number starts fresh, an operator keeps going from the result
            if (!isOperator && !t.equals("%") && !t.equals("!")) expression = "";
            justEvaluated = false;
        }
        if (expression.length() >= MAX_LENGTH) return;

        char last = expression.isEmpty() ? 0 : expression.charAt(expression.length() - 1);

        if (isOperator) {
            if (expression.isEmpty()) {
                if (t.equals("−")) expression = "−";
                refresh();
                return;
            }
            if (last == '(' && !t.equals("−")) return;
            if (OPERATORS.indexOf(last) >= 0) {
                // "5×−" is fine (negative number); otherwise replace the last operator
                if (t.equals("−") && last != '−' && last != '+') {
                    expression += t;
                } else {
                    expression = expression.substring(0, expression.length() - 1) + t;
                    // drop a second operator too: "5×−" then "+" gives "5+"
                    char before = expression.length() >= 2 ? expression.charAt(expression.length() - 2) : 0;
                    if (OPERATORS.indexOf(before) >= 0) {
                        expression = expression.substring(0, expression.length() - 2) + t;
                    }
                }
                refresh();
                return;
            }
            expression += t;
        } else if (t.equals(".")) {
            String number = trailingNumber();
            if (number.contains(".")) return;
            expression += number.isEmpty() ? "0." : ".";
        } else if (t.equals("%") || t.equals("!") || t.equals(")")) {
            if (expression.isEmpty() || OPERATORS.indexOf(last) >= 0 || last == '(') return;
            if (t.equals(")") && openBrackets() <= 0) return;
            expression += t;
        } else if (startsNumber && last == '0' && trailingNumber().equals("0")) {
            // no leading zeros: "0" then "7" gives "7"
            expression = expression.substring(0, expression.length() - 1) + t;
        } else {
            expression += t;
        }
        refresh();
    }

    private void backspace() {
        justEvaluated = false;
        if (expression.isEmpty()) return;
        // delete whole function names at once: "sin(" "cos(" "tan(" "log(" "ln(" "√("
        String[] chunks = {"sin(", "cos(", "tan(", "log(", "ln(", "√("};
        for (String c : chunks) {
            if (expression.endsWith(c)) {
                expression = expression.substring(0, expression.length() - c.length());
                refresh();
                return;
            }
        }
        expression = expression.substring(0, expression.length() - 1);
        refresh();
    }

    private void clearAll() {
        expression = "";
        justEvaluated = false;
        refresh();
        expressionView.setAlpha(0f);
        expressionView.animate().alpha(1f).setDuration(180).start();
    }

    /** ± : turns the number you're typing into (−number) and back. */
    private void negate() {
        justEvaluated = false;
        String number = trailingNumber();
        if (number.isEmpty()) {
            insert("−");
            return;
        }
        int start = expression.length() - number.length();
        if (start >= 2 && expression.startsWith("(−", start - 2)) {
            expression = expression.substring(0, start - 2) + number;
        } else {
            expression = expression.substring(0, start) + "(−" + number;
        }
        refresh();
    }

    private void equals() {
        if (expression.isEmpty() || justEvaluated) return;
        try {
            String result = Evaluator.format(Evaluator.evaluate(closed(expression), degrees));
            addHistory(closed(expression), result);
            expression = result;
            justEvaluated = true;
            previewView.setText("");
            setExpressionText();
            expressionView.setTranslationY(40f);
            expressionView.setAlpha(0.4f);
            expressionView.animate().translationY(0f).alpha(1f).setDuration(220).start();
        } catch (Evaluator.DivideByZero e) {
            showError(getString(R.string.divide_by_zero));
        } catch (RuntimeException e) {
            showError(getString(R.string.error));
        }
    }

    // ---------------------------------------------------------------- display

    private void refresh() {
        setExpressionText();
        previewView.setText(livePreview());
    }

    private void setExpressionText() {
        String text = expression.isEmpty() ? "0" : expression;
        expressionView.setText(text);
        // shrink long expressions so they stay readable
        int len = text.length();
        float size = len <= 8 ? 56 : len <= 12 ? 46 : len <= 18 ? 36 : 28;
        expressionView.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        expressionView.setTextColor(color(R.color.c_onSurface));
    }

    private String livePreview() {
        if (expression.isEmpty() || justEvaluated) return "";
        boolean hasWork = false;
        for (int i = 1; i < expression.length(); i++) {
            char c = expression.charAt(i);
            if (OPERATORS.indexOf(c) >= 0 || c == '%' || c == '!' || Character.isLetter(c) || c == 'π' || c == '√') {
                hasWork = true;
                break;
            }
        }
        if (!hasWork) return "";
        try {
            return "= " + Evaluator.format(Evaluator.evaluate(closed(expression), degrees));
        } catch (RuntimeException e) {
            return "";
        }
    }

    private void showError(String message) {
        previewView.setText(message);
        previewView.setTextColor(color(R.color.c_error));
        previewView.setTranslationX(24f);
        previewView.animate().translationX(0f).setDuration(260).start();
        previewView.postDelayed(() -> previewView.setTextColor(
                color(R.color.c_onSurfaceVariant)), 1600);
    }

    private void applyScientific() {
        sciPanel.setVisibility(scientific ? View.VISIBLE : View.GONE);
        angleView.setVisibility(scientific ? View.VISIBLE : View.INVISIBLE);
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) mainKeys.getLayoutParams();
        lp.height = dp(scientific ? 360 : 420);
        mainKeys.setLayoutParams(lp);
        MaterialButton sci = findViewById(R.id.btn_sci);
        sci.setIconTint(android.content.res.ColorStateList.valueOf(
                color(scientific ? R.color.c_primary : R.color.c_onSurfaceVariant)));
    }

    // ---------------------------------------------------------------- history

    private void addHistory(String expr, String result) {
        if (!history.isEmpty() && history.get(0)[0].equals(expr)) return;
        history.add(0, new String[]{expr, result});
        while (history.size() > MAX_HISTORY) history.remove(history.size() - 1);
        saveHistory();
    }

    private void loadHistory() {
        history.clear();
        try {
            JSONArray arr = new JSONArray(prefs.getString("history", "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                history.add(new String[]{o.getString("e"), o.getString("r")});
            }
        } catch (Exception ignored) {
            // corrupted history: start empty
        }
    }

    private void saveHistory() {
        JSONArray arr = new JSONArray();
        try {
            for (String[] h : history) arr.put(new JSONObject().put("e", h[0]).put("r", h[1]));
        } catch (Exception ignored) {
        }
        prefs.edit().putString("history", arr.toString()).apply();
    }

    private void showHistory() {
        BottomSheetDialog sheet = new BottomSheetDialog(this);
        View view = LayoutInflater.from(this).inflate(R.layout.sheet_history, null);
        RecyclerView list = view.findViewById(R.id.list);
        View empty = view.findViewById(R.id.empty);
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(new HistoryAdapter(entry -> {
            expression = entry[1];
            justEvaluated = true;
            refresh();
            sheet.dismiss();
        }));
        empty.setVisibility(history.isEmpty() ? View.VISIBLE : View.GONE);
        list.setVisibility(history.isEmpty() ? View.GONE : View.VISIBLE);
        view.findViewById(R.id.btn_clear).setOnClickListener(v -> {
            history.clear();
            saveHistory();
            sheet.dismiss();
        });
        sheet.setContentView(view);
        sheet.show();
    }

    private interface OnEntry {
        void pick(String[] entry);
    }

    private class HistoryAdapter extends RecyclerView.Adapter<HistoryAdapter.Holder> {
        private final OnEntry onEntry;

        HistoryAdapter(OnEntry onEntry) {
            this.onEntry = onEntry;
        }

        class Holder extends RecyclerView.ViewHolder {
            final TextView expr;
            final TextView result;

            Holder(View v) {
                super(v);
                expr = v.findViewById(R.id.item_expr);
                result = v.findViewById(R.id.item_result);
            }
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_history, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder h, int position) {
            final String[] entry = history.get(position);
            h.expr.setText(entry[0]);
            h.result.setText("= " + entry[1]);
            h.itemView.setOnClickListener(v -> onEntry.pick(entry));
            h.itemView.setOnLongClickListener(v -> {
                copy(entry[1]);
                return true;
            });
        }

        @Override
        public int getItemCount() {
            return history.size();
        }
    }

    // ---------------------------------------------------------------- helpers

    /** The number at the end of the expression ("12.5" in "3+12.5"), or "" if it ends with something else. */
    private String trailingNumber() {
        int i = expression.length();
        while (i > 0 && (Character.isDigit(expression.charAt(i - 1)) || expression.charAt(i - 1) == '.')) i--;
        return expression.substring(i);
    }

    private int openBrackets() {
        int open = 0;
        for (int i = 0; i < expression.length(); i++) {
            if (expression.charAt(i) == '(') open++;
            else if (expression.charAt(i) == ')') open--;
        }
        return open;
    }

    /** Adds the missing ")" and drops a dangling operator, so "2×(3+" still has an answer. */
    private String closed(String expr) {
        String e = expr;
        while (!e.isEmpty() && OPERATORS.indexOf(e.charAt(e.length() - 1)) >= 0) e = e.substring(0, e.length() - 1);
        StringBuilder sb = new StringBuilder(e);
        int open = 0;
        for (int i = 0; i < e.length(); i++) {
            if (e.charAt(i) == '(') open++;
            else if (e.charAt(i) == ')') open--;
        }
        for (int i = 0; i < open; i++) sb.append(')');
        return sb.toString();
    }

    private String currentResultOrExpression() {
        String preview = previewView.getText().toString();
        return preview.startsWith("= ") ? preview.substring(2) : (expression.isEmpty() ? "0" : expression);
    }

    private void copy(String text) {
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("result", text));
        Toast.makeText(this, R.string.copied, Toast.LENGTH_SHORT).show();
    }

    private int color(int res) {
        return ContextCompat.getColor(this, res);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
