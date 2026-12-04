package com.smartreader.app.reader;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

import com.smartreader.app.settings.ThemeMode;

/** Muestra una pagina de PDF centrada, con desplazamiento cuando esta ampliada y filtro de color por modo. */
public class PdfPageView extends View {
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private Bitmap bitmap;
    private float panX;
    private float panY;

    public PdfPageView(Context context) {
        super(context);
    }

    public PdfPageView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public void setBitmap(Bitmap bmp) {
        Bitmap old = bitmap;
        bitmap = bmp;
        panX = 0;
        panY = 0;
        if (old != null && old != bmp) {
            old.recycle();
        }
        invalidate();
    }

    /** Claro: sin filtro. Oscuro: invierte colores. Sepia: tinte calido. */
    public void setMode(ThemeMode mode) {
        ColorMatrix m = new ColorMatrix();
        switch (mode) {
            case DARK:
                m.set(new float[]{
                        -0.85f, 0, 0, 0, 235,
                        0, -0.85f, 0, 0, 235,
                        0, 0, -0.85f, 0, 235,
                        0, 0, 0, 1, 0});
                break;
            case SEPIA:
                m.set(new float[]{
                        0.93f, 0, 0, 0, 0,
                        0, 0.85f, 0, 0, 0,
                        0, 0, 0.66f, 0, 0,
                        0, 0, 0, 1, 0});
                break;
            default:
                break;
        }
        paint.setColorFilter(mode == ThemeMode.LIGHT ? null : new ColorMatrixColorFilter(m));
        invalidate();
    }

    public boolean isZoomedBeyondView() {
        return bitmap != null && (bitmap.getWidth() > getWidth() + 1 || bitmap.getHeight() > getHeight() + 1);
    }

    public void panBy(float dx, float dy) {
        panX += dx;
        panY += dy;
        clampPan();
        invalidate();
    }

    private void clampPan() {
        if (bitmap == null) {
            return;
        }
        float maxX = Math.max(0, (bitmap.getWidth() - getWidth()) / 2f);
        float maxY = Math.max(0, (bitmap.getHeight() - getHeight()) / 2f);
        panX = Math.max(-maxX, Math.min(maxX, panX));
        panY = Math.max(-maxY, Math.min(maxY, panY));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (bitmap == null || bitmap.isRecycled()) {
            return;
        }
        clampPan();
        float left = (getWidth() - bitmap.getWidth()) / 2f + panX;
        float top = (getHeight() - bitmap.getHeight()) / 2f + panY;
        canvas.drawBitmap(bitmap, left, top, paint);
    }
}
