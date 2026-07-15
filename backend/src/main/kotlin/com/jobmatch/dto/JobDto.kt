package com.jobmatch.dto

data class JobDto(
    val id: String,
    val title: String,
    val company: String,
    val location: String?,
    val description: String,
    val applyUrl: String,
    val source: String,
    val postedAt: String?,
    val remote: Boolean?
)

enum class SearchWindow(val days: Int) {
    LAST_24H(1),
    LAST_3_DAYS(3),
    LAST_WEEK(7)
}

data class JobSearchRequestDto(
    val profile: ResumeProfileDto,
    val window: SearchWindow
)

data class JobSearchResponseDto(
    val jobs: List<JobDto>,
    val expandedTermsUsed: List<String>
)
