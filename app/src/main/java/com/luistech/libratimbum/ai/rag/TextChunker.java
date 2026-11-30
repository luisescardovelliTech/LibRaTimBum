package com.luistech.libratimbum.ai.rag;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

// Divide o texto do livro em trechos
public class TextChunker {

    public static final class Page {
        public final int number;
        public final String text;

        public Page(int number, String text) {
            this.number = number;
            this.text = text == null ? "" : text;
        }
    }

    public static final class Chunk {
        public final String content;
        public final int pageStart;
        public final int pageEnd;
        public final String chapter;

        Chunk(String content, int pageStart, int pageEnd, String chapter) {
            this.content = content;
            this.pageStart = pageStart;
            this.pageEnd = pageEnd;
            this.chapter = chapter;
        }
    }

    // Uma frase ou título com sua página
    private static final class Unit {
        final String text;
        final int page;
        final boolean heading;
        final boolean paragraphStart;

        Unit(String text, int page, boolean heading, boolean paragraphStart) {
            this.text = text;
            this.page = page;
            this.heading = heading;
            this.paragraphStart = paragraphStart;
        }
    }

    private static final Pattern HYPHEN_BREAK = Pattern.compile("(\\p{L})-\\n(\\p{Ll})");
    private static final Pattern PARAGRAPH_BREAK = Pattern.compile("\\n\\s*\\n");
    private static final Pattern LINE_BREAK = Pattern.compile("\\s*\\n\\s*");
    private static final Pattern SPACES = Pattern.compile("[ \\t\\u00A0]+");
    private static final Pattern CONTROL = Pattern.compile("[\\p{Cntrl}&&[^\\n]]");
    private static final Pattern SENTENCE_END = Pattern.compile("(?<=[.!?…])\\s+");
    private static final Pattern HEADING = Pattern.compile(
            "(?i)^(cap[ií]tulo|chapter|parte|pr[oó]logo|ep[ií]logo|introdu[cç][aã]o)\\b.*");
    private static final int MAX_HEADING = 80;

    private final int target;
    private final int overlap;

    public TextChunker(int target, int overlap) {
        this.target = Math.max(200, target);
        this.overlap = Math.max(0, Math.min(overlap, this.target / 2));
    }

    // Limpa o texto e separa em parágrafos
    public static List<String> paragraphs(String raw) {
        String t = raw.replace("\r", "");
        t = HYPHEN_BREAK.matcher(t).replaceAll("$1$2");
        t = CONTROL.matcher(t).replaceAll(" ");
        List<String> out = new ArrayList<>();
        for (String p : PARAGRAPH_BREAK.split(t)) {
            String clean = SPACES.matcher(LINE_BREAK.matcher(p).replaceAll(" ")).replaceAll(" ").trim();
            if (!clean.isEmpty()) out.add(clean);
        }
        return out;
    }

    public List<Chunk> split(List<Page> pages) {
        List<Unit> units = new ArrayList<>();
        for (Page page : pages) {
            for (String p : paragraphs(page.text)) {
                if (p.length() <= MAX_HEADING && HEADING.matcher(p).matches()) {
                    units.add(new Unit(p, page.number, true, true));
                } else {
                    boolean first = true;
                    for (String piece : sentences(p)) {
                        units.add(new Unit(piece, page.number, false, first));
                        first = false;
                    }
                }
            }
        }

        List<Chunk> chunks = new ArrayList<>();
        List<Unit> current = new ArrayList<>();
        int length = 0;
        int fresh = 0; // Frases novas no trecho
        String chapter = null;
        String currentChapter = null;

        for (Unit u : units) {
            if (u.heading) {
                if (fresh > 0) chunks.add(build(current, currentChapter));
                chapter = u.text;
                currentChapter = chapter;
                current = new ArrayList<>();
                current.add(u);
                length = u.text.length();
                fresh = 0;
                continue;
            }
            if (fresh > 0 && length + 1 + u.text.length() > target) {
                chunks.add(build(current, currentChapter));
                current = tail(current);
                length = lengthOf(current);
                fresh = 0;
                currentChapter = chapter;
            }
            if (current.isEmpty()) currentChapter = chapter;
            current.add(u);
            length += (length == 0 ? 0 : 1) + u.text.length();
            fresh++;
        }
        if (fresh > 0) chunks.add(build(current, currentChapter));
        return chunks;
    }

    // Quebra o parágrafo em frases
    private List<String> sentences(String paragraph) {
        List<String> out = new ArrayList<>();
        for (String sentence : SENTENCE_END.split(paragraph)) {
            if (sentence.length() > target) splitByWords(sentence, out);
            else if (!sentence.isEmpty()) out.add(sentence);
        }
        return out;
    }

    private void splitByWords(String text, List<String> out) {
        StringBuilder buf = new StringBuilder();
        for (String word : text.split(" ")) {
            if (buf.length() > 0 && buf.length() + 1 + word.length() > target) {
                out.add(buf.toString());
                buf.setLength(0);
            }
            if (buf.length() > 0) buf.append(' ');
            buf.append(word);
        }
        if (buf.length() > 0) out.add(buf.toString());
    }

    // Pega o final do trecho para repetir no próximo
    private List<Unit> tail(List<Unit> units) {
        List<Unit> out = new ArrayList<>();
        int len = 0;
        for (int i = units.size() - 1; i > 0; i--) {
            Unit u = units.get(i);
            if (u.heading || len + u.text.length() > overlap) break;
            out.add(0, u);
            len += u.text.length() + 1;
        }
        return out;
    }

    private static int lengthOf(List<Unit> units) {
        int len = 0;
        for (Unit u : units) len += (len == 0 ? 0 : 1) + u.text.length();
        return len;
    }

    private static Chunk build(List<Unit> units, String chapter) {
        StringBuilder sb = new StringBuilder();
        int start = Integer.MAX_VALUE;
        int end = 0;
        for (Unit u : units) {
            if (sb.length() > 0) sb.append(u.heading || u.paragraphStart ? "\n" : " ");
            sb.append(u.text);
            if (u.heading) sb.append('\n');
            start = Math.min(start, u.page);
            end = Math.max(end, u.page);
        }
        return new Chunk(sb.toString().trim(), start, end, chapter);
    }
}
