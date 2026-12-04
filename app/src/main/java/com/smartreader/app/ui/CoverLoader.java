package com.smartreader.app.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.AsyncTask;
import android.widget.ImageView;

import com.smartreader.app.library.CoverGenerator;
import com.smartreader.app.models.Book;
import com.smartreader.app.models.LocalUser;
import com.smartreader.app.repositories.BookRepository;

import java.io.File;

/** Carga la portada de un libro en un ImageView, creandola primero si el libro aun no la tiene. */
final class CoverLoader {
    private CoverLoader() {
    }

    static void load(final Context context, final Book book, final ImageView target) {
        target.setTag(book.id);
        target.setImageBitmap(null);
        new AsyncTask<Void, Void, Bitmap>() {
            @Override
            protected Bitmap doInBackground(Void... params) {
                try {
                    if (book.coverPath == null || !new File(book.coverPath).isFile()) {
                        CoverGenerator.ensureCover(context.getApplicationContext(),
                                new BookRepository(context.getApplicationContext(), LocalUser.ID), book);
                    }
                    return book.coverPath == null ? null : BitmapFactory.decodeFile(book.coverPath);
                } catch (Throwable t) {
                    return null;
                }
            }

            @Override
            protected void onPostExecute(Bitmap bmp) {
                if (bmp != null && book.id.equals(target.getTag())) {
                    target.setImageBitmap(bmp);
                }
            }
        }.execute();
    }
}
