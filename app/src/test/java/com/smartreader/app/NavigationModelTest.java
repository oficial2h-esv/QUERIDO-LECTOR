package com.smartreader.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.smartreader.app.settings.AppLanguage;
import com.smartreader.app.settings.ThemeMode;
import com.smartreader.app.ui.Screen;

import org.junit.Test;

public class NavigationModelTest {
    @Test
    public void specDefinesThirtyScreens() {
        assertEquals(30, Screen.values().length);
    }

    @Test
    public void phasesAreWithinPlan() {
        for (Screen s : Screen.values()) {
            assertTrue(s.name(), s.phase >= 1 && s.phase <= 10);
        }
    }

    @Test
    public void unknownSettingsKeysFallBackToDefaults() {
        assertEquals(ThemeMode.DARK, ThemeMode.fromKey("???"));
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromKey(null));
    }
}
