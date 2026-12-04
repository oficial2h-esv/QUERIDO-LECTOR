package com.smartreader.app.reader;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.Spannable;
import android.text.SpannableString;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.text.style.ReplacementSpan;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

/**
 * Dibuja una pagina de un capitulo. El capitulo se maqueta una sola vez con StaticLayout y las
 * paginas son grupos de lineas que caben en la altura disponible; asi la maquetacion y la
 * paginacion siempre coinciden. Las posiciones se expresan en caracteres del capitulo, por lo que
 * sobreviven a cambios de tamano de letra.
 */
public class PageView extends View {
    private final TextPaint paint = new TextPaint(TextPaint.ANTI_ALIAS_FLAG);
    private SpannableString text = new SpannableString("");
    private Layout layout;
    private int[] pageFirstLine = new int[]{0};
    private int[] pageLastLine = new int[]{0};
    private int page;
    private float spacingMult = 1.4f;
    private int layoutWidth = -1;
    private int layoutHeight = -1;
    private boolean layoutDirty = true;
    private Object highlightSpan;
    private int highlightColor = 0xFFFFE082;
    private int textColor = 0xFF000000;

    // ---- modo Focus ----
    private boolean focusEnabled;
    private int focusOffset = -1;
    private int dimColor = 0x66000000;
    private final Paint bandPaint = new Paint();
    private boolean boldText;
    private int wordSpacingPercent;
    private static final int MAX_SPACED_CHARS = 400000;

    // ---- narracion: oracion activa, palabras ya leidas y palabra actual ----
    private boolean narrating;
    private int narrDim = 0x66000000;
    private int narrMid = 0xAA000000;
    private int narrGold = 0xFFFFB300;
    private int narrSentStart = -1;
    private int narrSentEnd = -1;
    private int narrWordStart = -1;
    private int narrWordEnd = -1;
    private Object[] narrationSpans = new Object[0];

    /** Espacio ensanchado: mantiene los desplazamientos de caracteres (no cambia el texto). */
    private static final class WideSpace extends ReplacementSpan {
        private final float extra;

        WideSpace(float extra) {
            this.extra = extra;
        }

        @Override
        public int getSize(Paint p, CharSequence t, int start, int end, Paint.FontMetricsInt fm) {
            return Math.round(p.measureText(" ") * (1f + extra));
        }

        @Override
        public void draw(Canvas c, CharSequence t, int start, int end, float x, int top, int y, int bottom,
                         Paint p) {
            // los espacios no se dibujan
        }
    }

    public PageView(Context context) {
        super(context);
        init();
    }

