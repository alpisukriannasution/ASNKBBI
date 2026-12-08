package com.asnproject.asnkbbi.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class WordTest {
    private static final String BODY = "1. arti\uE005\uE002+ Contoh\uE003";
    private static final String MORE = "\uE000Contoh\uE001\n• satu";

    @Test
    public void collapsed_showsSummaryAndHintSeparatedByGap() {
        Word w = new Word("kata", BODY, MORE);
        assertEquals("1. arti\n\uE004\uE002+ Contoh\uE003", w.getText());
    }

    @Test
    public void expanded_replacesHintWithDetails() {
        Word w = new Word("kata", BODY, MORE);
        w.toggleExpanded();
        assertTrue(w.isExpanded());
        assertEquals("1. arti\n\uE004" + MORE, w.getText());
        w.toggleExpanded();
        assertTrue(!w.isExpanded());
    }

    @Test
    public void withoutMore_neverExpands() {
        Word w = new Word("kata", "1. arti", null);
        w.toggleExpanded();
        assertEquals("1. arti", w.getText());
        assertTrue(!w.hasMore());
    }
}
