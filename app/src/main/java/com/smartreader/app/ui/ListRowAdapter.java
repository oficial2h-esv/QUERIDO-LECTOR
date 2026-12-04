package com.smartreader.app.ui;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.smartreader.app.R;

import java.util.ArrayList;
import java.util.List;

/** Adaptador de filas de dos lineas (titulo y detalle) con el estilo de tarjeta de la app. */
final class ListRowAdapter extends BaseAdapter {
    static final class Row {
        final String primary;
        final String secondary;
        final boolean highlighted;

        Row(String primary, String secondary, boolean highlighted) {
            this.primary = primary;
            this.secondary = secondary;
            this.highlighted = highlighted;
        }
    }

    private final BaseActivity activity;
    private List<Row> rows = new ArrayList<Row>();

    ListRowAdapter(BaseActivity activity) {
        this.activity = activity;
    }

    void setRows(List<Row> newRows) {
        rows = newRows;
        notifyDataSetChanged();
    }

    @Override
    public int getCount() {
        return rows.size();
    }

    @Override
    public Object getItem(int position) {
        return rows.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        Context c = activity;
        LinearLayout v;
        TextView primary;
        TextView secondary;
        if (convertView == null) {
            v = new LinearLayout(c);
            v.setOrientation(LinearLayout.VERTICAL);
            v.setPadding(activity.dp(14), activity.dp(12), activity.dp(14), activity.dp(12));
            primary = new TextView(c);
            primary.setId(android.R.id.text1);
            primary.setTextSize(18);
            secondary = new TextView(c);
            secondary.setId(android.R.id.text2);
            secondary.setTextSize(13);
            secondary.setTextColor(activity.themeColor(R.attr.srTextSecondary));
            v.addView(primary);
            v.addView(secondary);
        } else {
            v = (LinearLayout) convertView;
            primary = (TextView) v.findViewById(android.R.id.text1);
            secondary = (TextView) v.findViewById(android.R.id.text2);
        }
        Row r = rows.get(position);
        primary.setText(r.primary);
        primary.setTextColor(r.highlighted ? activity.themeColor(R.attr.srAccent)
                : activity.themeColor(R.attr.srTextPrimary));
        primary.setTypeface(null, r.highlighted ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
        secondary.setText(r.secondary);
        secondary.setVisibility(r.secondary == null || r.secondary.length() == 0 ? View.GONE : View.VISIBLE);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(activity.themeColor(R.attr.srSurface));
        bg.setCornerRadius(activity.dp(10));
        v.setBackgroundDrawable(bg);
        return v;
    }
}
