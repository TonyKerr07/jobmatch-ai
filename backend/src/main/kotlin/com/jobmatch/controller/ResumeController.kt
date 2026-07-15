package com.jobmatch.controller

import com.jobmatch.dto.ResumeProfileDto
import com.jobmatch.service.ResumeParsingService
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile
import reactor.core.publisher.Mono
import java.util.Base64

@RestController
@RequestMapping("/api/resume")
class ResumeController(
    private val resumeParsingService: ResumeParsingService
) {

    @PostMapping("/parse", consumes = ["multipart/form-data"])
    fun parseResume(@RequestParam("file") file: MultipartFile): Mono<ResponseEntity<ResumeProfileDto>> {
        val filename = file.originalFilename?.lowercase() ?: ""
        val isDocx = filename.endsWith(".docx")

        val rawText = if (isDocx) {
            resumeParsingService.extractRawTextFromDocx(file)
        } else {
            resumeParsingService.extractRawText(file)
        }

        val originalDocxBase64 = if (isDocx) Base64.getEncoder().encodeToString(file.bytes) else null

        return resumeParsingService.buildProfile(rawText, originalDocxBase64)
            .map { ResponseEntity.ok(it) }
    }
}