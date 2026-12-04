package com.smartreader.app.ui;

import com.smartreader.app.R;

/**
 * Las 30 pantallas de la especificacion. {@code implemented} es true solo si la
 * pantalla tiene funcionalidad real; el resto abre {@link ScreenActivity} (marcador).
 */
public enum Screen {
    SPLASH(R.string.screen_splash, 1, true),
    LOGIN(R.string.screen_login, 6, false),
    REGISTER(R.string.screen_register, 6, false),
    PASSWORD_RECOVERY(R.string.screen_password_recovery, 6, false),
    HOME(R.string.screen_home, 1, true),
    PERSONAL_LIBRARY(R.string.screen_personal_library, 2, true),
    PUBLIC_LIBRARY(R.string.screen_public_library, 6, false),
    ADMIN_LIBRARY(R.string.screen_admin_library, 7, false),
    IMPORT_BOOK(R.string.screen_import_book, 2, true),
    SCAN_BOOK(R.string.screen_scan_book, 5, false),
    BOOK_DETAIL(R.string.screen_book_detail, 2, true),
    BOOK_EDITOR(R.string.screen_book_editor, 2, true),
    READER(R.string.screen_reader, 3, false),
    CHAPTER_INDEX(R.string.screen_chapter_index, 3, false),
    FOCUS(R.string.screen_focus, 4, false),
    READ_ME(R.string.screen_read_me, 4, false),
    STUDY(R.string.screen_study, 9, false),
    EXAMS(R.string.screen_exams, 9, false),
    PENDING_EXAMS(R.string.screen_pending_exams, 9, false),
    RESULTS(R.string.screen_results, 9, false),
    HISTORY(R.string.screen_history, 3, false),
    STATISTICS(R.string.screen_statistics, 9, false),
    TRANSLATOR(R.string.screen_translator, 8, false),
    DOWNLOADS(R.string.screen_downloads, 8, false),
    NOTES_BOOKMARKS(R.string.screen_notes_bookmarks, 3, false),
    PROFILE(R.string.screen_profile, 6, false),
    SETTINGS(R.string.screen_settings, 1, true),
    ADMIN_USERS(R.string.screen_admin_users, 7, false),
    ADMIN_CATEGORIES(R.string.screen_admin_categories, 7, false),
    ADMIN_PUBLICATIONS(R.string.screen_admin_publications, 7, false);

    public final int titleRes;
    /** Fase de desarrollo (1-10) en la que se implementa. */
    public final int phase;
    public final boolean implemented;

    Screen(int titleRes, int phase, boolean implemented) {
        this.titleRes = titleRes;
        this.phase = phase;
        this.implemented = implemented;
    }
}
