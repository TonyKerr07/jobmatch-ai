package com.jobmatch.client

import com.fasterxml.jackson.databind.JsonNode
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import org.springframework.web.reactive.function.client.WebClient
import reactor.core.publisher.Mono

/**
 * Cliente para o agregador de vagas de tecnologia da comunidade ApiBR
 * (apibr.com/ui/vagas), que reúne oportunidades publicadas via issues
 * de repositórios de comunidades dev brasileiras.
 *
 * O formato de resposta desse serviço comunitário pode mudar sem aviso,
 * então o parsing aqui é defensivo: qualquer campo ausente é ignorado
 * em vez de derrubar a aplicação. Antes de depender 100% dele em produção,
 * vale conferir o schema atual em apibr.com/ui/vagas.
 */
@Component
class ApiBrJobsClient(
    webClientBuilder: WebClient.Builder,
    @Value("\${jobmatch.apibr.base-url}") private val baseUrl: String
) {
    private val webClient = webClientBuilder.build()

    fun fetchDeveloperJobs(): Mono<JsonNode> {
        return webClient.get()
            .uri(baseUrl)
            .retrieve()
            .bodyToMono(JsonNode::class.java)
            .onErrorResume { Mono.empty() }
    }
}
