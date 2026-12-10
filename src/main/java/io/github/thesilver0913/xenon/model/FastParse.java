package io.github.thesilver0913.xenon.model;

/**
 * D1：モデルファイル（MQO・OBJ）のテキスト解析で、正規表現と Float.parseFloat の代わりに使う処理。
 * どれも元の処理と結果が1ビットも違わないことを条件にし、自信が持てない入力は元の処理に任せる（null や NaN で知らせる）。
 */
public final class FastParse {

    private FastParse() {}

    // ---- 空白の置き換え（Pattern "\\s+" の replaceAll(" ")）----

    /** 正規表現の \s（UNICODE_CHARACTER_CLASS なし）と同じ6文字 */
    private static boolean isRegexSpace(char c) {
        return c == ' ' || c == '\t' || c == '\n' || c == 0x0B || c == '\f' || c == '\r';
    }

    /** line.replaceAll("\\s+", " ") と同じ結果を返す。置き換えるものがなければ line そのものを返す */
    public static String collapseWhitespace(String line) {
        int n = line.length();
        int i = 0;
        // 置き換えが要る最初の位置（' '以外の空白、または2つ以上続く空白）を探す
        for (; i < n; i++) {
            char c = line.charAt(i);
            if (isRegexSpace(c) && (c != ' ' || (i + 1 < n && isRegexSpace(line.charAt(i + 1))))) break;
        }
        if (i == n) return line;
        StringBuilder sb = new StringBuilder(n);
        sb.append(line, 0, i);
        while (i < n) {
            char c = line.charAt(i);
            if (isRegexSpace(c)) {
                sb.append(' ');
                do i++; while (i < n && isRegexSpace(line.charAt(i)));
            } else {
                sb.append(c);
                i++;
            }
        }
        return sb.toString();
    }

    // ---- 区切りの中身の取り出し（Pattern "<open>(.+?)<close>" の find() と group(1)）----

    /** 正規表現の . に当たらない文字（DOTALL なし、UNIX_LINES なし） */
    private static boolean isLineTerminator(char c) {
        return c == '\n' || c == '\r' || c == 0x85 || c == 0x2028 || c == 0x2029;
    }

    /**
     * Pattern.compile(quote(open) + "(.+?)" + quote(close)).matcher(line) の find() と group(1) と同じ結果を返す。
     * 見つからなければ null（元の処理では group(1) が IllegalStateException を出す）。
     */
    public static String findDelimited(String line, String open, char close) {
        int from = 0;
        while (true) {
            int i = line.indexOf(open, from);
            if (i < 0) return null;
            int start = i + open.length();
            // .+? は少なくとも1文字（行の終わりの文字以外）を取る。その1文字は閉じの文字でもよい
            if (start < line.length() && !isLineTerminator(line.charAt(start))) {
                for (int k = start + 1; k < line.length(); k++) {
                    char c = line.charAt(k);
                    if (c == close) return line.substring(start, k);
                    if (isLineTerminator(c)) break;
                }
            }
            from = i + 1;
        }
    }

    // ---- 数値の読み取り（Float.parseFloat）----

    /** 10の0〜10乗。どれもfloatで正確に表せる（5^10 < 2^24） */
    private static final float[] POW10 = { 1e0f, 1e1f, 1e2f, 1e3f, 1e4f, 1e5f, 1e6f, 1e7f, 1e8f, 1e9f, 1e10f };

    /**
     * Float.parseFloat(s) と同じ値を返す。速く読める形でなければ NaN を返すので、呼び出し側は元の処理を使う。
     * <p>
     * 速く読める形は「符号、数字、小数点、数字」だけで、仮数（小数点を除いた数字の並び）が2^24未満、
     * 小数点以下が10桁以下のもの。このとき仮数も10の累乗もfloatで正確に表せるので、floatの割り算1回
     * （IEEE 754で正しく丸められる）の結果は、元の10進数を正しく丸めた値（Float.parseFloatの値）と等しい。
     * Clingerの「速い道」（1990）をfloatに当てはめたもの。
     */
    public static float parseFloatOrNaN(String s) {
        int n = s.length();
        int i = 0;
        if (n == 0) return Float.NaN;
        boolean negative = false;
        char c = s.charAt(0);
        if (c == '-' || c == '+') {
            negative = c == '-';
            i = 1;
        }
        int mantissa = 0;
        int digits = 0;
        int fraction = -1; // 小数点以下の桁数。-1は小数点なし
        for (; i < n; i++) {
            c = s.charAt(i);
            if (c >= '0' && c <= '9') {
                mantissa = mantissa * 10 + (c - '0');
                if (mantissa >= (1 << 24)) return Float.NaN;
                digits++;
                if (fraction >= 0) fraction++;
            } else if (c == '.' && fraction < 0) {
                fraction = 0;
            } else {
                return Float.NaN;
            }
        }
        if (digits == 0) return Float.NaN;
        if (fraction < 0) fraction = 0;
        if (fraction >= POW10.length) return Float.NaN;
        float value = fraction == 0 ? (float) mantissa : (float) mantissa / POW10[fraction];
        return negative ? -value : value;
    }

    /** Float.parseFloat(s) と同じ。速く読めないときは Float.parseFloat に任せる（例外もそのまま出る） */
    public static float parseFloat(String s) {
        float f = parseFloatOrNaN(s);
        return f == f ? f : Float.parseFloat(s);
    }
}
