package com.luistech.libratimbum.ai.rag;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Lê a resposta: citações, recomendações e Markdown
public final class AnswerParser {

    public static final class Parsed {
        public final String text;
        // Fontes citadas (S1, S2...)
        public final List<Integer> citedSources;
        // Livro recomendado -> motivo
        public final Map<String, String> recommendations;

        Parsed(String text, List<Integer> citedSources, Map<String, String> recommendations) {
            this.text = text;
            this.citedSources = citedSources;
            this.recommendations = recommendations;
        }
    }

    public static final int MAX_RECOMMENDATIONS = 3;

    private static final Pattern RECOMMEND = Pattern.compile(
            "\\[\\[\\s*RECOMENDAR\\s*:\\s*(B\\d+)\\s*(?:\\|([^\\]]*))?\\]\\]", Pattern.CASE_INSENSITIVE);
    private static final Pattern CITATION_GROUP = Pattern.compile("\\[\\s*(S\\d+(?:\\s*[,;]\\s*S\\d+)*)\\s*\\]");
    private static final Pattern SOURCE_ID = Pattern.compile("S(\\d+)");
    private static final Pattern HEADER = Pattern.compile("(?m)^#{1,6}\\s*");
    private static final Pattern EMPHASIS = Pattern.compile("(\\*\\*|__)");
    private static final Pattern BULLET = Pattern.compile("(?m)^\\s*[-*]\\s+");
    private static final Pattern EXTRA_BLANK = Pattern.compile("\\n{3,}");
    private static final Pattern SPACE_BEFORE_PUNCT = Pattern.compile("[ \\t]+([.,;:!?])");

    private AnswerParser() {
    }

    public static Parsed parse(String raw, int sourceCount, Set<String> validBookRefs) {
        String text = raw == null ? "" : raw;

        Map<String, String> recs = new LinkedHashMap<>();
        Matcher rm = RECOMMEND.matcher(text);
        while (rm.find()) {
            String ref = rm.group(1).toUpperCase();
            String reason = rm.group(2) == null ? "" : rm.group(2).trim();
            if (validBookRefs.contains(ref) && !recs.containsKey(ref) && recs.size() < MAX_RECOMMENDATIONS) {
                recs.put(ref, reason);
            }
        }
        text = rm.replaceAll("");

        Set<Integer> cited = new LinkedHashSet<>();
        Matcher cm = CITATION_GROUP.matcher(text);
        StringBuffer sb = new StringBuffer();
        while (cm.find()) {
            List<String> valid = new ArrayList<>();
            Matcher idm = SOURCE_ID.matcher(cm.group(1));
            while (idm.find()) {
                int n = Integer.parseInt(idm.group(1));
                if (n >= 1 && n <= sourceCount) {
                    cited.add(n);
                    valid.add("S" + n);
                }
            }
            String replacement = valid.isEmpty() ? "" : "[" + String.join(", ", valid) + "]";
            cm.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        cm.appendTail(sb);
        text = sb.toString();

        text = HEADER.matcher(text).replaceAll("");
        text = EMPHASIS.matcher(text).replaceAll("");
        text = BULLET.matcher(text).replaceAll("• ");
        text = SPACE_BEFORE_PUNCT.matcher(text).replaceAll("$1");
        text = EXTRA_BLANK.matcher(text).replaceAll("\n\n").trim();

        return new Parsed(text, new ArrayList<>(cited), recs);
    }
}
