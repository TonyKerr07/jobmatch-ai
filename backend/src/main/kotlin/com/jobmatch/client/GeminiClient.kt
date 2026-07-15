package com.jobmatch.client

import com.fasterxml.jackson.annotation.JsonProperty
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import org.springframework.web.reactive.function.client.WebClient
import reactor.core.publisher.Mono

data class GeminiPart(val text: String)
data class GeminiContent(val parts: List<GeminiPart>, val role: String? = null)

data class GeminiGenerationConfig(
    val temperature: Double = 0.3,
    @JsonProperty("responseMimeType") val responseMimeType: String = "application/json"
)

data class GeminiRequest(
    val contents: List<GeminiContent>,
    @JsonProperty("systemInstruction") val systemInstruction: GeminiContent,
    val generationConfig: GeminiGenerationConfig = GeminiGenerationConfig()
)

data class GeminiCandidate(val content: GeminiContent)
data class GeminiResponse(val candidates: List<GeminiCandidate>?)

/**
 * Cliente para a Gemini API (Google AI Studio), usada aqui no lugar de uma API
 * paga porque oferece camada gratuita permanente (sem cartão de crédito) nos
 * modelos Flash / Flash-Lite, dentro de limites de requisições por minuto/dia.
 */
@Component
class GeminiClient(
    webClientBuilder: WebClient.Builder,
    @Value("\${jobmatch.gemini.base-url}") private val baseUrl: String,
    @Value("\${jobmatch.gemini.api-key}") private val apiKey: String,
    @Value("\${jobmatch.gemini.model}") private val model: String
) {
    private val webClient = webClientBuilder.baseUrl(baseUrl).build()

    fun completeAsJson(systemPrompt: String, userPrompt: String): Mono<String> {
        val request = GeminiRequest(
            contents = listOf(GeminiContent(parts = listOf(GeminiPart(userPrompt)), role = "user")),
            systemInstruction = GeminiContent(parts = listOf(GeminiPart(systemPrompt)))
        )

        return webClient.post()
            .uri("/models/$model:generateContent?key=$apiKey")
            .bodyValue(request)
            .retrieve()
            .bodyToMono(GeminiResponse::class.java)
            .map { response ->
                val text = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
                    ?: throw IllegalStateException(
                        "Resposta vazia da Gemini API — verifique se GEMINI_API_KEY é válida " +
                                "e se o modelo configurado ($model) existe."
                    )
                stripMarkdownFences(text)
            }
    }

    /**
     * Defesa extra: mesmo pedindo responseMimeType=application/json, alguns modelos
     * ocasionalmente envolvem a resposta em um bloco de código markdown (```json ... ```).
     * Isso remove o wrapper antes de tentar fazer parse do JSON.
     */
    private fun stripMarkdownFences(text: String): String {
        val trimmed = text.trim()
        if (!trimmed.startsWith("```")) return trimmed

        return trimmed
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
    }
}