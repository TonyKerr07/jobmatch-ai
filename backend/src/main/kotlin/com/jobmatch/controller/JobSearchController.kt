package com.jobmatch.controller

import com.jobmatch.dto.JobSearchRequestDto
import com.jobmatch.dto.JobSearchResponseDto
import com.jobmatch.service.JobAggregationService
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import reactor.core.publisher.Mono

@RestController
@RequestMapping("/api/jobs")
class JobSearchController(
    private val jobAggregationService: JobAggregationService
) {

    @PostMapping("/search")
    fun searchJobs(@RequestBody request: JobSearchRequestDto): Mono<ResponseEntity<JobSearchResponseDto>> {
        return jobAggregationService.searchJobs(request.profile, request.window)
            .map { ResponseEntity.ok(it) }
    }
}
