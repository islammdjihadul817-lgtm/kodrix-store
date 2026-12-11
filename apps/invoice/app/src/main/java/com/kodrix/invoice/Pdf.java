package com.kodrix.invoice;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;

import androidx.core.content.res.ResourcesCompat;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Draws an invoice on A4 pages and saves it as a PDF file. */
public class Pdf {
    private static final int W = 595, H = 842, M = 44;
    private static final int ACCENT = 0xFF0369A1, INK = 0xFF111A22, MUTED = 0xFF5B6B7A, FILL = 0xFFEEF4FA, LINE = 0xFFDCE5EE;

    private final Context ctx;
    private final Store store;
    private final Typeface regular, semibold, bold, black;
    private PdfDocument doc;
    private PdfDocument.Page page;
    private Canvas c;
    private int pageNo = 0;

    public Pdf(Context ctx, Store store) {
        this.ctx = ctx;
        this.store = store;
        regular = font(R.font.inter_regular);
        semibold = font(R.font.inter_semibold);
        bold = font(R.font.inter_bold);
        black = font(R.font.inter_extrabold);
    }

    private Typeface font(int id) {
        try {
            Typeface t = ResourcesCompat.getFont(ctx, id);
            return t != null ? t : Typeface.DEFAULT;
        } catch (Exception e) {
            return Typeface.DEFAULT;
        }
    }

    private Paint paint(Typeface t, float size, int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(t);
        p.setTextSize(size);
        p.setColor(color);
        return p;
    }

    public File write(Invoice v) throws IOException {
        doc = new PdfDocument();
        pageNo = 0;
        newPage();
        SimpleDateFormat df = new SimpleDateFormat("d MMM yyyy", Locale.US);

        // ---- header
        Paint fill = new Paint();
        fill.setColor(ACCENT);
        c.drawRect(0, 0, W, 8, fill);

        String business = store.business("name", "Your Business");
        c.drawText(business, M, 70, paint(bold, 20, INK));
        Paint title = paint(black, 28, ACCENT);
        title.setTextAlign(Paint.Align.RIGHT);
        c.drawText("INVOICE", W - M, 72, title);

        float y = 92;
        Paint small = paint(regular, 10, MUTED);
        List<String> left = new ArrayList<>();
        for (String k : new String[]{"email", "phone"}) {
            String s = store.business(k, "").trim();
            if (!s.isEmpty()) left.add(s);
        }
        for (String s : store.business("address", "").split("\n")) if (!s.trim().isEmpty()) left.add(s.trim());
        List<String[]> right = new ArrayList<>();
        right.add(new String[]{"Invoice no.", v.number});
        right.add(new String[]{"Issued", df.format(new Date(v.issued))});
        if (v.due > 0) right.add(new String[]{"Due", df.format(new Date(v.due))});
        float ly = y, ry = y;
        for (String s : left) {
            c.drawText(s, M, ly, small);
            ly += 15;
        }
        Paint label = paint(regular, 10, MUTED);
        label.setTextAlign(Paint.Align.RIGHT);
        Paint value = paint(semibold, 10, INK);
        value.setTextAlign(Paint.Align.RIGHT);
        for (String[] r : right) {
            c.drawText(r[1], W - M, ry, value);
            c.drawText(r[0], W - M - 90, ry, label);
            ry += 15;
        }
        if (v.paid) {
            Paint stamp = paint(black, 12, 0xFF059669);
            stamp.setTextAlign(Paint.Align.RIGHT);
            c.drawText("PAID", W - M, ry + 4, stamp);
            ry += 18;
        }
        y = Math.max(ly, ry) + 22;

        // ---- bill to
        Paint caps = paint(bold, 9, MUTED);
        caps.setLetterSpacing(0.12f);
        c.drawText("BILL TO", M, y, caps);
        y += 18;
        c.drawText(v.customer, M, y, paint(bold, 13, INK));
        y += 16;
        if (!v.email.trim().isEmpty()) {
            c.drawText(v.email.trim(), M, y, small);
            y += 14;
        }
        for (String s : v.address.split("\n")) {
            if (s.trim().isEmpty()) continue;
            c.drawText(s.trim(), M, y, small);
            y += 14;
        }
        y += 18;

        // ---- items table
        y = tableHeader(y);
        Paint cell = paint(regular, 10.5f, INK);
        Paint num = paint(regular, 10.5f, INK);
        num.setTextAlign(Paint.Align.RIGHT);
        Paint sep = new Paint();
        sep.setColor(LINE);
        DecimalFormat qf = new DecimalFormat("0.##", DecimalFormatSymbols.getInstance(Locale.US));
        for (Invoice.Item it : v.items) {
            if (y > H - 120) {
                newPage();
                y = tableHeader(60);
            }
            String d = it.description.trim().isEmpty() ? "—" : it.description.trim();
            int fit = cell.breakText(d, true, 280, null);
            if (fit < d.length()) d = d.substring(0, Math.max(0, fit - 1)) + "…";
            c.drawText(d, M + 10, y + 16, cell);
            c.drawText(qf.format(it.qty), 380, y + 16, num);
            c.drawText(store.money(it.price), 470, y + 16, num);
            c.drawText(store.money(it.amount()), W - M - 10, y + 16, num);
            y += 26;
            c.drawRect(M, y - 1, W - M, y, sep);
        }

        // ---- totals
        if (y > H - 170) {
            newPage();
            y = 60;
        }
        y += 18;
        float lx = 360;
        y = totalRow("Subtotal", store.money(v.subtotal()), lx, y, false);
        if (v.discountPct > 0) y = totalRow("Discount (" + qf.format(v.discountPct) + "%)", "−" + store.money(v.discount()), lx, y, false);
        if (v.taxPct > 0) y = totalRow("Tax (" + qf.format(v.taxPct) + "%)", store.money(v.tax()), lx, y, false);
        y += 4;
        Paint band = new Paint();
        band.setColor(FILL);
        c.drawRoundRect(lx - 12, y - 4, W - M, y + 30, 8, 8, band);
        y = totalRow("Total", store.money(v.total()), lx, y + 16, true);

        // ---- notes
        if (!v.notes.trim().isEmpty()) {
            y += 24;
            if (y > H - 100) {
                newPage();
                y = 60;
            }
            c.drawText("NOTES", M, y, caps);
            y += 16;
            Paint body = paint(regular, 10, MUTED);
            for (String para : v.notes.trim().split("\n")) {
                for (String line : wrap(para, body, W - 2 * M)) {
                    if (y > H - 60) break;
                    c.drawText(line, M, y, body);
                    y += 14;
                }
            }
        }

        footer();
        doc.finishPage(page);
        page = null;
        File dir = new File(ctx.getCacheDir(), "invoices");
        if (!dir.exists() && !dir.mkdirs()) throw new IOException("no folder");
        File out = new File(dir, v.number.replaceAll("[^A-Za-z0-9_-]", "_") + ".pdf");
        try (OutputStream os = new FileOutputStream(out)) {
            doc.writeTo(os);
        } finally {
            doc.close();
        }
        return out;
    }

