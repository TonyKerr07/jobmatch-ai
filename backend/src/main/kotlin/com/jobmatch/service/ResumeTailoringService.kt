package com.jobmatch.service

import com.fasterxml.jackson.databind.ObjectMapper
import com.jobmatch.client.GeminiClient
import com.jobmatch.dto.AtsMatchResultDto
import com.jobmatch.dto.JobDto
import com.jobmatch.dto.ResumeProfileDto
import com.jobmatch.dto.WorkExperienceEntryDto
import org.springframework.stereotype.Service
import reactor.core.publisher.Mono

@Service
class ResumeTailoringService(
    private val geminiClient: GeminiClient,
    private val objectMapper: ObjectMapper
) {

    /**
     * Reescreve o currículo REAL do candidato pra uma vaga específica: mesma
     * empresa, mesmo cargo, mesmo período, mesmas conquistas — só o
     * vocabulário de cada bullet é ajustado pra bater com os termos da vaga.
     * Também gera a pretensão salarial (como resposta em primeira pessoa) e
     * a carta de apresentação.
     *
     * Quando o score inicial fica abaixo de 95, refina o conteúdo em uma
     * segunda chamada incorporando as palavras-chave que ainda faltam.
     */
    fun tailorResume(profile: ResumeProfileDto, job: JobDto): Mono<AtsMatchResultDto> {
        return generateTailoredContent(profile, job)
            .flatMap { result ->
                if (result.matchScore < 95 && result.missingKeywords.isNotEmpty()) {
                    refine(profile, job, result)
                } else {
                    Mono.just(result)
                }
            }
    }

    private fun generateTailoredContent(profile: ResumeProfileDto, job: JobDto): Mono<AtsMatchResultDto> {
        val systemPrompt = buildSystemPrompt()
        val userPrompt = buildUserPrompt(profile, job, previousAttempt = null)
        return geminiClient.completeAsJson(systemPrompt, userPrompt).map { parse(it) }
    }

    private fun refine(profile: ResumeProfileDto, job: JobDto, previous: AtsMatchResultDto): Mono<AtsMatchResultDto> {
        val systemPrompt = buildSystemPrompt()
        val userPrompt = buildUserPrompt(profile, job, previousAttempt = previous)
        return geminiClient.completeAsJson(systemPrompt, userPrompt).map { parse(it) }
    }

    private fun buildSystemPrompt(): String = """
        Você é um especialista em otimização de currículos para ATS (Applicant
        Tracking System) e em recrutamento tech no mercado brasileiro. Recebe o
        perfil REAL e estruturado de um candidato (extraído do currículo dele)
        e a descrição de uma vaga, e devolve APENAS um JSON (sem texto
        adicional, sem marcação markdown) no formato:

        {
          "matchScore": number (0 a 100, estimativa honesta de aderência de
             palavras-chave do currículo adaptado em relação à vaga),
          "matchedKeywords": string[],
          "missingKeywords": string[] (termos importantes da vaga que ainda
             não aparecem no currículo adaptado, mesmo depois da adaptação),
          "tailoredSummary": string (o MESMO resumo profissional do candidato,
             reescrito só na terminologia, priorizando os termos da vaga —
             mesma experiência, mesma senioridade, mesmos fatos),
          "tailoredSkillsSection": string[] (as MESMAS skills do candidato,
             reordenadas e renomeadas com a terminologia exata da vaga —
             nunca adicione tecnologia que o candidato não possui),
          "tailoredWorkExperience": [
            {
              "company": string (EXATAMENTE a mesma empresa do currículo original),
              "role": string (EXATAMENTE o mesmo cargo do currículo original),
              "period": string (EXATAMENTE o mesmo período do currículo original),
              "bullets": string[] (as MESMAS responsabilidades/conquistas dessa
                 experiência, reescritas apenas na terminologia/palavras-chave
                 pra bater com o vocabulário da vaga — nunca invente uma
                 conquista nova, nunca mude o fato descrito, só o vocabulário)
            }
            // uma entrada para CADA experiência do currículo original, na
            // MESMA ordem, sem pular, remover ou fundir nenhuma
          ],
          "salaryRange": string (resposta em primeira pessoa, como se você
             fosse o candidato respondendo diretamente a um recrutador que
             perguntou "qual a sua pretensão salarial para esta vaga?". Deve
             soar como uma fala natural e direta, considerando a senioridade
             REAL do candidato — nunca superestime a pretensão de alguém
             júnior/pleno como se fosse sênior — e o que a vaga exige/paga.
             Se a vaga já informar salário na descrição, mencione isso na
             resposta),
          "coverLetterText": string (carta de apresentação em português,
             3 a 5 parágrafos curtos, personalizada para esta vaga e empresa
             específicas, mencionando 2-3 pontos REAIS do currículo que se
             conectam diretamente com os requisitos da vaga. Tom profissional
             e direto, sem clichês genéricos, sem inventar experiência)
        }

        Regra inegociável: cada item de tailoredWorkExperience corresponde
        1-para-1 a uma experiência real do candidato — empresa, cargo, período
        e o que foi feito são fixos. Só o vocabulário pode mudar. O mesmo vale
        pro resumo, pra carta de apresentação e pra pretensão salarial: nunca
        invente experiência, tecnologia, tempo de carreira ou senioridade que
        não esteja no perfil original.
    """.trimIndent()

    private fun buildUserPrompt(profile: ResumeProfileDto, job: JobDto, previousAttempt: AtsMatchResultDto?): String {
        val workExperienceText = if (profile.workExperience.isNotEmpty()) {
            profile.workExperience.joinToString("\n\n") { exp ->
                "Empresa: ${exp.company}\nCargo: ${exp.role}\nPeríodo: ${exp.period}\nAtividades:\n" +
                        exp.bullets.joinToString("\n") { "- $it" }
            }
        } else "Nenhuma experiência estruturada extraída — use o currículo bruto abaixo como referência."

        val educationText = if (profile.education.isNotEmpty()) {
            profile.education.joinToString("\n") { edu -> "${edu.degree} — ${edu.institution} (${edu.period})" }
        } else "Não informado"

        val certificationsText = if (profile.certifications.isNotEmpty()) {
            profile.certifications.joinToString(", ")
        } else "Nenhuma"

        val refinementNote = if (previousAttempt != null) {
            """

            Uma tentativa anterior gerou o score ${previousAttempt.matchScore} e ainda
            faltavam estas palavras-chave: ${previousAttempt.missingKeywords.joinToString(", ")}.
            Tente incorporar essas palavras-chave de forma verdadeira, aproveitando
            experiências reais do candidato que se relacionem a elas. Se genuinamente
            não houver base real pra incorporar alguma delas, mantenha-a em
            missingKeywords em vez de inventar. Mantenha a mesma pretensão salarial e
            carta de apresentação da tentativa anterior, a menos que o novo conteúdo
            mude algo relevante para elas.
            """.trimIndent()
        } else ""

        return """
            PERFIL DO CANDIDATO:
            Senioridade real: ${profile.seniorityLevel ?: "não informada"}
            Anos de experiência: ${profile.yearsOfExperience ?: "não informado"}
            Resumo original: ${profile.summary ?: "não informado"}
            Skills: ${profile.coreSkills.joinToString(", ")}

            EXPERIÊNCIA PROFISSIONAL ORIGINAL:
            $workExperienceText

            FORMAÇÃO:
            $educationText

            CERTIFICAÇÕES:
            $certificationsText

            CURRÍCULO BRUTO (referência adicional, caso falte algum detalhe acima):
            ${profile.rawText}

            VAGA ALVO:
            Título: ${job.title}
            Empresa: ${job.company}
            Descrição: ${job.description}
            $refinementNote
        """.trimIndent()
    }

    private fun parse(json: String): AtsMatchResultDto {
        val node = objectMapper.readTree(json)

        val tailoredWorkExperience = node.get("tailoredWorkExperience")?.map { expNode ->
            WorkExperienceEntryDto(
                company = expNode.get("company")?.asText() ?: "",
                role = expNode.get("role")?.asText() ?: "",
                period = expNode.get("period")?.asText() ?: "",
                bullets = expNode.get("bullets")?.map { it.asText() } ?: emptyList()
            )
        } ?: emptyList()

        return AtsMatchResultDto(
            matchScore = node.get("matchScore")?.asInt() ?: 0,
            matchedKeywords = node.get("matchedKeywords")?.map { it.asText() } ?: emptyList(),
            missingKeywords = node.get("missingKeywords")?.map { it.asText() } ?: emptyList(),
            tailoredSummary = node.get("tailoredSummary")?.asText() ?: "",
            tailoredSkillsSection = node.get("tailoredSkillsSection")?.map { it.asText() } ?: emptyList(),
            tailoredWorkExperience = tailoredWorkExperience,
            salaryRange = node.get("salaryRange")?.asText() ?: "Não foi possível estimar",
            coverLetterText = node.get("coverLetterText")?.asText() ?: ""
        )
    }
}