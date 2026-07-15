package com.jobmatch.dto

data class TailoredResumeRequestDto(
    val profile: ResumeProfileDto,
    val job: JobDto
)

data class AtsMatchResultDto(
    val matchScore: Int,
    val matchedKeywords: List<String>,
    val missingKeywords: List<String>,
    val tailoredSummary: String,
    val tailoredSkillsSection: List<String>,
    val tailoredWorkExperience: List<WorkExperienceEntryDto>,
    val salaryRange: String,
    val coverLetterText: String
)