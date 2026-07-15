package com.jobmatch.service

import com.jobmatch.dto.JobDto
import org.springframework.stereotype.Service

/**
 * Vagas remotas: mantidas independente da localização (mercado nacional).
 * Vagas presenciais/híbridas: só mantidas se a localização indicar o estado
 * de São Paulo — caso contrário, descartadas.
 */
@Service
class LocationFilterService {

    private val remoteKeywords = listOf("remoto", "remote", "home office", "trabalho remoto")
    private val saoPauloRegex = Regex("s[ãa]o paulo|\\bsp\\b", RegexOption.IGNORE_CASE)

    fun isRemote(job: JobDto): Boolean {
        if (job.remote == true) return true
        val haystack = "${job.title} ${job.description}".lowercase()
        return remoteKeywords.any { haystack.contains(it) }
    }

    fun isInSaoPauloState(location: String?): Boolean {
        if (location.isNullOrBlank()) return false
        return saoPauloRegex.containsMatchIn(location)
    }

    fun filterByLocation(jobs: List<JobDto>): List<JobDto> {
        return jobs.filter { job ->
            if (isRemote(job)) true else isInSaoPauloState(job.location)
        }
    }
}