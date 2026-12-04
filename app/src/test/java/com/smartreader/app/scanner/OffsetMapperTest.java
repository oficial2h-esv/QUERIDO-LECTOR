package com.smartreader.app.scanner;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class OffsetMapperTest {
    @Test
    public void keepsPositionWhenOnlyWhitespaceChanges() {
        String old = "Hola mundo cruel que sigue aqui";
        String nu = "Hola mundo\ncruel   que sigue\n\naqui";
        assertEquals(nu.indexOf("sigue"), OffsetMapper.map(old, nu, old.indexOf("sigue")));
    }

    @Test
    public void emptyTextsGiveZero() {
        assertEquals(0, OffsetMapper.map("", "abc", 0));
        assertEquals(0, OffsetMapper.map("abc", "", 2));
    }

    @Test
    public void clampsOffsetsPastTheEnd() {
        assertEquals(2, OffsetMapper.map("abc", "abc", 99));
    }
}
