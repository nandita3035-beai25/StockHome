package com.mall.web;

import java.util.List;

/**
 * Small helpers for writing JSON text by hand with a StringBuilder.
 * (No external JSON library is used, so every response is plain Java.)
 */
public class Json {

    /** Wraps text in double quotes and escapes the characters JSON does not allow. */
    public static String str(String value) {
        if (value == null) {
            return "null";
        }
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"':
                    sb.append("\\\"");
                    break;
                case '\\':
                    sb.append("\\\\");
                    break;
                case '\n':
                    sb.append("\\n");
                    break;
                case '\r':
                    sb.append("\\r");
                    break;
                case '\t':
                    sb.append("\\t");
                    break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        return sb.append('"').toString();
    }

    /** Formats a decimal with up to 4 places, e.g. 22.857142 -> 22.8571. */
    public static String num(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return "0";
        }
        return String.valueOf(Math.round(value * 10000.0) / 10000.0);
    }

    /** Turns a list of whole numbers into a JSON array, e.g. [12,14,13]. */
    public static String intArray(List<Integer> values) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(values.get(i));
        }
        return sb.append(']').toString();
    }

    /** {"error": "..."} body for failed requests. */
    public static String error(String message) {
        return "{\"error\":" + str(message) + "}";
    }
}
