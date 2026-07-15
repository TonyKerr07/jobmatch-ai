export interface WorkExperienceEntry {
  company: string;
  role: string;
  period: string;
  bullets: string[];
}

export interface EducationEntry {
  institution: string;
  degree: string;
  period: string;
}

export interface ResumeProfile {
  rawText: string;
  fullName: string | null;
  headline: string | null;
  contactInfo: string | null;
  coreSkills: string[];
  expandedSearchTerms: string[];
  yearsOfExperience: number | null;
  seniorityLevel: string | null;
  summary: string | null;
  workExperience: WorkExperienceEntry[];
  education: EducationEntry[];
  certifications: string[];
  sectionOrder: string[];
  originalDocxBase64: string | null;
}

export type SearchWindow = "LAST_24H" | "LAST_3_DAYS" | "LAST_WEEK";

export interface Job {
  id: string;
  title: string;
  company: string;
  location: string | null;
  description: string;
  applyUrl: string;
  source: string;
  postedAt: string | null;
  remote: boolean | null;
}

export interface JobSearchResponse {
  jobs: Job[];
  expandedTermsUsed: string[];
}

export interface JobAnalysis {
  matchScore: number;
  matchedKeywords: string[];
  missingKeywords: string[];
  tailoredSummary: string;
  tailoredSkillsSection: string[];
  tailoredWorkExperience: WorkExperienceEntry[];
  salaryRange: string;
  coverLetterText: string;
}