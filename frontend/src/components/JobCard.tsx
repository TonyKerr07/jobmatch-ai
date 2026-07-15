import { useState } from "react";
import type { Job, JobAnalysis, ResumeProfile } from "../types";
import { analyzeJob, downloadCoverLetter, downloadTailoredDocx, downloadTailoredResume } from "../api/client";

interface Props {
  job: Job;
  profile: ResumeProfile;
}

export function JobCard({ job, profile }: Props) {
  const [analysis, setAnalysis] = useState<JobAnalysis | null>(null);
  const [analyzing, setAnalyzing] = useState(false);
  const [showCoverLetter, setShowCoverLetter] = useState(false);
  const [generatingResume, setGeneratingResume] = useState(false);
  const [generatingCoverLetter, setGeneratingCoverLetter] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const hasOriginalDocx = Boolean(profile.originalDocxBase64);

  async function handleAnalyze() {
    setAnalyzing(true);
    setError(null);
    try {
      const result = await analyzeJob(profile, job);
      setAnalysis(result);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Erro ao analisar a vaga.");
    } finally {
      setAnalyzing(false);
    }
  }

  async function handleGenerateResume() {
    setGeneratingResume(true);
    setError(null);
    try {
      if (hasOriginalDocx) {
        await downloadTailoredDocx(profile, job);
      } else {
        await downloadTailoredResume(profile, job);
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : "Erro ao gerar o currículo.");
    } finally {
      setGeneratingResume(false);
    }
  }

  async function handleDownloadCoverLetter() {
    setGeneratingCoverLetter(true);
    setError(null);
    try {
      await downloadCoverLetter(profile, job);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Erro ao gerar a carta de apresentação.");
    } finally {
      setGeneratingCoverLetter(false);
    }
  }

  return (
      <div className="job-card">
        <div className="job-card-header">
          <h3>{job.title}</h3>
          <span className="source-badge">{job.source}</span>
        </div>
        <p className="job-company">{job.company}</p>
        {job.location && <p className="muted">{job.location}</p>}

        {analysis && (
            <div className="analysis-box">
              <span className="salary-badge">💰 {analysis.salaryRange}</span>
              <span className="match-badge">Aderência estimada: {analysis.matchScore}%</span>
            </div>
        )}

        <div className="job-actions">
          <a href={job.applyUrl} target="_blank" rel="noreferrer" className="button-secondary">
            Ver vaga
          </a>

          {!analysis && (
              <button className="button-secondary" onClick={handleAnalyze} disabled={analyzing}>
                {analyzing ? "Analisando vaga..." : "Analisar vaga (salário + carta)"}
              </button>
          )}

          <button className="button-primary" onClick={handleGenerateResume} disabled={generatingResume}>
            {generatingResume
                ? "Gerando..."
                : hasOriginalDocx
                    ? "Baixar currículo adaptado (.docx)"
                    : "Gerar currículo para esta vaga (PDF)"}
          </button>

          {analysis && (
              <button className="button-primary" onClick={handleDownloadCoverLetter} disabled={generatingCoverLetter}>
                {generatingCoverLetter ? "Gerando PDF..." : "Baixar carta de apresentação (PDF)"}
              </button>
          )}
        </div>

        {analysis && (
            <div className="cover-letter-toggle">
              <button className="button-link" onClick={() => setShowCoverLetter((prev) => !prev)}>
                {showCoverLetter ? "Ocultar carta de apresentação" : "Ver carta de apresentação"}
              </button>
              {showCoverLetter && <p className="cover-letter-text">{analysis.coverLetterText}</p>}
            </div>
        )}

        {error && <p className="error">{error}</p>}
      </div>
  );
}