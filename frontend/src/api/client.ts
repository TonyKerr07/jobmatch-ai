import type { Job, JobAnalysis, JobSearchResponse, ResumeProfile, SearchWindow } from "../types";

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? "http://localhost:8080/api";

async function handleResponse<T>(response: Response): Promise<T> {
  if (!response.ok) {
    const body = await response.json().catch(() => ({ message: response.statusText }));
    throw new Error(body.message ?? "Erro ao comunicar com o servidor.");
  }
  return response.json() as Promise<T>;
}

async function downloadBlob(response: Response, filename: string): Promise<void> {
  if (!response.ok) {
    const body = await response.json().catch(() => ({ message: response.statusText }));
    throw new Error(body.message ?? "Erro ao gerar o arquivo.");
  }

  const blob = await response.blob();
  const url = window.URL.createObjectURL(blob);
  const link = document.createElement("a");
  link.href = url;
  link.download = filename;
  document.body.appendChild(link);
  link.click();
  link.remove();
  window.URL.revokeObjectURL(url);
}

export async function checkBackendHealth(): Promise<boolean> {
  try {
    const response = await fetch(`${API_BASE_URL}/health`);
    return response.ok;
  } catch {
    return false;
  }
}

export async function parseResume(file: File): Promise<ResumeProfile> {
  const formData = new FormData();
  formData.append("file", file);

  const response = await fetch(`${API_BASE_URL}/resume/parse`, {
    method: "POST",
    body: formData
  });

  return handleResponse<ResumeProfile>(response);
}

export async function searchJobs(profile: ResumeProfile, searchWindow: SearchWindow): Promise<JobSearchResponse> {
  const response = await fetch(`${API_BASE_URL}/jobs/search`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ profile, window: searchWindow })
  });

  return handleResponse<JobSearchResponse>(response);
}

export async function analyzeJob(profile: ResumeProfile, job: Job): Promise<JobAnalysis> {
  const response = await fetch(`${API_BASE_URL}/tailor/preview`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ profile, job })
  });

  return handleResponse<JobAnalysis>(response);
}

/** Usado quando o perfil tem originalDocxBase64 — edita o Word real do candidato. */
export async function downloadTailoredDocx(profile: ResumeProfile, job: Job): Promise<void> {
  const response = await fetch(`${API_BASE_URL}/tailor/docx`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ profile, job })
  });

  await downloadBlob(response, `curriculo-${job.company.replace(/\s+/g, "-").toLowerCase()}.docx`);
}

/** Fallback quando o perfil só tem PDF (sem .docx original). */
export async function downloadTailoredResume(profile: ResumeProfile, job: Job): Promise<void> {
  const response = await fetch(`${API_BASE_URL}/tailor/pdf`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ profile, job })
  });

  await downloadBlob(response, `curriculo-${job.company.replace(/\s+/g, "-").toLowerCase()}.pdf`);
}

export async function downloadCoverLetter(profile: ResumeProfile, job: Job): Promise<void> {
  const response = await fetch(`${API_BASE_URL}/tailor/cover-letter/pdf`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ profile, job })
  });

  await downloadBlob(response, `carta-${job.company.replace(/\s+/g, "-").toLowerCase()}.pdf`);
}