    private void newPage() {
        if (page != null && pageNo > 0) {
            footer();
            doc.finishPage(page);
        }
        pageNo++;
        page = doc.startPage(new PdfDocument.PageInfo.Builder(W, H, pageNo).create());
        c = page.getCanvas();
        c.drawColor(Color.WHITE);
    }

    private void footer() {
        Paint p = paint(regular, 9, MUTED);
        p.setTextAlign(Paint.Align.CENTER);
        c.drawText("Thank you for your business", W / 2f, H - 28, p);
    }

    private float tableHeader(float y) {
        Paint fill = new Paint();
        fill.setColor(FILL);
        c.drawRoundRect(M, y, W - M, y + 26, 6, 6, fill);
        Paint h = paint(bold, 9.5f, MUTED);
        Paint hr = paint(bold, 9.5f, MUTED);
        hr.setTextAlign(Paint.Align.RIGHT);
        c.drawText("DESCRIPTION", M + 10, y + 17, h);
        c.drawText("QTY", 380, y + 17, hr);
        c.drawText("PRICE", 470, y + 17, hr);
        c.drawText("AMOUNT", W - M - 10, y + 17, hr);
        return y + 28;
    }

    private float totalRow(String label, String value, float lx, float y, boolean strong) {
        Paint l = paint(strong ? bold : regular, strong ? 13 : 10.5f, strong ? INK : MUTED);
        Paint v = paint(strong ? black : semibold, strong ? 14 : 10.5f, strong ? ACCENT : INK);
        v.setTextAlign(Paint.Align.RIGHT);
        c.drawText(label, lx, y, l);
        c.drawText(value, W - M - 10, y, v);
        return y + (strong ? 22 : 18);
    }

    private static List<String> wrap(String text, Paint p, float width) {
        List<String> lines = new ArrayList<>();
        String rest = text;
        while (!rest.isEmpty()) {
            int n = p.breakText(rest, true, width, null);
            if (n <= 0) break;
            if (n < rest.length()) {
                int space = rest.lastIndexOf(' ', n);
                if (space > 0) n = space;
            }
            lines.add(rest.substring(0, n).trim());
            rest = rest.substring(n).trim();
        }
        return lines;
    }
}
