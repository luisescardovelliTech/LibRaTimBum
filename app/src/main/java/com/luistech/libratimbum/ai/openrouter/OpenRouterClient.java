package com.luistech.libratimbum.ai.openrouter;

import com.google.gson.Gson;
import com.luistech.libratimbum.data.settings.AppSettings;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

// Chama a OpenRouter (fora da thread principal)
public class OpenRouterClient {
    public static final String BASE_URL = "https://openrouter.ai/api/v1/";
    private static final int MAX_ATTEMPTS = 3;

    private final AppSettings settings;
    private final OpenRouterApi api;
    private final Gson gson = new Gson();

    public OpenRouterClient(AppSettings settings) {
        this.settings = settings;
        OkHttpClient http = new OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .writeTimeout(60, TimeUnit.SECONDS)
                .readTimeout(120, TimeUnit.SECONDS)
                .addInterceptor(chain -> {
                    Request.Builder b = chain.request().newBuilder()
                            .header("X-Title", "Biblioteca do Gato Pintado");
                    String key = settings.getApiKey();
                    if (key != null) b.header("Authorization", "Bearer " + key);
                    return chain.proceed(b.build());
                })
                .build();
        api = new Retrofit.Builder()
                .baseUrl(BASE_URL)
                .client(http)
                .addConverterFactory(GsonConverterFactory.create(gson))
                .build()
                .create(OpenRouterApi.class);
    }

    public String chat(String model, List<OpenRouterDtos.Message> messages,
                       double temperature, int maxTokens) throws ApiException {
        requireKey();
        OpenRouterDtos.ChatRequest req = new OpenRouterDtos.ChatRequest();
        req.model = model;
        req.messages = messages;
        req.temperature = temperature;
        req.max_tokens = maxTokens;
        OpenRouterDtos.ChatResponse res = execute(api.chat(req));
        OpenRouterDtos.Choice choice = res.choices == null || res.choices.isEmpty() ? null : res.choices.get(0);
        String content = choice == null || choice.message == null ? null : choice.message.content;
        if (content == null || content.trim().isEmpty()) {
            String reason = choice == null ? null : choice.finish_reason;
            OpenRouterDtos.ApiError err = choice != null && choice.error != null ? choice.error : res.error;
            if (err != null && err.message != null) {
                throw new ApiException(502, "O modelo " + model + " falhou: " + err.message, true);
            }
            if ("length".equals(reason)) {
                throw new ApiException(502, "O modelo " + model + " gastou todo o limite de tokens antes de "
                        + "escrever a resposta (comum em modelos que \"pensam\" antes). Troque "
                        + "OPENROUTER_CHAT_MODEL no .env.", false);
            }
            throw new ApiException(502, "O modelo " + model + " não devolveu texto (motivo: "
                    + (reason == null ? "desconhecido" : reason) + ").", true);
        }
        return content;
    }

    // Gera embeddings em lote
    public List<float[]> embed(String model, List<String> inputs) throws ApiException {
        requireKey();
        OpenRouterDtos.EmbeddingRequest req = new OpenRouterDtos.EmbeddingRequest();
        req.model = model;
        req.input = inputs;
        OpenRouterDtos.EmbeddingResponse res = execute(api.embeddings(req));
        if (res.data == null || res.data.size() != inputs.size()) {
            String detail = res.error != null && res.error.message != null ? " (" + res.error.message + ")" : "";
            throw new ApiException(502, "Resposta de embeddings incompleta" + detail + ".", true);
        }
        List<OpenRouterDtos.EmbeddingData> data = new ArrayList<>(res.data);
        Collections.sort(data, (a, b) -> Integer.compare(
                a.index == null ? 0 : a.index, b.index == null ? 0 : b.index));
        List<float[]> out = new ArrayList<>(data.size());
        int dim = -1;
        for (OpenRouterDtos.EmbeddingData d : data) {
            if (d.embedding == null || d.embedding.length == 0
                    || (dim != -1 && d.embedding.length != dim)) {
                throw new ApiException(502, "O modelo devolveu vetores com dimensões inconsistentes.", false);
            }
            dim = d.embedding.length;
            out.add(d.embedding);
        }
        return out;
    }

    private void requireKey() throws ApiException {
        if (settings.getApiKey() == null) {
            throw new ApiException(401, "Chave da OpenRouter ausente: preencha OPENROUTER_API_KEY no arquivo .env e recompile o app.", false);
        }
    }

    private <T> T execute(Call<T> call) throws ApiException {
        ApiException last = null;
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            Call<T> c = attempt == 1 ? call : call.clone();
            try {
                Response<T> r = c.execute();
                if (r.isSuccessful() && r.body() != null) return r.body();
                last = map(r.code(), errorMessage(r.errorBody()));
            } catch (InterruptedIOException e) {
                last = new ApiException(408, "A OpenRouter demorou demais para responder.", true);
            } catch (IOException e) {
                last = new ApiException(0, "Não consegui me conectar à internet. Verifique sua conexão.", true);
            }
            if (!last.retryable || attempt == MAX_ATTEMPTS) break;
            try {
                Thread.sleep(attempt * 1500L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        throw last;
    }

    private String errorMessage(ResponseBody body) {
        if (body == null) return null;
        try {
            OpenRouterDtos.ErrorBody e = gson.fromJson(body.charStream(), OpenRouterDtos.ErrorBody.class);
            return e != null && e.error != null ? e.error.message : null;
        } catch (Exception ignored) {
            return null;
        } finally {
            body.close();
        }
    }

    static ApiException map(int code, String serverMessage) {
        String detail = serverMessage == null || serverMessage.isEmpty() ? "" : " (" + serverMessage + ")";
        switch (code) {
            case 400:
                return new ApiException(code, "A requisição foi recusada" + detail + ".", false);
            case 401:
                return new ApiException(code, "Chave da OpenRouter inválida. Confira OPENROUTER_API_KEY no arquivo .env.", false);
            case 402:
                return new ApiException(code, "Sua conta da OpenRouter está sem créditos suficientes.", false);
            case 403:
                return new ApiException(code, "A OpenRouter bloqueou este conteúdo ou modelo" + detail + ".", false);
            case 404:
                return new ApiException(code, "Modelo não encontrado ou indisponível. Confira os modelos no arquivo .env.", false);
            case 408:
                return new ApiException(code, "A OpenRouter demorou demais para responder.", true);
            case 429:
                return new ApiException(code, "Muitas perguntas em pouco tempo. Tente de novo em instantes.", true);
            default:
                if (code >= 500) {
                    return new ApiException(code, "A OpenRouter está indisponível no momento.", true);
                }
                return new ApiException(code, "Erro inesperado da OpenRouter (" + code + ")" + detail + ".", false);
        }
    }
}
