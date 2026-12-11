package com.kodrix.bio;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;

/** Builds short social bios from what you tell it. Works offline, no AI needed. */
public final class BioMaker {

    public static final String[] VIBES = {"Professional", "Friendly", "Funny", "Minimal", "Creative"};
    public static final String[] PLATFORMS = {"Instagram", "TikTok", "X", "LinkedIn", "Facebook"};
    public static final int[] LIMITS = {150, 80, 160, 220, 101};
    public static final String[] SUGGESTED = {"coding", "coffee", "travel", "music", "books", "fitness",
            "photography", "gaming", "food", "art", "design", "nature", "movies", "football", "cricket"};

    public static class Input {
        public String name = "";
        public String role = "";
        public String location = "";
        public List<String> interests = new ArrayList<>();
        public int vibe = 0;
        public int platform = 0;
        public boolean emoji = true;
    }

    private BioMaker() {
    }

    public static String emojiFor(String interest) {
        String i = interest.toLowerCase(Locale.ROOT);
        String[][] map = {{"cod", "💻"}, {"program", "💻"}, {"develop", "💻"}, {"coffee", "☕"}, {"tea", "🍵"},
                {"travel", "✈️"}, {"music", "🎵"}, {"guitar", "🎸"}, {"book", "📚"}, {"read", "📚"},
                {"fit", "💪"}, {"gym", "💪"}, {"run", "🏃"}, {"photo", "📷"}, {"gam", "🎮"}, {"food", "🍜"},
                {"cook", "🍳"}, {"art", "🎨"}, {"draw", "✏️"}, {"design", "✏️"}, {"nature", "🌿"},
                {"movie", "🎬"}, {"film", "🎬"}, {"football", "⚽"}, {"soccer", "⚽"}, {"cricket", "🏏"},
                {"write", "✍️"}, {"pet", "🐾"}, {"cat", "🐱"}, {"dog", "🐶"}, {"space", "🚀"}};
        for (String[] m : map) if (i.contains(m[0])) return m[1];
        return "✨";
    }

