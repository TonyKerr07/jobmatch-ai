package com.jobmatch.service

import com.fasterxml.jackson.databind.ObjectMapper
import com.jobmatch.client.GeminiClient
import com.jobmatch.dto.JobDto
import org.apache.poi.xwpf.usermodel.XWPFDocument
import org.apache.poi.xwpf.usermodel.XWPFParagraph
import org.springframework.stereotype.Service
import reactor.core.publisher.Mono
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

@Service
class DocxTailoringService(
    private val geminiClient: GeminiClient,
    private val objectMapper: ObjectMapper
) {

    /**
     * Edita o .docx original do candidato parágrafo a parágrafo: reescreve só
     * o vocabulário de linhas de conteúdo (resumo, bullets de experiência,
     * skills) pra bater com a terminologia da vaga, e mantém EXATAMENTE como
     * está qualquer linha estrutural (nomes, empresas, datas, cabeçalhos).
     * Fonte, cor, espaçamento e layout do documento não são tocados — só o
     * texto dentro dos parágrafos já existentes.
     */
    fun tailorDocx(docxBytes: ByteArray, job: JobDto, seniorityLevel: String?): Mono<ByteArray> {
        val document = XWPFDocument(ByteArrayInputStream(docxBytes))
        val paragraphs = collectAllParagraphs(document)
        val originalTexts = paragraphs.map { it.text }

        val systemPrompt = buildSystemPrompt()
        val userPrompt = buildUserPrompt(originalTexts, job, seniorityLevel)

        return geminiClient.completeAsJson(systemPrompt, userPrompt)
            .map { json ->
                val rewrittenTexts = parseRewrittenParagraphs(json, originalTexts)
                applyRewrittenText(paragraphs, rewrittenTexts)

                val output = ByteArrayOutputStream()
                document.write(output)
                document.close()
                output.toByteArray()
            }
    }

    /**
     * Um currículo em Word pode ter texto tanto em parágrafos "soltos" quanto
     * dentro de células de tabela (comum em templates com colunas/sidebar).
     * Isso percorre os dois casos pra não deixar nenhuma seção de fora.
     */
    private fun collectAllParagraphs(document: XWPFDocument): List<XWPFParagraph> {
        val paragraphs = mutableListOf<XWPFParagraph>()
        paragraphs.addAll(document.paragraphs)
        document.tables.forEach { table ->
            table.rows.forEach { row ->
                row.tableCells.forEach { cell ->
                    paragraphs.addAll(cell.paragraphs)
                }
            }
        }
        return paragraphs
    }

    private fun buildSystemPrompt(): String = """
        Você recebe uma lista numerada de parágrafos extraídos literalmente de
        um documento Word de currículo, e a descrição de uma vaga. Devolve
        APENAS um JSON (sem texto adicional, sem markdown) no formato:

        {
          "paragraphs": [
            { "index": number, "text": string }
            // uma entrada para CADA parágrafo recebido, na mesma ordem
          ]
        }

        Para cada parágrafo, decida:
        - Se for uma linha de CONTEÚDO (resumo profissional, bullet de
          responsabilidade/conquista de experiência, lista de skills): reescreva
          ajustando SÓ o vocabulário/terminologia técnica pra bater com a vaga,
          mantendo o mesmo fato descrito e aproximadamente o mesmo tamanho de
          frase (pra não quebrar o layout do documento).
        - Se for uma linha ESTRUTURAL (nome do candidato, nome de empresa, cargo
          ocupado, datas/período, instituição de ensino, título de seção,
          contato, headers): devolva o texto EXATAMENTE como veio, sem nenhuma
          alteração.
        - Parágrafo vazio: devolva vazio.

        Regra inegociável: nunca mude fatos (empresas, cargos, datas, cursos,
        certificações). Só ajuste vocabulário de conteúdo. Nunca invente uma
        conquista nova.
    """.trimIndent()

    private fun buildUserPrompt(paragraphs: List<String>, job: JobDto, seniorityLevel: String?): String {
        val numberedParagraphs = paragraphs.mapIndexed { index, text -> "$index: $text" }.joinToString("\n")

        return """
            Senioridade real do candidato: ${seniorityLevel ?: "não informada"}

            PARÁGRAFOS DO CURRÍCULO (índice: texto):
            $numberedParagraphs

            VAGA ALVO:
            Título: ${job.title}
            Empresa: ${job.company}
            Descrição: ${job.description}
        """.trimIndent()
    }

    private fun parseRewrittenParagraphs(json: String, originalTexts: List<String>): List<String> {
        val result = originalTexts.toMutableList()

        try {
            val node = objectMapper.readTree(json)
            node.get("paragraphs")?.forEach { entry ->
                val index = entry.get("index")?.asInt()
                val text = entry.get("text")?.asText()
                if (index != null && text != null && index in result.indices) {
                    result[index] = text
                }
            }
        } catch (ex: Exception) {
            // Se o modelo devolver algo inesperado, mantém o currículo original
            // intacto em vez de quebrar a geração do documento.
        }

        return result
    }

    private fun applyRewrittenText(paragraphs: List<XWPFParagraph>, rewrittenTexts: List<String>) {
        paragraphs.forEachIndexed { index, paragraph ->
            val newText = rewrittenTexts.getOrNull(index) ?: return@forEachIndexed
            if (newText == paragraph.text || paragraph.runs.isEmpty()) return@forEachIndexed

            paragraph.runs[0].setText(newText, 0)
            for (runIndex in paragraph.runs.size - 1 downTo 1) {
                paragraph.removeRun(runIndex)
            }
        }
    }
}