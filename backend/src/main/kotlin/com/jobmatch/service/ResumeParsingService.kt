package com.jobmatch.service

import com.fasterxml.jackson.databind.ObjectMapper
import com.jobmatch.client.GeminiClient
import com.jobmatch.dto.EducationEntryDto
import com.jobmatch.dto.ResumeProfileDto
import com.jobmatch.dto.WorkExperienceEntryDto
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.text.PDFTextStripper
import org.apache.poi.xwpf.usermodel.XWPFDocument
import org.springframework.stereotype.Service
import org.springframework.web.multipart.MultipartFile
import reactor.core.publisher.Mono

@Service
class ResumeParsingService(
    private val geminiClient: GeminiClient,
    private val objectMapper: ObjectMapper
) {

    fun extractRawText(file: MultipartFile): String {
        PDDocument.load(file.inputStream).use { document ->
            return PDFTextStripper().getText(document)
        }
    }

    /**
     * Extrai o texto de um currículo em .docx — usado tanto pra montar o
     * perfil estruturado quanto, futuramente, como fallback textual caso a
     * edição direta do documento (DocxTailoringService) precise de contexto.
     */
    fun extractRawTextFromDocx(file: MultipartFile): String {
        XWPFDocument(file.inputStream).use { document ->
            return document.paragraphs.joinToString("\n") { it.text }
        }
    }

    /**
     * Usa o modelo de linguagem pra transformar o texto cru do currículo em um
     * perfil estruturado e FIEL ao original: cada experiência, formação e
     * certificação precisa corresponder a algo que realmente existe no
     * currículo — nada é inventado, nada é resumido a ponto de perder
     * informação. Também infere o nível de senioridade real do candidato,
     * usado depois pra filtrar vagas incompatíveis.
     *
     * @param originalDocxBase64 bytes do .docx original, codificados em base64,
     *   quando o candidato enviou o currículo nesse formato — permite editar
     *   o documento real depois, preservando layout, em vez de gerar um PDF
     *   do zero.
     */
    fun buildProfile(rawText: String, originalDocxBase64: String?): Mono<ResumeProfileDto> {
        val systemPrompt = """
            Você é um especialista em recrutamento tech. Recebe o texto bruto de um
            currículo e devolve APENAS um JSON (sem texto adicional, sem marcação
            markdown) no formato:

            {
              "fullName": string ou null,
              "headline": string ou null (cargo/título profissional principal),
              "contactInfo": string ou null (linha com email, telefone, LinkedIn,
                 cidade — exatamente como aparece no currículo, sem reformatar),
              "coreSkills": string[] (tecnologias e competências citadas literalmente),
              "expandedSearchTerms": string[] (10 a 20 termos: sinônimos, tecnologias
                 adjacentes, nomes de cargos relacionados e conceitos mais amplos que
                 um recrutador usaria para encontrar esse perfil, mesmo que a palavra
                 exata não apareça no currículo. Ex: quem tem "Kafka" deve gerar também
                 "arquitetura orientada a eventos", "mensageria". Inclua também 2-3
                 termos qualificados por senioridade, ex: "desenvolvedor backend pleno"),
              "yearsOfExperience": number ou null,
              "seniorityLevel": string, um destes valores exatos: "junior", "pleno",
                 "senior" ou "especialista". Infira com base no tempo de experiência
                 E na complexidade/escopo real das responsabilidades descritas — não
                 use só a contagem de anos. Na dúvida entre dois níveis, escolha o
                 mais conservador (menor),
              "summary": string (resumo de 3-4 linhas do perfil profissional),
              "workExperience": [
                {
                  "company": string,
                  "role": string,
                  "period": string (como aparece no currículo, ex: "Jan 2022 - Atual"),
                  "bullets": string[] (as responsabilidades/conquistas EXATAS descritas
                     para esse cargo no currículo original)
                }
                // uma entrada para CADA experiência profissional presente no currículo,
                // na mesma ordem em que aparecem. Nunca invente, nunca omita nenhuma.
              ],
              "education": [
                { "institution": string, "degree": string, "period": string }
                // uma entrada para CADA formação presente no currículo. Lista vazia
                // se não houver nenhuma.
              ],
              "certifications": string[] (apenas certificações explicitamente citadas
                 no currículo; lista vazia se não houver nenhuma),
              "sectionOrder": string[] (a ordem em que as seções "summary", "experience",
                 "education", "skills" e "certifications" aparecem no currículo original,
                 usando exatamente esses identificadores. Ex: ["summary","experience",
                 "skills","education"]. Inclua só as seções que realmente existem
                 no currículo)
            }

            Regra inegociável: workExperience, education e certifications devem ser
            extração fiel do texto original — nunca invente empresas, cargos, datas,
            cursos ou certificações que não estejam literalmente no currículo.
        """.trimIndent()

        return geminiClient.completeAsJson(systemPrompt, rawText)
            .map { json ->
                val node = objectMapper.readTree(json)

                val workExperience = node.get("workExperience")?.map { expNode ->
                    WorkExperienceEntryDto(
                        company = expNode.get("company")?.asText() ?: "",
                        role = expNode.get("role")?.asText() ?: "",
                        period = expNode.get("period")?.asText() ?: "",
                        bullets = expNode.get("bullets")?.map { it.asText() } ?: emptyList()
                    )
                } ?: emptyList()

                val education = node.get("education")?.map { eduNode ->
                    EducationEntryDto(
                        institution = eduNode.get("institution")?.asText() ?: "",
                        degree = eduNode.get("degree")?.asText() ?: "",
                        period = eduNode.get("period")?.asText() ?: ""
                    )
                } ?: emptyList()

                ResumeProfileDto(
                    rawText = rawText,
                    fullName = node.get("fullName")?.takeIf { !it.isNull }?.asText(),
                    headline = node.get("headline")?.takeIf { !it.isNull }?.asText(),
                    contactInfo = node.get("contactInfo")?.takeIf { !it.isNull }?.asText(),
                    coreSkills = node.get("coreSkills")?.map { it.asText() } ?: emptyList(),
                    expandedSearchTerms = node.get("expandedSearchTerms")?.map { it.asText() } ?: emptyList(),
                    yearsOfExperience = node.get("yearsOfExperience")?.takeIf { !it.isNull }?.asInt(),
                    seniorityLevel = node.get("seniorityLevel")?.takeIf { !it.isNull }?.asText(),
                    summary = node.get("summary")?.takeIf { !it.isNull }?.asText(),
                    workExperience = workExperience,
                    education = education,
                    certifications = node.get("certifications")?.map { it.asText() } ?: emptyList(),
                    sectionOrder = node.get("sectionOrder")?.map { it.asText() } ?: emptyList(),
                    originalDocxBase64 = originalDocxBase64
                )
            }
    }
}