package com.luistech.libratimbum;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.luistech.libratimbum.ai.embeddings.EmbeddingCodec;
import com.luistech.libratimbum.ai.rag.AnswerParser;
import com.luistech.libratimbum.ai.rag.TextChunker;
import com.luistech.libratimbum.ai.retrieval.QueryTerms;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

// Testes do RAG
public class RagLogicTest {

    @Test
    public void chunkerJuntaHifenizacaoESeparaParagrafos() {
        List<String> p = TextChunker.paragraphs("A magia é pode-\nrosa e\nantiga.\n\nOutro parágrafo.");
        assertEquals(Arrays.asList("A magia é poderosa e antiga.", "Outro parágrafo."), p);
    }

    @Test
    public void chunkerRespeitaTamanhoPaginasECapitulos() {
        StringBuilder longText = new StringBuilder();
        for (int i = 0; i < 40; i++) longText.append("Harry olhou o castelo número ").append(i).append(". ");
        List<TextChunker.Page> pages = Arrays.asList(
                new TextChunker.Page(1, "Capítulo 1\n\n" + longText),
                new TextChunker.Page(2, "Capítulo 2\n\nDumbledore sorriu para todos no salão principal."));
        List<TextChunker.Chunk> chunks = new TextChunker(300, 60).split(pages);

        assertTrue(chunks.size() >= 4);
        for (TextChunker.Chunk c : chunks) {
            assertTrue("trecho grande demais: " + c.content.length(), c.content.length() <= 300 + 60 + 20);
            assertTrue(c.pageStart <= c.pageEnd);
            assertFalse("frase cortada no início: " + c.content, Character.isLowerCase(c.content.charAt(0)));
        }
        assertEquals("Capítulo 1", chunks.get(0).chapter);
        TextChunker.Chunk last = chunks.get(chunks.size() - 1);
        assertEquals("Capítulo 2", last.chapter);
        assertEquals(2, last.pageStart);
        assertTrue(last.content.contains("Dumbledore"));
        // Capítulo novo não repete o anterior
        assertFalse(last.content.contains("castelo"));
    }

    @Test
    public void chunkerSobrepoeTrechosVizinhos() {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < 30; i++) text.append("Frase número ").append(i).append(" da história. ");
        List<TextChunker.Chunk> chunks = new TextChunker(250, 80)
                .split(Arrays.asList(new TextChunker.Page(5, text.toString())));
        assertTrue(chunks.size() > 2);
        String first = chunks.get(0).content;
        String second = chunks.get(1).content;
        String lastSentence = first.substring(first.lastIndexOf("Frase"));
        String secondOpening = second.substring(0, second.indexOf('.') + 1);
        assertTrue(second.contains(lastSentence)); // A última frase se repete
        assertTrue(first.contains(secondOpening)); // O próximo começa numa frase inteira
        assertFalse(second.startsWith(first.substring(0, 20)));
        assertEquals(5, chunks.get(1).pageStart);
    }

    @Test
    public void parserValidaCitacoesERecomendacoes() {
        String raw = "## Resposta\nDumbledore é o diretor **de Hogwarts** [S1]. Ele é sábio [S2, S9].\n"
                + "Inventado [S7].\n[[RECOMENDAR:B1|Tem muita magia]]\n[[RECOMENDAR:B5|Livro que não existe]]";
        AnswerParser.Parsed p = AnswerParser.parse(raw, 2, new HashSet<>(Arrays.asList("B1", "B2")));

        assertEquals(Arrays.asList(1, 2), p.citedSources);
        assertTrue(p.text.contains("de Hogwarts [S1]."));
        assertTrue(p.text.contains("sábio [S2]."));
        assertTrue(p.text.contains("Inventado."));
        assertFalse(p.text.contains("**"));
        assertFalse(p.text.contains("#"));
        assertFalse(p.text.contains("RECOMENDAR"));
        Map<String, String> recs = p.recommendations;
        assertEquals(1, recs.size());
        assertEquals("Tem muita magia", recs.get("B1"));
    }

    @Test
    public void termosIgnoramStopwordsEAcentos() {
        List<String> t = QueryTerms.terms("Quero um livro sobre MAGIA e dragões");
        assertEquals(Arrays.asList("magia", "dragoes"), t);
        assertEquals("magi* OR drago*", QueryTerms.ftsQuery(t));
        assertNull(QueryTerms.ftsQuery(QueryTerms.terms("quero um livro")));
        assertTrue(QueryTerms.keywordScore("Um feitiço mágico de dragão", t) > 0);
    }

    @Test
    public void fusaoPremiaQuemApareceNasDuasBuscas() {
        List<List<Long>> rankings = new ArrayList<>();
        rankings.add(Arrays.asList(1L, 2L, 3L));
        rankings.add(Arrays.asList(3L, 4L));
        Map<Long, Double> s = QueryTerms.fuse(rankings);
        assertTrue(s.get(3L) > s.get(1L));
        assertTrue(s.get(1L) > s.get(4L));
    }

    @Test
    public void vetorSobreviveAoBlobECossenoFunciona() {
        float[] v = {0.25f, -1.5f, 3f};
        float[] back = EmbeddingCodec.toFloats(EmbeddingCodec.toBytes(v));
        assertEquals(3, back.length);
        assertEquals(-1.5f, back[1], 0f);
        assertEquals(1.0, EmbeddingCodec.cosine(v, v), 1e-6);
        assertEquals(0.0, EmbeddingCodec.cosine(new float[]{1, 0}, new float[]{0, 1}), 1e-6);
        assertEquals(0.0, EmbeddingCodec.cosine(new float[]{1, 0}, new float[]{1, 0, 0}), 1e-6);
    }
}
