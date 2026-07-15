import { useRef, useState } from "react";
import type { ResumeProfile } from "../types";
import { parseResume } from "../api/client";

interface Props {
    onParsed: (profile: ResumeProfile) => void;
}

export function ResumeUpload({ onParsed }: Props) {
    const inputRef = useRef<HTMLInputElement>(null);
    const [loading, setLoading] = useState(false);
    const [error, setError] = useState<string | null>(null);
    const [fileName, setFileName] = useState<string | null>(null);

    async function handleFileChange(event: React.ChangeEvent<HTMLInputElement>) {
        const file = event.target.files?.[0];
        if (!file) return;

        setFileName(file.name);
        setError(null);
        setLoading(true);

        try {
            const profile = await parseResume(file);
            onParsed(profile);
        } catch (err) {
            setError(err instanceof Error ? err.message : "Erro ao processar o currículo.");
        } finally {
            setLoading(false);
        }
    }

    return (
        <div className="card">
            <h2>1. Envie seu currículo</h2>
            <p className="muted">
                Formato .docx (recomendado — mantém seu layout original) ou PDF. A IA vai ler e
                estruturar seu perfil automaticamente.
            </p>

            <input
                ref={inputRef}
                type="file"
                accept=".docx,application/pdf,application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                onChange={handleFileChange}
                style={{ display: "none" }}
            />

            <button className="button-primary" onClick={() => inputRef.current?.click()} disabled={loading}>
                {loading ? "Processando currículo..." : "Selecionar currículo (.docx ou PDF)"}
            </button>

            {fileName && <p className="muted">Arquivo: {fileName}</p>}
            {error && <p className="error">{error}</p>}
        </div>
    );
}