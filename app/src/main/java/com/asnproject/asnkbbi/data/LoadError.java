package com.asnproject.asnkbbi.data;

/**
 * Pembantu murni (tanpa API Android) untuk menafsirkan kegagalan memuat database,
 * agar pesan ke pengguna sesuai penyebab sebenarnya, bukan selalu "ruang penyimpanan".
 */
public final class LoadError {
    private static final int MAX_DETAIL = 90;

    private LoadError() {}

    /** True bila rantai penyebab menunjukkan penyimpanan benar-benar penuh (ENOSPC). */
    public static boolean isNoSpace(Throwable t) {
        for (int depth = 0; t != null && depth < 8; depth++, t = t.getCause()) {
            String m = t.getMessage();
            if (m != null) {
                String lower = m.toLowerCase(java.util.Locale.ROOT);
                if (lower.contains("enospc") || lower.contains("no space left")
                        || lower.contains("disk full") || lower.contains("database or disk is full")) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Ringkasan singkat untuk laporan: nama kelas pengecualian terdalam dan pesannya. */
    public static String describe(Throwable t) {
        if (t == null) return "tidak diketahui";
        Throwable root = t;
        for (int depth = 0; root.getCause() != null && depth < 8; depth++) root = root.getCause();
        String text = root.getClass().getSimpleName();
        String m = root.getMessage();
        if (m != null && m.length() > 0) text += ": " + m.replace('\n', ' ');
        return text.length() > MAX_DETAIL ? text.substring(0, MAX_DETAIL) + "…" : text;
    }
}