    public PageView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        paint.setTypeface(Typeface.SERIF);
        paint.setTextSize(48f);
    }

    /** Cambia texto, tamano o interlineado; hay que llamar a {@link #rebuild()} despues. */
    public void setStyle(float textSizePx, float lineSpacingMult, int textColor, int highlight) {
        if (paint.getTextSize() != textSizePx || spacingMult != lineSpacingMult) {
            layoutDirty = true;
        }
        paint.setTextSize(textSizePx);
        paint.setColor(textColor);
        this.textColor = textColor;
        spacingMult = lineSpacingMult;
        highlightColor = highlight;
        invalidate();
    }

    /** Configura el modo Focus; los cambios de negrita o espaciado exigen {@link #rebuild()}. */
    public void setFocusStyle(boolean enabled, boolean bold, int wordSpacing, int dim, int band) {
        boolean wordsChanged = bold != boldText || wordSpacing != wordSpacingPercent;
        focusEnabled = enabled;
        boldText = bold;
        wordSpacingPercent = wordSpacing;
        paint.setFakeBoldText(bold);
        dimColor = dim;
        bandPaint.setColor(band);
        if (wordsChanged) {
            layoutDirty = true;
        }
        if (!enabled) {
            focusOffset = -1;
        }
        invalidate();
    }

    /** Todo el texto en cursiva (inclinacion del tipo de letra, funciona con cualquier fuente). */
    public void setAllItalic(boolean on) {
        float skew = on ? -0.25f : 0f;
        if (paint.getTextSkewX() != skew) {
            paint.setTextSkewX(skew);
            layoutDirty = true;
        }
    }

    public boolean isFocusEnabled() {
        return focusEnabled;
    }

    public int getFocusOffset() {
        return focusOffset;
    }

    public void setFocusOffset(int offset) {
        focusOffset = Math.max(0, Math.min(offset, Math.max(0, text.length() - 1)));
        invalidate();
    }

    /** Pone el foco en la primera linea con texto de la pagina actual. */
    public void focusFirstOnPage() {
        if (layout == null || getPageCount() == 0) {
            return;
        }
        int line = pageFirstLine[page];
        while (line < pageLastLine[page] && isBlank(line)) {
            line++;
        }
        focusOffset = layout.getLineStart(line);
        invalidate();
    }

    public void focusLastOnPage() {
        if (layout == null || getPageCount() == 0) {
            return;
        }
        int line = pageLastLine[page];
        while (line > pageFirstLine[page] && isBlank(line)) {
            line--;
        }
        focusOffset = layout.getLineStart(line);
        invalidate();
    }

    /** Mueve el foco una linea con texto. @return false si se llego al inicio o final del capitulo. */
    public boolean moveFocus(int dir) {
        if (layout == null || getPageCount() == 0) {
            return false;
        }
        if (focusOffset < 0) {
            focusFirstOnPage();
        }
        int n = layout.getLineCount();
        int line = layout.getLineForOffset(Math.min(focusOffset, text.length()));
        do {
            line += dir;
        } while (line >= 0 && line < n && isBlank(line));
        if (line < 0 || line >= n) {
            return false;
        }
        focusOffset = layout.getLineStart(line);
        for (int p = 0; p < getPageCount(); p++) {
            if (line >= pageFirstLine[p] && line <= pageLastLine[p]) {
                page = p;
                break;
            }
        }
        invalidate();
        return true;
    }

    /** Selecciona la linea tocada (y en coordenadas de la vista). */
    public void focusAtY(float y) {
        if (layout == null || getPageCount() == 0) {
            return;
        }
        int top = layout.getLineTop(pageFirstLine[page]);
        int line = layout.getLineForVertical((int) (y - getPaddingTop() - headerOffset() + top));
        line = Math.max(pageFirstLine[page], Math.min(line, pageLastLine[page]));
        while (line < pageLastLine[page] && isBlank(line)) {
            line++;
        }
        focusOffset = layout.getLineStart(line);
        invalidate();
    }

    /** Palabras de la linea con foco (para calcular el tiempo del avance automatico). */
    public int focusLineWords() {
        if (layout == null || focusOffset < 0) {
            return 1;
        }
        int line = layout.getLineForOffset(Math.min(focusOffset, text.length()));
        String t = text.subSequence(layout.getLineStart(line), layout.getLineEnd(line)).toString().trim();
        return t.length() == 0 ? 1 : t.split("\\s+").length;
    }

    public void setChapterText(String chapterText) {
        setChapterText(chapterText, "");
    }

    /** Texto del capitulo con sus estilos (negrita, cursiva, titulos) conservados de la extraccion. */
    public void setChapterText(String chapterText, String styles) {
        text = new SpannableString(chapterText);
        for (int[] sp : StyleSpans.parse(styles, chapterText.length())) {
            if ((sp[2] & StyleSpans.TITLE) != 0) {
                text.setSpan(new StyleSpan(Typeface.BOLD), sp[0], sp[1], Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                text.setSpan(new RelativeSizeSpan(1.2f), sp[0], sp[1], Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                continue;
            }
            int style = (sp[2] & StyleSpans.BOLD) != 0 ? ((sp[2] & StyleSpans.ITALIC) != 0 ? Typeface.BOLD_ITALIC
                    : Typeface.BOLD) : Typeface.ITALIC;
            text.setSpan(new StyleSpan(style), sp[0], sp[1], Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        highlightSpan = null;
        focusSpans = new Object[0];
        focusOffset = -1;
        narrating = false;
        layoutDirty = true;
    }

    private Object[] focusSpans = new Object[0];

    // fotos de la pagina del PDF: se dibujan sobre el texto en la primera pagina del capitulo
    private android.graphics.Bitmap header;
    private int headerH;
    private android.graphics.Bitmap footer;
    private int footerH;
    private boolean headerFull;

    /** Foto(s) de la pagina original; null la quita. Hay que llamar a {@link #rebuild()} despues. */
    public void setHeader(android.graphics.Bitmap bmp) {
        setFigures(bmp, null, false);
    }

    /** Fotos del capitulo: arriba (primera pagina), abajo (ultima pagina) o foto a pantalla casi completa. */
    public void setFigures(android.graphics.Bitmap top, android.graphics.Bitmap bottom, boolean full) {
        header = top;
        footer = bottom;
        headerFull = full;
        layoutHeight = -1;
    }

    public boolean hasHeader() {
        return header != null;
    }

    private int headerOffset() {
        return page == 0 && header != null ? headerH : 0;
    }

    /** Karaoke de la linea con foco: letras hasta {@code upTo} en dorado y el resto atenuado; -1 lo quita. */
    public void setFocusProgress(int upTo) {
        for (Object o : focusSpans) {
            text.removeSpan(o);
        }
        focusSpans = new Object[0];
        if (upTo >= 0 && focusEnabled && focusOffset >= 0 && layout != null && !narrating) {
            int line = layout.getLineForOffset(Math.min(focusOffset, text.length()));
            int start = layout.getLineStart(line);
            int end = Math.min(text.length(), layout.getLineEnd(line));
            if (end > start) {
                ForegroundColorSpan unread = new ForegroundColorSpan(narrMid);
                text.setSpan(unread, start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                int to = Math.max(start, Math.min(end, upTo));
                if (to > start) {
                    ForegroundColorSpan read = new ForegroundColorSpan(narrGold);
                    text.setSpan(read, start, to, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                    focusSpans = new Object[]{unread, read};
                } else {
                    focusSpans = new Object[]{unread};
                }
            }
        }
        invalidate();
    }

    public int focusLineStart() {
        if (layout == null || focusOffset < 0) {
            return -1;
        }
        return layout.getLineStart(layout.getLineForOffset(Math.min(focusOffset, text.length())));
    }

    public int focusLineEnd() {
        if (layout == null || focusOffset < 0) {
            return -1;
        }
        return layout.getLineEnd(layout.getLineForOffset(Math.min(focusOffset, text.length())));
    }

    /** Colores de la narracion: resto del texto atenuado, letras pendientes y letras ya narradas (dorado). */
    public void setNarrationStyle(int dim, int mid, int gold) {
        narrDim = dim;
        narrMid = mid;
        narrGold = gold;
        applyNarration();
    }

    /**
     * Karaoke: la oracion activa queda atenuada y sus letras hasta {@code wordEnd} (ya narradas) en dorado.
     * sentenceStart &lt; 0 apaga el efecto. wordEnd &lt;= sentenceStart = aun no se dijo ninguna letra.
     */
    public void setNarration(int sentenceStart, int sentenceEnd, int wordStart, int wordEnd) {
        narrSentStart = sentenceStart;
        narrSentEnd = sentenceEnd;
        narrWordStart = wordStart;
        narrWordEnd = wordEnd;
        applyNarration();
    }

    public boolean isNarrating() {
        return narrating;
    }

    private void applyNarration() {
        for (Object o : narrationSpans) {
            text.removeSpan(o);
        }
        narrationSpans = new Object[0];
        int len = text.length();
        narrating = narrSentStart >= 0 && narrSentEnd > narrSentStart && narrSentEnd <= len;
        if (narrating) {
            focusOffset = -1;
            ForegroundColorSpan unread = new ForegroundColorSpan(narrMid);
            ForegroundColorSpan read = new ForegroundColorSpan(narrGold);
            text.setSpan(unread, narrSentStart, narrSentEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            if (narrWordEnd > narrSentStart && narrWordEnd <= narrSentEnd) {
                text.setSpan(read, narrSentStart, narrWordEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            narrationSpans = new Object[]{unread, read};
        }
        invalidate();
    }

    /** Desplazamiento del caracter bajo un toque en la pagina visible; -1 si no hay texto ahi. */
    public int offsetAt(float x, float y) {
        if (layout == null || getPageCount() == 0) {
            return -1;
        }
        int top = layout.getLineTop(pageFirstLine[page]);
        int line = layout.getLineForVertical((int) (y - getPaddingTop() - headerOffset() + top));
        line = Math.max(pageFirstLine[page], Math.min(line, pageLastLine[page]));
        int off = layout.getOffsetForHorizontal(line, x - getPaddingLeft());
        return Math.max(0, Math.min(off, text.length() - 1));
    }

    /** Vuelve a maquetar y paginar si hace falta. @return false si la vista aun no tiene tamano. */
    public boolean rebuild() {
        int w = getWidth() - getPaddingLeft() - getPaddingRight();
        int h = getHeight() - getPaddingTop() - getPaddingBottom();
        if (w <= 0 || h <= 0) {
            return false;
        }
        if (layoutDirty || w != layoutWidth) {
            for (WideSpace old : text.getSpans(0, text.length(), WideSpace.class)) {
                text.removeSpan(old);
            }
            if (wordSpacingPercent > 0 && text.length() <= MAX_SPACED_CHARS) {
                float extra = wordSpacingPercent / 100f;
                for (int i = 0; i < text.length(); i++) {
                    if (text.charAt(i) == ' ' && i > 0 && text.charAt(i - 1) != ' ' && text.charAt(i - 1) != '\n') {
                        text.setSpan(new WideSpace(extra), i, i + 1, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                    }
                }
            }
            layout = new StaticLayout(text, paint, w, Layout.Alignment.ALIGN_NORMAL, spacingMult, 0f, true);
            layoutWidth = w;
            layoutDirty = false;
            layoutHeight = -1;
        }
        if (h != layoutHeight) {
            paginate(h);
            layoutHeight = h;
        }
        page = Math.min(page, getPageCount() - 1);
        invalidate();
        return true;
    }

    private void paginate(int height) {
        int lines = layout.getLineCount();
        int[] first = new int[lines];
        int[] last = new int[lines];
        int count = 0;
        int start = 0;
        headerH = header == null ? 0 : headerFull ? height * 82 / 100 : Math.min(header.getHeight(), height * 3 / 4);
        footerH = footer == null ? 0 : Math.min(footer.getHeight(), height / 2) + 10;
        while (start < lines) {
            int limit = count == 0 ? height - headerH : height;
            // las lineas en blanco iniciales de una pagina no aportan nada
            while (start < lines - 1 && count > 0 && isBlank(start)) {
                start++;
            }
            int top = layout.getLineTop(start);
            int end = start;
            while (end + 1 < lines && layout.getLineBottom(end + 1) - top <= limit) {
                end++;
            }
            if (footerH > 0 && end == lines - 1 && layout.getLineBottom(end) - top > limit - footerH) {
                end = start;
                while (end + 1 < lines && layout.getLineBottom(end + 1) - top <= limit - footerH) {
                    end++;
                }
            }
            first[count] = start;
            last[count] = end;
            count++;
            start = end + 1;
        }
        pageFirstLine = new int[count];
        pageLastLine = new int[count];
        System.arraycopy(first, 0, pageFirstLine, 0, count);
        System.arraycopy(last, 0, pageLastLine, 0, count);
    }

    private boolean isBlank(int line) {
        int s = layout.getLineStart(line);
        int e = layout.getLineEnd(line);
        for (int i = s; i < e; i++) {
            if (!Character.isWhitespace(text.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    public int getPageCount() {
        return pageFirstLine.length;
    }

    public int getPage() {
        return page;
    }

    public void setPage(int p) {
        page = Math.max(0, Math.min(p, getPageCount() - 1));
        invalidate();
    }

    public int pageStartOffset(int p) {
        return layout == null ? 0 : layout.getLineStart(pageFirstLine[p]);
    }

    public int pageEndOffset(int p) {
        return layout == null ? 0 : layout.getLineEnd(pageLastLine[p]);
    }

    public CharSequence pageText(int p) {
        return text.subSequence(pageStartOffset(p), pageEndOffset(p));
    }

    /** Pagina que contiene el desplazamiento; fuera de rango se acota al inicio o al final. */
    public int pageForOffset(int offset) {
        for (int p = 0; p < getPageCount(); p++) {
            if (offset < pageEndOffset(p)) {
                return p;
            }
        }
        return getPageCount() - 1;
    }

    /** Resalta [start, end) (por ejemplo un resultado de busqueda); start < 0 lo quita. */
    public void setHighlight(int start, int end) {
        if (highlightSpan != null) {
            text.removeSpan(highlightSpan);
            highlightSpan = null;
        }
        if (start >= 0 && end > start && end <= text.length()) {
            highlightSpan = new BackgroundColorSpan(highlightColor);
            text.setSpan(highlightSpan, start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (layout == null || getPageCount() == 0) {
            return;
        }
        int top = layout.getLineTop(pageFirstLine[page]);
        int bottom = layout.getLineBottom(pageLastLine[page]);
        canvas.save();
        if (page == 0 && header != null) {
            int availW = getWidth() - getPaddingLeft() - getPaddingRight();
            float k = Math.min((float) availW / header.getWidth(), (float) headerH / header.getHeight());
            if (!headerFull) {
                k = Math.min(k, 1f);
            }
            int hw = Math.round(header.getWidth() * k);
            int hh = Math.round(header.getHeight() * k);
            int x = getPaddingLeft() + (availW - hw) / 2;
            int y = getPaddingTop() + (headerFull ? (headerH - hh) / 2 : 0);
            canvas.drawBitmap(header, null, new android.graphics.Rect(x, y, x + hw, y + hh), null);
        }
        if (footer != null && page == getPageCount() - 1) {
            int availW = getWidth() - getPaddingLeft() - getPaddingRight();
            float k = Math.min(1f, Math.min((float) availW / footer.getWidth(), (float) (footerH - 10) / footer.getHeight()));
            int fw = Math.round(footer.getWidth() * k);
            int fh = Math.round(footer.getHeight() * k);
            int textBottom = getPaddingTop() + headerOffset() + (bottom - top) + 10;
            int x = getPaddingLeft() + (availW - fw) / 2;
            canvas.drawBitmap(footer, null, new android.graphics.Rect(x, textBottom, x + fw, textBottom + fh), null);
        }
        canvas.translate(getPaddingLeft(), getPaddingTop() - top + headerOffset());
        if (narrating) {
            paint.setColor(narrDim);
            canvas.clipRect(0, top, layoutWidth, bottom);
            layout.draw(canvas);
            paint.setColor(textColor);
            canvas.restore();
            return;
        }
        if (focusEnabled && focusOffset >= 0) {
            int fl = layout.getLineForOffset(Math.min(focusOffset, text.length()));
            if (fl >= pageFirstLine[page] && fl <= pageLastLine[page]) {
                drawFocused(canvas, top, bottom, layout.getLineTop(fl), layout.getLineBottom(fl));
                canvas.restore();
                return;
            }
        }
        canvas.clipRect(0, top, layoutWidth, bottom);
        layout.draw(canvas);
        canvas.restore();
    }

    /** Atenua todo salvo la linea con foco, que se dibuja con su color pleno sobre una banda. */
    private void drawFocused(Canvas canvas, int top, int bottom, int lineTop, int lineBottom) {
        paint.setColor(dimColor);
        if (lineTop > top) {
            canvas.save();
            canvas.clipRect(0, top, layoutWidth, lineTop);
            layout.draw(canvas);
            canvas.restore();
        }
        if (lineBottom < bottom) {
            canvas.save();
            canvas.clipRect(0, lineBottom, layoutWidth, bottom);
            layout.draw(canvas);
            canvas.restore();
        }
        canvas.drawRect(0, lineTop, layoutWidth, lineBottom, bandPaint);
        paint.setColor(textColor);
        canvas.save();
        canvas.clipRect(0, lineTop, layoutWidth, lineBottom);
        layout.draw(canvas);
        canvas.restore();
    }
}
