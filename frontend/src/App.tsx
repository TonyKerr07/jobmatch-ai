import { useEffect, useState } from "react";
import type { Job, ResumeProfile, SearchWindow } from "./types";
import { checkBackendHealth, searchJobs } from "./api/client";
import { ResumeUpload } from "./components/ResumeUpload";
import { TimeWindowSelector } from "./components/TimeWindowSelector";
import { JobList } from "./components/JobList";
import "./styles/app.css";

type BackendStatus = "checking" | "online" | "offline";

export default function App() {
  const [profile, setProfile] = useState<ResumeProfile | null>(null);
  const [searchWindow, setSearchWindow] = useState<SearchWindow>("LAST_3_DAYS");
  const [jobs, setJobs] = useState<Job[]>([]);
  const [searching, setSearching] = useState(false);
  const [searchError, setSearchError] = useState<string | null>(null);
  const [backendStatus, setBackendStatus] = useState<BackendStatus>("checking");

  useEffect(() => {
    let cancelled = false;

    async function pingBackend() {
      const isOnline = await checkBackendHealth();
      if (!cancelled) {
        setBackendStatus(isOnline ? "online" : "offline");
      }
    }

    pingBackend();
    const interval = setInterval(pingBackend, 30000);

    return () => {
      cancelled = true;
      clearInterval(interval);
    };
  }, []);

  async function handleSearch() {
    if (!profile) return;

    setSearching(true);
    setSearchError(null);

    try {
      const result = await searchJobs(profile, searchWindow);
      setJobs(result.jobs);
    } catch (err) {
      setSearchError(err instanceof Error ? err.message : "Erro ao buscar vagas.");
    } finally {
      setSearching(false);
    }
  }

  return (
      <div className="app-shell">
        <header className="app-header">
          <div className="app-header-top">
            <h1>JobMatch AI</h1>
            <span className={`status-pill status-${backendStatus}`}>
            <span className="status-dot" />
              {backendStatus === "checking" && "Verificando backend..."}
              {backendStatus === "online" && "Backend online"}
              {backendStatus === "offline" && "Backend indisponível"}
          </span>
          </div>
          <p className="muted">Encontre vagas e gere currículos otimizados para ATS, sob medida para cada uma.</p>
        </header>

        <ResumeUpload onParsed={setProfile} />

        {profile && (
            <TimeWindowSelector
                value={searchWindow}
                onChange={setSearchWindow}
                onSearch={handleSearch}
                loading={searching}
            />
        )}

        {searchError && <p className="error">{searchError}</p>}

        {profile && (
            <div className="card">
              <h2>3. Vagas encontradas</h2>
              <JobList jobs={jobs} profile={profile} />
            </div>
        )}
      </div>
  );
}