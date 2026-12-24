package com.asnproject.asnkbbi.data;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class SearchHelper {
    private static final char MAX_CHAR = '\uFFFF';

    private static final String[] PARTICLES = {"lah", "kah", "pun"};
    private static final String[] POSSESSIVES = {"nya", "ku", "mu"};

    private SearchHelper() {}

    public static String normalize(String text) {
        if (text == null) return "";
        String t = Normalizer.normalize(text.toLowerCase(Locale.ROOT), Normalizer.Form.NFD);
        StringBuilder sb = new StringBuilder(t.length());
        boolean lastSpace = false;
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (Character.getType(c) == Character.NON_SPACING_MARK) continue;
            if (c == ' ') {
                if (!lastSpace) sb.append(' ');
                lastSpace = true;
            } else if (c == '-' || Character.isLetterOrDigit(c)) {
                sb.append(c);
                lastSpace = false;
            }
        }
        return sb.toString().trim();
    }

    public static String upperBound(String key) {
        return key + MAX_CHAR;
    }

    public static List<String> fallbackCandidates(String key) {
        List<String> out = new ArrayList<String>();
        String cur = key;
        for (String p : PARTICLES) {
            if (cur.length() > p.length() + 2 && cur.endsWith(p)) {
                cur = cur.substring(0, cur.length() - p.length());
                out.add(cur);
                break;
            }
        }
        for (String p : POSSESSIVES) {
            if (cur.length() > p.length() + 2 && cur.endsWith(p)) {
                out.add(cur.substring(0, cur.length() - p.length()));
                break;
            }
        }
        return out;
    }
}
