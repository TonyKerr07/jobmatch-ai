package com.jobmatch.dto

data class WorkExperienceEntryDto(
    val company: String,
    val role: String,
    val period: String,
    val bullets: List<String>
)

data class EducationEntryDto(
    val institution: String,
    val degree: String,
    val period: String
)

data class ResumeProfileDto(
    val rawText: String,
    val fullName: String?,
    val headline: String?,
    val contactInfo: String?,
    val coreSkills: List<String>,
    val expandedSearchTerms: List<String>,
    val yearsOfExperience: Int?,
    val seniorityLevel: String?,
    val summary: String?,
    val workExperience: List<WorkExperienceEntryDto>,
    val education: List<EducationEntryDto>,
    val certifications: List<String>,
    val sectionOrder: List<String>,
    val originalDocxBase64: String?
)