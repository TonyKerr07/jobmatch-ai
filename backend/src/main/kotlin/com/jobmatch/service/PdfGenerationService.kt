package com.jobmatch.service

import com.itextpdf.kernel.pdf.PdfDocument
import com.itextpdf.kernel.pdf.PdfWriter
import com.itextpdf.layout.Document
import com.itextpdf.layout.element.List as PdfList
import com.itextpdf.layout.element.ListItem
import com.itextpdf.layout.element.Paragraph
import com.jobmatch.dto.AtsMatchResultDto
import com.jobmatch.dto.JobDto
import com.jobmatch.dto.ResumeProfileDto
import org.springframework.stereotype.Service
import java.io.ByteArrayOutputStream

@Service
class PdfGenerationService {

    private val defaultSectionOrder = listOf("summary", "experience", "education", "skills", "certifications")

    fun generateTailoredResumePdf(profile: ResumeProfileDto, job: JobDto, result: AtsMatchResultDto): ByteArray {
        val output = ByteArrayOutputStream()
        PdfDocument(PdfWriter(output)).use { pdfDoc ->
            val document = Document(pdfDoc)

            document.add(Paragraph(profile.fullName ?: "Candidato").setFontSize(18f).setBold())
            profile.headline?.let { document.add(Paragraph(it).setFontSize(11f).setItalic()) }
            profile.contactInfo?.let { document.add(Paragraph(it).setFontSize(9f).setMarginBottom(10f)) }

            val order = profile.sectionOrder.ifEmpty { defaultSectionOrder }

            order.forEach { section ->
                when (section.lowercase()) {
                    "summary" -> {
                        document.add(sectionTitle("Resumo Profissional"))
                        document.add(Paragraph(result.tailoredSummary))
                    }
                    "skills" -> {
                        document.add(sectionTitle("Competências"))
                        val list = PdfList()
                        result.tailoredSkillsSection.forEach { list.add(ListItem(it)) }
                        document.add(list)
                    }
                    "experience" -> {
                        document.add(sectionTitle("Experiência Profissional"))
                        result.tailoredWorkExperience.forEach { exp ->
                            document.add(
                                Paragraph("${exp.role} — ${exp.company}")
                                    .setBold()
                                    .setFontSize(11f)
                                    .setMarginBottom(0f)
                            )
                            document.add(
                                Paragraph(exp.period)
                                    .setFontSize(9f)
                                    .setItalic()
                                    .setMarginBottom(2f)
                            )
                            val bulletsList = PdfList()
                            exp.bullets.forEach { bulletsList.add(ListItem(it)) }
                            document.add(bulletsList)
                        }
                    }
                    "education" -> {
                        if (profile.education.isNotEmpty()) {
                            document.add(sectionTitle("Formação"))
                            val list = PdfList()
                            profile.education.forEach { edu ->
                                list.add(ListItem("${edu.degree} — ${edu.institution} (${edu.period})"))
                            }
                            document.add(list)
                        }
                    }
                    "certifications" -> {
                        if (profile.certifications.isNotEmpty()) {
                            document.add(sectionTitle("Certificações"))
                            val list = PdfList()
                            profile.certifications.forEach { list.add(ListItem(it)) }
                            document.add(list)
                        }
                    }
                }
            }

            document.close()
        }
        return output.toByteArray()
    }

    fun generateCoverLetterPdf(profile: ResumeProfileDto, job: JobDto, result: AtsMatchResultDto): ByteArray {
        val output = ByteArrayOutputStream()
        PdfDocument(PdfWriter(output)).use { pdfDoc ->
            val document = Document(pdfDoc)

            document.add(
                Paragraph(profile.fullName ?: "Candidato")
                    .setFontSize(14f)
                    .setBold()
                    .setMarginBottom(2f)
            )
            document.add(
                Paragraph("Carta de apresentação — ${job.title} na ${job.company}")
                    .setFontSize(10f)
                    .setItalic()
                    .setMarginBottom(16f)
            )

            result.coverLetterText.split("\n").filter { it.isNotBlank() }.forEach { paragraphText ->
                document.add(Paragraph(paragraphText).setMarginBottom(10f))
            }

            document.close()
        }
        return output.toByteArray()
    }

    private fun sectionTitle(title: String): Paragraph =
        Paragraph(title)
            .setFontSize(13f)
            .setBold()
            .setMarginTop(12f)
            .setMarginBottom(4f)
}