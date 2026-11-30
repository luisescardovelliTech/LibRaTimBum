package com.luistech.libratimbum.ai.retrieval;

import com.luistech.libratimbum.utils.TextNormalizer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// Regras da busca por palavras
public final class QueryTerms {
    private static final int MAX_TERMS = 8;
    // Constante do RRF
    private static final int RRF_K = 60;

    private static final Set<String> STOPWORDS = new HashSet<>(Arrays.asList(
            "a", "o", "as", "os", "um", "uma", "uns", "umas", "de", "do", "da", "dos", "das", "em", "no",
            "na", "nos", "nas", "por", "pelo", "pela", "pelos", "pelas", "para", "pra", "com", "sem",
            "sobre", "entre", "ate", "ao", "aos", "e", "ou", "mas", "que", "se", "como", "quando",
            "onde", "qual", "quais", "quem", "porque", "por", "nao", "sim", "mais", "menos", "muito",
            "eu", "voce", "ele", "ela", "eles", "elas", "nos", "me", "te", "lhe", "meu", "minha",
            "meus", "minhas", "seu", "sua", "seus", "suas", "esse", "essa", "isso", "este", "esta",
            "isto", "aquele", "aquela", "ser", "estar", "ter", "tem", "tenho", "temos", "ha", "foi",
            "era", "sao", "esta", "estao", "algum", "alguma", "alguns", "algumas", "quero", "queria",
            "gostaria", "livro", "livros", "fala", "falam", "falar", "conte", "explique", "explica",
            "diga", "fale", "encontre", "encontrar", "procuro", "procurando", "existe", "the", "of",
            "and", "to", "in", "is", "what", "who", "about", "book", "books", "biblioteca", "ler",
            "leitura", "algo", "coisa", "alguem"));

    private QueryTerms() {
    }

    // Palavras importantes da pergunta
    public static List<String> terms(String query) {
        Set<String> out = new LinkedHashSet<>();
        for (String token : TextNormalizer.fold(query).split("[^\\p{L}\\p{Nd}]+")) {
            boolean number = token.matches("\\d{2,}");
            if ((token.length() >= 3 || number) && !STOPWORDS.contains(token)) out.add(token);
            if (out.size() == MAX_TERMS) break;
        }
        return new ArrayList<>(out);
    }

    // Corta o fim da palavra: magia -> magi
    static String stem(String term) {
        return term.length() >= 5 ? term.substring(0, Math.max(4, term.length() - 2)) : term;
    }

    // Monta a consulta do FTS
    public static String ftsQuery(List<String> terms) {
        if (terms.isEmpty()) return null;
        StringBuilder sb = new StringBuilder();
        for (String t : terms) {
            if (sb.length() > 0) sb.append(" OR ");
            String s = stem(t);
            sb.append(s);
            if (s.length() >= 4) sb.append('*');
        }
        return sb.toString();
    }

    // Conta quantas palavras o trecho tem
    public static double keywordScore(String content, List<String> terms) {
        String folded = TextNormalizer.fold(content);
        double score = 0;
        for (String t : terms) {
            if (folded.contains(t)) score += 1.0;
            else if (folded.contains(stem(t))) score += 0.5;
        }
        return score;
    }

    // Junta as duas buscas (RRF)
    public static Map<Long, Double> fuse(List<List<Long>> rankings) {
        Map<Long, Double> scores = new HashMap<>();
        for (List<Long> ranking : rankings) {
            for (int i = 0; i < ranking.size(); i++) {
                Long id = ranking.get(i);
                Double prev = scores.get(id);
                scores.put(id, (prev == null ? 0 : prev) + 1.0 / (RRF_K + i + 1));
            }
        }
        return scores;
    }
}
