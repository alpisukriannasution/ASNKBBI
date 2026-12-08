package com.asnproject.asnkbbi.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;

public class SearchHelperTest {
    @Test
    public void normalize_lowercaseAndTrim() {
        assertEquals("makan", SearchHelper.normalize("  Makan "));
    }

    @Test
    public void normalize_removesDiacritics() {
        assertEquals("pepet", SearchHelper.normalize("pêpêt"));
        assertEquals("a", SearchHelper.normalize("à"));
        assertEquals("ahmad", SearchHelper.normalize("Aḥmad"));
    }

    @Test
    public void normalize_keepsHyphenAndSingleSpaces() {
        assertEquals("ber-", SearchHelper.normalize("ber-"));
        assertEquals("makan angin", SearchHelper.normalize("makan    angin"));
        assertEquals("kata-kata", SearchHelper.normalize("kata-kata"));
    }

    @Test
    public void normalize_dropsOtherPunctuation() {
        assertEquals("an", SearchHelper.normalize("a.n."));
        assertEquals("maaf", SearchHelper.normalize("\"maaf\""));
        assertEquals("", SearchHelper.normalize("()+*"));
        assertEquals("", SearchHelper.normalize(null));
        assertEquals("", SearchHelper.normalize("   "));
    }

    @Test
    public void normalize_keepsDigits() {
        assertEquals("pd3i", SearchHelper.normalize("PD3I"));
    }

    @Test
    public void upperBound_isAboveEveryWordWithThatPrefix() {
        String ub = SearchHelper.upperBound("mak");
        assertTrue("makan".compareTo(ub) < 0);
        assertTrue("mak".compareTo(ub) < 0);
        assertTrue("mal".compareTo(ub) > 0);
    }

    @Test
    public void fallback_stripsPossessiveAndParticle() {
        List<String> c = SearchHelper.fallbackCandidates("bukunyalah");
        assertEquals(2, c.size());
        assertEquals("bukunya", c.get(0));
        assertEquals("buku", c.get(1));
    }

    @Test
    public void fallback_stripsSingleSuffix() {
        List<String> c = SearchHelper.fallbackCandidates("rumahku");
        assertEquals(1, c.size());
        assertEquals("rumah", c.get(0));
    }

    @Test
    public void fallback_ignoresShortWordsAndPlainWords() {
        assertTrue(SearchHelper.fallbackCandidates("kamu").isEmpty());
        assertTrue(SearchHelper.fallbackCandidates("meja").isEmpty());
    }
}
