package com.jobmatch.service

import com.fasterxml.jackson.databind.JsonNode
import com.jobmatch.client.AdzunaClient
import com.jobmatch.client.ApiBrJobsClient
import com.jobmatch.dto.JobDto
import com.jobmatch.dto.JobSearchResponseDto
import com.jobmatch.dto.ResumeProfileDto
import com.jobmatch.dto.SearchWindow
import org.springframework.stereotype.Service
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono

@Service
class JobAggregationService(
    private val adzunaClient: AdzunaClient,
    private val apiBrJobsClient: ApiBrJobsClient,
    private val seniorityFilterService: SeniorityFilterService,
    private val locationFilterService: LocationFilterService
) {

    fun searchJobs(profile: ResumeProfileDto, window: SearchWindow): Mono<JobSearchResponseDto> {
        val searchTerms = (profile.coreSkills + profile.expandedSearchTerms)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(8)

        val adzunaResults: Flux<JobDto> = Flux.fromIterable(searchTerms)
            .flatMap { term -> adzunaClient.searchJobs(term, window.days).map { normalizeAdzuna(it, term) } }
            .flatMap { Flux.fromIterable(it) }

        val apiBrResults: Flux<JobDto> = apiBrJobsClient.fetchDeveloperJobs()
            .map { normalizeApiBr(it) }
            .flatMapMany { Flux.fromIterable(it) }

        return Flux.merge(adzunaResults, apiBrResults)
            .collectList()
            .map { jobs ->
                val deduped = jobs.distinctBy { it.applyUrl }
                val filteredByLocation = locationFilterService.filterByLocation(deduped)
                val filteredBySeniority = seniorityFilterService.filterJobs(filteredByLocation, profile.seniorityLevel)
                JobSearchResponseDto(jobs = filteredBySeniority, expandedTermsUsed = searchTerms)
            }
    }

    private fun normalizeAdzuna(node: JsonNode, matchedTerm: String): List<JobDto> {
        val results = node.get("results") ?: return emptyList()
        return results.mapNotNull { job ->
            try {
                JobDto(
                    id = "adzuna-${job.get("id")?.asText() ?: matchedTerm.hashCode()}",
                    title = job.get("title")?.asText() ?: return@mapNotNull null,
                    company = job.get("company")?.get("display_name")?.asText() ?: "Empresa não informada",
                    location = job.get("location")?.get("display_name")?.asText(),
                    description = job.get("description")?.asText() ?: "",
                    applyUrl = job.get("redirect_url")?.asText() ?: return@mapNotNull null,
                    source = "Adzuna",
                    postedAt = job.get("created")?.asText(),
                    remote = job.get("description")?.asText()?.contains("remoto", ignoreCase = true)
                )
            } catch (ex: Exception) {
                null
            }
        }
    }

    private fun normalizeApiBr(node: JsonNode): List<JobDto> {
        val items = if (node.isArray) node else node.get("vagas") ?: node.get("data")
        if (items == null || !items.isArray) return emptyList()

        return items.mapNotNull { job ->
            try {
                val url = job.get("url")?.asText() ?: job.get("link")?.asText() ?: return@mapNotNull null
                JobDto(
                    id = "apibr-${url.hashCode()}",
                    title = job.get("title")?.asText() ?: job.get("titulo")?.asText() ?: return@mapNotNull null,
                    company = job.get("company")?.asText() ?: job.get("empresa")?.asText() ?: "Empresa não informada",
                    location = job.get("location")?.asText(),
                    description = job.get("description")?.asText() ?: job.get("descricao")?.asText() ?: "",
                    applyUrl = url,
                    source = "ApiBR",
                    postedAt = job.get("created_at")?.asText() ?: job.get("data")?.asText(),
                    remote = null
                )
            } catch (ex: Exception) {
                null
            }
        }
    }
}