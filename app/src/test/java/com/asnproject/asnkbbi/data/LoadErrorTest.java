package com.asnproject.asnkbbi.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.IOException;

public class LoadErrorTest {
    @Test
    public void isNoSpace_detectsEnospcInCauseChain() {
        IOException root = new IOException("write failed: ENOSPC (No space left on device)");
        assertTrue(LoadError.isNoSpace(new IOException("Gagal memasang", root)));
    }

    @Test
    public void isNoSpace_falseForOtherErrors() {
        assertFalse(LoadError.isNoSpace(new IOException("Not in GZIP format")));
        assertFalse(LoadError.isNoSpace(new RuntimeException("unable to open database file")));
        assertFalse(LoadError.isNoSpace(null));
    }

    @Test
    public void describe_usesRootCauseAndTruncates() {
        Throwable t = new IOException("luar", new IllegalStateException("dalam"));
        assertEquals("IllegalStateException: dalam", LoadError.describe(t));
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 200; i++) sb.append('x');
        assertTrue(LoadError.describe(new IOException(sb.toString())).length() <= 91);
        assertEquals("tidak diketahui", LoadError.describe(null));
    }
}
