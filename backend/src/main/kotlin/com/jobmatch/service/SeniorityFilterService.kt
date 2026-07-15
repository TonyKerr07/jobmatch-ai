package com.jobmatch.service

import com.jobmatch.dto.JobDto
import org.springframework.stereotype.Service

enum class SeniorityLevel {
    JUNIOR, PLENO, SENIOR, ESPECIALISTA
}

/**
 * Filtra vagas incompatíveis com o nível real do candidato — evita indicar
 * vaga de especialista/tech lead pra quem é júnior, por exemplo. Vagas cujo
 * título não deixa claro o nível continuam aparecendo: a ausência de sinal
 * não é motivo pra esconder a vaga, só a incompatibilidade explícita é.
 */
@Service
class SeniorityFilterService {

    private val especialistaRegex = Regex(
        "especialista|tech\\s*lead|team\\s*lead|\\bstaff\\b|\\bprincipal\\b|arquitet[oa]|architect|" +
                "head\\s+of|coordenad[oa]r|gerente|diretor[a]?|\\bmanager\\b",
        RegexOption.IGNORE_CASE
    )
    private val seniorRegex = Regex("s[êe]nior|\\bsr\\b\\.?", RegexOption.IGNORE_CASE)
    private val plenoRegex = Regex("pleno|\\bpl\\b\\.?|mid[\\s-]?level", RegexOption.IGNORE_CASE)
    private val juniorRegex = Regex(
        "j[uú]nior|\\bjr\\b\\.?|trainee|estagi[áa]ri[oa]|\\bintern\\b",
        RegexOption.IGNORE_CASE
    )

    fun parseCandidateLevel(raw: String?): SeniorityLevel? = when (raw?.trim()?.lowercase()) {
        "junior", "júnior" -> SeniorityLevel.JUNIOR
        "pleno" -> SeniorityLevel.PLENO
        "senior", "sênior" -> SeniorityLevel.SENIOR
        "especialista" -> SeniorityLevel.ESPECIALISTA
        else -> null
    }

    fun classifyJobLevel(title: String): SeniorityLevel? = when {
        especialistaRegex.containsMatchIn(title) -> SeniorityLevel.ESPECIALISTA
        seniorRegex.containsMatchIn(title) -> SeniorityLevel.SENIOR
        plenoRegex.containsMatchIn(title) -> SeniorityLevel.PLENO
        juniorRegex.containsMatchIn(title) -> SeniorityLevel.JUNIOR
        else -> null
    }

    private fun isAcceptable(candidate: SeniorityLevel, job: SeniorityLevel): Boolean {
        val acceptableLevels = when (candidate) {
            SeniorityLevel.JUNIOR -> setOf(SeniorityLevel.JUNIOR, SeniorityLevel.PLENO)
            SeniorityLevel.PLENO -> setOf(SeniorityLevel.PLENO, SeniorityLevel.SENIOR)
            SeniorityLevel.SENIOR -> setOf(SeniorityLevel.SENIOR, SeniorityLevel.ESPECIALISTA)
            SeniorityLevel.ESPECIALISTA -> setOf(SeniorityLevel.SENIOR, SeniorityLevel.ESPECIALISTA)
        }
        return job in acceptableLevels
    }

    fun filterJobs(jobs: List<JobDto>, candidateLevelRaw: String?): List<JobDto> {
        val candidateLevel = parseCandidateLevel(candidateLevelRaw) ?: return jobs

        return jobs.filter { job ->
            val jobLevel = classifyJobLevel(job.title) ?: return@filter true
            isAcceptable(candidateLevel, jobLevel)
        }
    }
}