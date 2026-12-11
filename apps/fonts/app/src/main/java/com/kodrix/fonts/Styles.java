package com.kodrix.fonts;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Turns plain text into "fonts" using Unicode look-alike letters.
 * These are real characters, so the result pastes into any app.
 */
public final class Styles {

    public interface Style {
        String name();

        String apply(String text);
    }

    private Styles() {
    }

    public static final List<Style> ALL = new ArrayList<>();

    static {
        // Mathematical alphanumeric blocks: (upper A, lower a, digit 0 or -1, exceptions)
        ALL.add(math("Bold", 0x1D400, 0x1D41A, 0x1D7CE, null));
        ALL.add(math("Italic", 0x1D434, 0x1D44E, -1, map("h", 0x210E)));
        ALL.add(math("Bold italic", 0x1D468, 0x1D482, 0x1D7CE, null));
        ALL.add(math("Script", 0x1D49C, 0x1D4B6, -1, map("B", 0x212C, "E", 0x2130, "F", 0x2131, "H", 0x210B,
                "I", 0x2110, "L", 0x2112, "M", 0x2133, "R", 0x211B, "e", 0x212F, "g", 0x210A, "o", 0x2134)));
        ALL.add(math("Bold script", 0x1D4D0, 0x1D4EA, -1, null));
        ALL.add(math("Gothic", 0x1D504, 0x1D51E, -1, map("C", 0x212D, "H", 0x210C, "I", 0x2111, "R", 0x211C, "Z", 0x2128)));
        ALL.add(math("Bold gothic", 0x1D56C, 0x1D586, -1, null));
        ALL.add(math("Double struck", 0x1D538, 0x1D552, 0x1D7D8, map("C", 0x2102, "H", 0x210D, "N", 0x2115,
                "P", 0x2119, "Q", 0x211A, "R", 0x211D, "Z", 0x2124)));
        ALL.add(math("Sans", 0x1D5A0, 0x1D5BA, 0x1D7E2, null));
        ALL.add(math("Sans bold", 0x1D5D4, 0x1D5EE, 0x1D7EC, null));
        ALL.add(math("Sans italic", 0x1D608, 0x1D622, -1, null));
        ALL.add(math("Sans bold italic", 0x1D63C, 0x1D656, -1, null));
        ALL.add(math("Monospace", 0x1D670, 0x1D68A, 0x1D7F6, null));
        ALL.add(circled());
        ALL.add(blocks("Bubbles dark", 0x1F150, true));
        ALL.add(blocks("Squares", 0x1F130, false));
        ALL.add(blocks("Squares dark", 0x1F170, false));
        ALL.add(fullwidth());
        ALL.add(table("Small caps", "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀꜱᴛᴜᴠᴡxʏᴢ", true));
        ALL.add(table("Tiny", "ᵃᵇᶜᵈᵉᶠᵍʰⁱʲᵏˡᵐⁿᵒᵖᑫʳˢᵗᵘᵛʷˣʸᶻ", true));
        ALL.add(upsideDown());
        ALL.add(combining("Strikethrough", '̶'));
        ALL.add(combining("Underline", '̲'));
        ALL.add(combining("Slashed", '̸'));
        ALL.add(spaced());
        ALL.add(wrap("Royal", "꧁ ", " ꧂"));
        ALL.add(wrap("Stars", "★彡 ", " 彡★"));
        ALL.add(wrap("Sparkle", "✧･ﾟ ", " ﾟ･✧"));
        ALL.add(wrap("Brackets", "【", "】"));
        ALL.add(wrap("Corners", "『", "』"));
        ALL.add(wrap("Wave", "≋ ", " ≋"));
        ALL.add(wrap("Hearts", "♡ ", " ♡"));
    }

    // ---------------------------------------------------------------- builders

    private static Map<Character, Integer> map(Object... pairs) {
        Map<Character, Integer> m = new HashMap<>();
        for (int i = 0; i < pairs.length; i += 2) m.put(((String) pairs[i]).charAt(0), (Integer) pairs[i + 1]);
        return m;
    }

