package com.jobmatch.controller

import com.jobmatch.dto.AtsMatchResultDto
import com.jobmatch.dto.TailoredResumeRequestDto
import com.jobmatch.service.DocxTailoringService
import com.jobmatch.service.PdfGenerationService
import com.jobmatch.service.ResumeTailoringService
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import reactor.core.publisher.Mono
import java.util.Base64

@RestController
@RequestMapping("/api/tailor")
class ResumeTailoringController(
    private val resumeTailoringService: ResumeTailoringService,
    private val pdfGenerationService: PdfGenerationService,
    private val docxTailoringService: DocxTailoringService
) {

    /**
     * Retorna a análise da vaga em JSON (score, faixa salarial, carta de
     * apresentação em texto) sem gerar nenhum arquivo — usado pelo frontend
     * pra exibir esses dados na tela.
     */
    @PostMapping("/preview")
    fun preview(@RequestBody request: TailoredResumeRequestDto): Mono<ResponseEntity<AtsMatchResultDto>> {
        return resumeTailoringService.tailorResume(request.profile, request.job)
            .map { ResponseEntity.ok(it) }
    }

    /**
     * Edita o .docx ORIGINAL do candidato, preservando layout — usado quando
     * o perfil tem originalDocxBase64 (currículo enviado em Word).
     */
    @PostMapping("/docx")
    fun tailorDocxDownload(@RequestBody request: TailoredResumeRequestDto): Mono<ResponseEntity<ByteArray>> {
        val base64 = request.profile.originalDocxBase64
            ?: throw IllegalArgumentException(
                "Este perfil não tem um currículo em .docx associado. Envie o currículo em " +
                        "Word pra usar a edição com layout preservado, ou use /api/tailor/pdf."
            )

        val docxBytes = Base64.getDecoder().decode(base64)

        return docxTailoringService.tailorDocx(docxBytes, request.job, request.profile.seniorityLevel)
            .map { bytes ->
                val filename = "curriculo-${request.job.company.replace(" ", "-").lowercase()}.docx"
                ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"$filename\"")
                    .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                    ))
                    .body(bytes)
            }
    }

    /**
     * Fallback: gera um PDF do zero, limpo e neutro, quando o candidato só
     * tem o currículo em PDF (sem .docx original pra editar).
     */
    @PostMapping("/pdf")
    fun tailorAndDownload(@RequestBody request: TailoredResumeRequestDto): Mono<ResponseEntity<ByteArray>> {
        return resumeTailoringService.tailorResume(request.profile, request.job)
            .map { result ->
                val pdfBytes = pdfGenerationService.generateTailoredResumePdf(request.profile, request.job, result)
                val filename = "curriculo-${request.job.company.replace(" ", "-").lowercase()}.pdf"

                ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"$filename\"")
                    .contentType(MediaType.APPLICATION_PDF)
                    .body(pdfBytes)
            }
    }

    @PostMapping("/cover-letter/pdf")
    fun coverLetterDownload(@RequestBody request: TailoredResumeRequestDto): Mono<ResponseEntity<ByteArray>> {
        return resumeTailoringService.tailorResume(request.profile, request.job)
            .map { result ->
                val pdfBytes = pdfGenerationService.generateCoverLetterPdf(request.profile, request.job, result)
                val filename = "carta-${request.job.company.replace(" ", "-").lowercase()}.pdf"

                ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"$filename\"")
                    .contentType(MediaType.APPLICATION_PDF)
                    .body(pdfBytes)
            }
    }
}