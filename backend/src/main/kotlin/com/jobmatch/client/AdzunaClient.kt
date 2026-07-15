package com.jobmatch.client

import com.fasterxml.jackson.databind.JsonNode
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import org.springframework.web.reactive.function.client.WebClient
import reactor.core.publisher.Mono

@Component
class AdzunaClient(
    webClientBuilder: WebClient.Builder,
    @Value("\${jobmatch.adzuna.base-url}") private val baseUrl: String,
    @Value("\${jobmatch.adzuna.app-id}") private val appId: String,
    @Value("\${jobmatch.adzuna.app-key}") private val appKey: String,
    @Value("\${jobmatch.adzuna.country}") private val country: String
) {
    private val webClient = webClientBuilder.baseUrl(baseUrl).build()

    /**
     * Busca vagas na Adzuna para um termo de pesquisa específico.
     * Retorna um JsonNode cru para o JobAggregationService normalizar em JobDto.
     */
    fun searchJobs(query: String, maxDaysOld: Int, page: Int = 1, resultsPerPage: Int = 20): Mono<JsonNode> {
        if (appId.isBlank() || appKey.isBlank()) {
            return Mono.empty()
        }
        return webClient.get()
            .uri { builder ->
                builder.path("/jobs/$country/search/$page")
                    .queryParam("app_id", appId)
                    .queryParam("app_key", appKey)
                    .queryParam("what", query)
                    .queryParam("max_days_old", maxDaysOld)
                    .queryParam("results_per_page", resultsPerPage)
                    .queryParam("content-type", "application/json")
                    .build()
            }
            .retrieve()
            .bodyToMono(JsonNode::class.java)
            .onErrorResume { Mono.empty() }
    }
}
