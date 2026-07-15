import type { Job, ResumeProfile } from "../types";
import { JobCard } from "./JobCard";

interface Props {
  jobs: Job[];
  profile: ResumeProfile;
}

export function JobList({ jobs, profile }: Props) {
  if (jobs.length === 0) {
    return <p className="muted">Nenhuma vaga encontrada nessa janela de tempo. Tente ampliar o período.</p>;
  }

  return (
    <div className="job-list">
      {jobs.map((job) => (
        <JobCard key={job.id} job={job} profile={profile} />
      ))}
    </div>
  );
}
