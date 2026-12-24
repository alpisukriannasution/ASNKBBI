package com.asnproject.asnkbbi.util;

import android.content.Context;
import android.content.res.Resources;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextPaint;

import com.asnproject.asnkbbi.R;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ResultFormatter {
    private static final char BOLD_START = '\uE000';
    private static final char BOLD_END = '\uE001';
    private static final char ITALIC_START = '\uE002';
    private static final char ITALIC_END = '\uE003';
    private static final char SECTION = '\uE004';

    private static final String BULLET = "•";
    private static final Pattern NUMBER_LABEL = Pattern.compile("^(\\d+)\\. ");

    private ResultFormatter() {}

    public static CharSequence format(Context context, String text) {
        if (text == null) return "";

        SpannableStringBuilder out = new SpannableStringBuilder();
        Set<Integer> sectionStarts = new HashSet<>();
        Set<Integer> headingStarts = new HashSet<>();
        int boldFrom = -1;
        int italicFrom = -1;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == BOLD_START) {
                boldFrom = out.length();
            } else if (c == BOLD_END) {
                if (boldFrom >= 0 && out.length() > boldFrom) {
                    boolean atParagraphStart = boldFrom == 0 || out.charAt(boldFrom - 1) == '\n';
                    out.setSpan(atParagraphStart
                                    ? CustomTypefaceSpan.heading(Fonts.semibold(context))
                                    : CustomTypefaceSpan.of(Fonts.semibold(context)),
                            boldFrom, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    headingStarts.add(boldFrom);
                }
                boldFrom = -1;
            } else if (c == ITALIC_START) {
                italicFrom = out.length();
            } else if (c == ITALIC_END) {
                if (italicFrom >= 0 && out.length() > italicFrom) {
                    out.setSpan(CustomTypefaceSpan.italic(Fonts.regular(context)),
                            italicFrom, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
                italicFrom = -1;
            } else if (c == SECTION) {
                sectionStarts.add(out.length());
            } else {
                out.append(c);
            }
        }

        styleParagraphs(context, out, sectionStarts, headingStarts);
        return out;
    }

    private static final class Para {
        int start;
        int end;
        String label;
        int labelLen;
        boolean sectionStart;
        boolean heading;
    }

    private static void styleParagraphs(Context context, SpannableStringBuilder out,
                                       Set<Integer> sectionStarts, Set<Integer> headingStarts) {
        String s = out.toString();
        Resources res = context.getResources();
        int sectionTop = res.getDimensionPixelSize(R.dimen.section_top_padding);
        int headingBottom = res.getDimensionPixelSize(R.dimen.heading_bottom_padding);
        int labelGap = res.getDimensionPixelSize(R.dimen.list_label_gap);

        List<Para> paras = new ArrayList<>();
        int expected = 1;
        int pos = 0;
        while (pos <= s.length()) {
            int nl = s.indexOf('\n', pos);
            int end = nl < 0 ? s.length() : nl;
            Para p = new Para();
            p.start = pos;
            p.end = end;
            p.sectionStart = sectionStarts.contains(pos);
            p.heading = headingStarts.contains(pos);

            String line = s.substring(pos, end);
            Matcher m = NUMBER_LABEL.matcher(line);
            if (line.startsWith(BULLET + " ")) {
                p.label = BULLET;
                p.labelLen = 2;
            } else if (m.find()) {
                int n = Integer.parseInt(m.group(1));
                if (n == expected || n == 1) {
                    p.label = m.group(1) + ".";
                    p.labelLen = m.end();
                    expected = n + 1;
                } else {
                    expected = 1;
                }
            } else {
                expected = 1;
            }
            paras.add(p);
            if (nl < 0) break;
            pos = nl + 1;
        }

        TextPaint paint = new TextPaint();
        paint.setAntiAlias(true);
        paint.setTypeface(Fonts.regular(context));
        paint.setTextSize(res.getDimension(R.dimen.asn_text_definition));
        float widest = 0f;
        for (Para p : paras) {
            if (p.label != null) widest = Math.max(widest, paint.measureText(p.label));
        }
        int indent = Math.round(widest) + labelGap;

        for (int i = paras.size() - 1; i >= 0; i--) {
            Para p = paras.get(i);
            if (p.label != null) {
                out.delete(p.start, p.start + p.labelLen);
                p.end -= p.labelLen;
                if (p.end > p.start) {
                    out.setSpan(new HangingIndentSpan(p.label, indent),
                            p.start, p.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
            }

            int top = (p.sectionStart && p.start > 0) ? sectionTop : 0;
            int bottom = p.heading ? headingBottom : 0;
            if ((top > 0 || bottom > 0) && p.end > p.start) {
                out.setSpan(new SectionSpacingSpan(top, bottom),
                        p.start, p.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
    }
}