    private static Style math(final String name, final int upper, final int lower, final int digit,
                              final Map<Character, Integer> exceptions) {
        return new Style() {
            public String name() {
                return name;
            }

            public String apply(String text) {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < text.length(); i++) {
                    char c = text.charAt(i);
                    if (exceptions != null && exceptions.containsKey(c)) sb.appendCodePoint(exceptions.get(c));
                    else if (c >= 'A' && c <= 'Z') sb.appendCodePoint(upper + (c - 'A'));
                    else if (c >= 'a' && c <= 'z') sb.appendCodePoint(lower + (c - 'a'));
                    else if (digit > 0 && c >= '0' && c <= '9') sb.appendCodePoint(digit + (c - '0'));
                    else sb.append(c);
                }
                return sb.toString();
            }
        };
    }

    private static Style circled() {
        return new Style() {
            public String name() {
                return "Bubbles";
            }

            public String apply(String text) {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < text.length(); i++) {
                    char c = text.charAt(i);
                    if (c >= 'A' && c <= 'Z') sb.appendCodePoint(0x24B6 + (c - 'A'));
                    else if (c >= 'a' && c <= 'z') sb.appendCodePoint(0x24D0 + (c - 'a'));
                    else if (c >= '1' && c <= '9') sb.appendCodePoint(0x2460 + (c - '1'));
                    else if (c == '0') sb.appendCodePoint(0x24EA);
                    else sb.append(c);
                }
                return sb.toString();
            }
        };
    }

    /** Blocks that only have capital letters (lower case is turned into capitals). */
    private static Style blocks(final String name, final int base, final boolean unused) {
        return new Style() {
            public String name() {
                return name;
            }

            public String apply(String text) {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < text.length(); i++) {
                    char c = Character.toUpperCase(text.charAt(i));
                    if (c >= 'A' && c <= 'Z') sb.appendCodePoint(base + (c - 'A'));
                    else sb.append(c);
                }
                return sb.toString();
            }
        };
    }

    private static Style fullwidth() {
        return new Style() {
            public String name() {
                return "Wide";
            }

            public String apply(String text) {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < text.length(); i++) {
                    char c = text.charAt(i);
                    if (c >= '!' && c <= '~') sb.append((char) (c + 0xFEE0));
                    else if (c == ' ') sb.append('　');
                    else sb.append(c);
                }
                return sb.toString();
            }
        };
    }

    /** A 26-letter replacement alphabet (as code points, so it can hold any characters). */
    private static Style table(final String name, final String alphabet, final boolean caseless) {
        final int[] letters = alphabet.codePoints().toArray();
        return new Style() {
            public String name() {
                return name;
            }

            public String apply(String text) {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < text.length(); i++) {
                    char c = text.charAt(i);
                    char l = caseless ? Character.toLowerCase(c) : c;
                    if (l >= 'a' && l <= 'z' && letters.length == 26) sb.appendCodePoint(letters[l - 'a']);
                    else sb.append(c);
                }
                return sb.toString();
            }
        };
    }

    private static Style upsideDown() {
        final String from = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789.,!?'\"()[]{}<>&_";
        final int[] to = ("ɐqɔpǝɟƃɥᴉɾʞlɯuodbɹsʇnʌʍxʎz∀ꓭƆꓷƎℲ⅁HIſꓘ⅂WNOԀΌꓤS⊥∩ΛMX⅄Z0ƖᄅƐㄣϛ9ㄥ86˙'¡¿,„)(][}{><⅋‾")
                .codePoints().toArray();
        return new Style() {
            public String name() {
                return "Upside down";
            }

            public String apply(String text) {
                StringBuilder sb = new StringBuilder();
                for (int i = text.length() - 1; i >= 0; i--) {
                    char c = text.charAt(i);
                    int k = from.indexOf(c);
                    if (k >= 0 && k < to.length) sb.appendCodePoint(to[k]);
                    else sb.append(c);
                }
                return sb.toString();
            }
        };
    }

    private static Style combining(final String name, final char mark) {
        return new Style() {
            public String name() {
                return name;
            }

            public String apply(String text) {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < text.length(); i++) {
                    char c = text.charAt(i);
                    sb.append(c);
                    if (c != ' ' && c != '\n') sb.append(mark);
                }
                return sb.toString();
            }
        };
    }

    private static Style spaced() {
        return new Style() {
            public String name() {
                return "Spaced";
            }

            public String apply(String text) {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < text.length(); i++) {
                    if (i > 0) sb.append(' ');
                    sb.append(text.charAt(i));
                }
                return sb.toString();
            }
        };
    }

    private static Style wrap(final String name, final String left, final String right) {
        return new Style() {
            public String name() {
                return name;
            }

            public String apply(String text) {
                return text.isEmpty() ? "" : left + text + right;
            }
        };
    }
}
