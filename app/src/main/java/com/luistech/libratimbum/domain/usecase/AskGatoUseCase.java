package com.luistech.libratimbum.domain.usecase;

import com.google.gson.Gson;
import com.luistech.libratimbum.ai.openrouter.ApiException;
import com.luistech.libratimbum.ai.openrouter.OpenRouterClient;
import com.luistech.libratimbum.ai.prompts.PromptBuilder;
import com.luistech.libratimbum.ai.rag.AnswerParser;
import com.luistech.libratimbum.ai.retrieval.HybridRetriever;
import com.luistech.libratimbum.data.database.entities.BookEntity;
import com.luistech.libratimbum.data.database.entities.MessageEntity;
import com.luistech.libratimbum.data.database.entities.MessageSourceEntity;
import com.luistech.libratimbum.data.repository.BookRepository;
import com.luistech.libratimbum.data.repository.ChatRepository;
import com.luistech.libratimbum.data.settings.AppSettings;
import com.luistech.libratimbum.domain.model.Recommendation;
import com.luistech.libratimbum.domain.model.RetrievedChunk;
import com.luistech.libratimbum.utils.TextNormalizer;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

// Busca, monta o contexto, pergunta e salva
public class AskGatoUseCase {
    private static final int HISTORY_SIZE = 6;
    // Limite de tokens da resposta
    private static final int MAX_TOKENS = 2000;
    private static final double TEMPERATURE = 0.5;

    public enum Stage {SEARCHING, READING, RECOMMENDING, WRITING}

    public interface StatusListener {
        void onStage(Stage stage, String detail);
    }

    private final AppSettings settings;
    private final HybridRetriever retriever;
    private final PromptBuilder prompts;
    private final OpenRouterClient client;
    private final BookRepository books;
    private final ChatRepository chats;
    private final Gson gson = new Gson();

    public AskGatoUseCase(AppSettings settings, HybridRetriever retriever, PromptBuilder prompts,
                          OpenRouterClient client, BookRepository books, ChatRepository chats) {
        this.settings = settings;
        this.retriever = retriever;
        this.prompts = prompts;
        this.client = client;
        this.books = books;
        this.chats = chats;
    }

    public long ask(long conversationId, Long scopeBookId, String question, StatusListener listener)
            throws ApiException {
        String model = settings.getChatModel();
        if (settings.getApiKey() == null) {
            throw new ApiException(401, "Antes de conversarmos, preencha OPENROUTER_API_KEY no arquivo .env do projeto e recompile o app.", false);
        }
        if (model == null) {
            throw new ApiException(400, "Preencha OPENROUTER_CHAT_MODEL no arquivo .env do projeto para eu poder responder.", false);
        }

        BookEntity scopeBook = scopeBookId == null ? null : books.get(scopeBookId);
        if (scopeBookId != null && scopeBook == null) scopeBookId = null;
        listener.onStage(Stage.SEARCHING, scopeBook == null ? null : scopeBook.title);

        List<RetrievedChunk> sources = retriever.retrieve(question, scopeBookId, settings.getTopK());
        List<BookEntity> catalog = new ArrayList<>();
        if (scopeBook != null) catalog.add(scopeBook);
        else catalog.addAll(books.getAll());

        HashSet<Long> bookIds = new HashSet<>();
        for (RetrievedChunk c : sources) bookIds.add(c.bookId);
        listener.onStage(Stage.READING, sources.size() + "|" + bookIds.size());

        List<MessageEntity> history = chats.recentMessages(conversationId, HISTORY_SIZE);
        PromptBuilder.Prompt prompt = prompts.build(question, history, sources, catalog);
        listener.onStage(looksLikeRecommendation(question) ? Stage.RECOMMENDING : Stage.WRITING, null);

        String raw = client.chat(model, prompt.messages, TEMPERATURE, MAX_TOKENS);
        AnswerParser.Parsed parsed = AnswerParser.parse(raw, sources.size(), prompt.bookRefs.keySet());

        long now = System.currentTimeMillis();
        MessageEntity q = new MessageEntity();
        q.role = MessageEntity.ROLE_USER;
        q.content = question.trim();
        q.createdAt = now - 1;

        MessageEntity a = new MessageEntity();
        a.role = MessageEntity.ROLE_ASSISTANT;
        a.content = parsed.text.isEmpty()
                ? "Hum... as palavras me fugiram agora. Pode perguntar de outro jeito?" : parsed.text;
        a.createdAt = now;
        List<Recommendation> recs = new ArrayList<>();
        for (Map.Entry<String, String> e : parsed.recommendations.entrySet()) {
            recs.add(new Recommendation(prompt.bookRefs.get(e.getKey()), e.getValue()));
        }
        if (!recs.isEmpty()) a.recommendations = gson.toJson(recs);

        List<MessageSourceEntity> rows = new ArrayList<>();
        for (int n : parsed.citedSources) {
            RetrievedChunk c = sources.get(n - 1);
            MessageSourceEntity s = new MessageSourceEntity();
            s.chunkId = c.chunkId;
            s.bookId = c.bookId;
            s.pageStart = c.pageStart;
            s.pageEnd = c.pageEnd;
            s.sourceIdentifier = "S" + n;
            rows.add(s);
        }
        return chats.saveExchange(conversationId, scopeBookId, q, a, rows);
    }

    static boolean looksLikeRecommendation(String question) {
        String q = TextNormalizer.fold(question);
        return q.contains("recomend") || q.contains("indica") || q.contains("sugest") || q.contains("sugir")
                || q.contains("quero ler") || q.contains("algum livro") || q.contains("um livro")
                || q.contains("qual livro") || q.contains("quais livros") || q.contains("encontre");
    }
}