    /** About a dozen different bios, shuffled by the seed so "Generate more" gives new ones. */
    public static List<String> make(Input in, long seed) {
        String role = clean(in.role);
        String roleLower = role.isEmpty() ? "" : role.substring(0, 1).toLowerCase(Locale.ROOT) + role.substring(1);
        String name = clean(in.name);
        String loc = clean(in.location);
        List<String> ints = new ArrayList<>();
        for (String s : in.interests) if (!clean(s).isEmpty()) ints.add(clean(s));
        Random r = new Random(seed);
        List<String> shuffled = new ArrayList<>(ints);
        Collections.shuffle(shuffled, r);
        String i1 = shuffled.size() > 0 ? shuffled.get(0) : "good ideas";
        String i2 = shuffled.size() > 1 ? shuffled.get(1) : "learning";
        String i3 = shuffled.size() > 2 ? shuffled.get(2) : "";
        String list = joinNatural(shuffled.size() > 0 ? shuffled.subList(0, Math.min(3, shuffled.size())) : listOf(i1, i2));
        String pipe = join(shuffled.size() > 0 ? shuffled.subList(0, Math.min(3, shuffled.size())) : listOf(i1, i2), " | ");
        String dots = join(shuffled.size() > 0 ? shuffled.subList(0, Math.min(3, shuffled.size())) : listOf(i1, i2), " · ");
        String roleOr = role.isEmpty() ? "Human" : role;
        String roleLowerOr = role.isEmpty() ? "person" : roleLower;
        String locPart = loc.isEmpty() ? "" : " based in " + loc;

        List<String> t = new ArrayList<>();
        switch (in.vibe) {
            case 0: // professional
                t.add(roleOr + locPart + ". Passionate about " + i1 + " and " + i2 + ".");
                t.add(roleOr + " | " + pipe + (loc.isEmpty() ? "" : " | " + loc));
                t.add(roleOr + " building things that matter. Always learning, always shipping.");
                t.add("I help people as " + an(roleLowerOr) + ". Outside work: " + list + ".");
                t.add(roleOr + ". Focused on quality, curious about " + i1 + ".");
                t.add((name.isEmpty() ? "" : name + " · ") + roleOr + (loc.isEmpty() ? "" : " · " + loc) + ". Open to new projects.");
                break;
            case 1: // friendly
                t.add("Hi, I'm " + (name.isEmpty() ? "new here" : name) + " 👋 " + roleOr + " who loves " + list + ".");
                t.add(roleOr + " by day, " + i1 + " lover by night.");
                t.add("Just " + an(roleLowerOr) + " who can't stop talking about " + i1 + ".");
                t.add("Here for " + list + " and good conversations.");
                t.add(roleOr + (loc.isEmpty() ? "" : " from " + loc) + ". Say hi, I don't bite.");
                t.add("Collecting " + i1 + " moments and " + i2 + " stories.");
                break;
            case 2: // funny
                t.add(roleOr + ". Professional " + i1 + " overthinker.");
                t.add("Powered by " + i1 + " and questionable decisions.");
                t.add(roleOr + " | 90% " + i1 + ", 10% sleep.");
                t.add("I put the fun in " + roleLowerOr + ". Mostly.");
                t.add("Will talk about " + i1 + " for food.");
                t.add("Part-time " + roleLowerOr + ", full-time " + i2 + " enthusiast.");
                break;
            case 3: // minimal
                t.add(roleOr + ". " + cap(i1) + ". " + cap(i2) + ".");
                t.add(roleOr + (loc.isEmpty() ? "" : " — " + loc));
                t.add(dots);
                t.add(roleOr + " · " + i1);
                t.add(cap(i1) + " & " + i2 + ".");
                t.add((name.isEmpty() ? roleOr : name) + (loc.isEmpty() ? "" : " / " + loc));
                break;
            default: // creative
                t.add("Turning ideas into " + roleLowerOr + " magic.");
                t.add("Chasing " + i1 + ", collecting " + i2 + " moments.");
                t.add("Somewhere between " + i1 + " and " + i2 + ".");
                t.add(roleOr + " with a head full of " + i1 + (i3.isEmpty() ? "" : " and " + i3) + ".");
                t.add("Making " + i1 + " look easy since day one.");
                t.add("Stories, " + i1 + " and a little bit of " + i2 + ".");
                break;
        }

        // emoji version in the classic stacked style
        if (in.emoji) {
            StringBuilder s = new StringBuilder();
            if (!role.isEmpty()) s.append("💼 ").append(role).append('\n');
            if (!loc.isEmpty()) s.append("📍 ").append(loc).append('\n');
            List<String> top = shuffled.size() > 0 ? shuffled.subList(0, Math.min(3, shuffled.size())) : listOf(i1, i2);
            List<String> parts = new ArrayList<>();
            for (String x : top) parts.add(emojiFor(x) + " " + x);
            s.append(join(parts, "  "));
            t.add(0, s.toString().trim());
            List<String> withEmoji = new ArrayList<>();
            for (int k = 0; k < t.size(); k++) {
                String b = t.get(k);
                if (k > 0 && r.nextBoolean()) b = b + " " + emojiFor(i1);
                withEmoji.add(b);
            }
            t = withEmoji;
        }

        Set<String> unique = new LinkedHashSet<>();
        for (String b : t) unique.add(b.replaceAll("\\s+\\.", ".").replaceAll(" {2,}", " ").trim());
        List<String> out = new ArrayList<>(unique);
        Collections.shuffle(out.subList(in.emoji ? 1 : 0, out.size()), r);
        return out;
    }

    private static List<String> listOf(String a, String b) {
        List<String> l = new ArrayList<>();
        l.add(a);
        l.add(b);
        return l;
    }

    /** "a designer", "an Android developer" */
    private static String an(String word) {
        if (word.isEmpty()) return "a person";
        char c = Character.toLowerCase(word.charAt(0));
        return ("aeiou".indexOf(c) >= 0 ? "an " : "a ") + word;
    }

    private static String clean(String s) {
        return s == null ? "" : s.trim().replaceAll("\\s+", " ");
    }

    private static String cap(String s) {
        return s.isEmpty() ? s : s.substring(0, 1).toUpperCase(Locale.ROOT) + s.substring(1);
    }

    private static String join(List<String> l, String sep) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < l.size(); i++) {
            if (i > 0) sb.append(sep);
            sb.append(l.get(i));
        }
        return sb.toString();
    }

    private static String joinNatural(List<String> l) {
        if (l.size() <= 1) return join(l, "");
        if (l.size() == 2) return l.get(0) + " and " + l.get(1);
        return l.get(0) + ", " + l.get(1) + " and " + l.get(2);
    }
}
