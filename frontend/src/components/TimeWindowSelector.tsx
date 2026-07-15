import type { SearchWindow } from "../types";

interface Props {
  value: SearchWindow;
  onChange: (window: SearchWindow) => void;
  onSearch: () => void;
  loading: boolean;
}

const OPTIONS: { value: SearchWindow; label: string }[] = [
  { value: "LAST_24H", label: "Últimas 24 horas" },
  { value: "LAST_3_DAYS", label: "Últimos 3 dias" },
  { value: "LAST_WEEK", label: "Última semana" }
];

export function TimeWindowSelector({ value, onChange, onSearch, loading }: Props) {
  return (
    <div className="card">
      <h2>2. Janela de busca</h2>
      <div className="options-row">
        {OPTIONS.map((option) => (
          <label key={option.value} className={`option-pill ${value === option.value ? "selected" : ""}`}>
            <input
              type="radio"
              name="search-window"
              checked={value === option.value}
              onChange={() => onChange(option.value)}
            />
            {option.label}
          </label>
        ))}
      </div>

      <button className="button-primary" onClick={onSearch} disabled={loading}>
        {loading ? "Buscando vagas..." : "Buscar vagas"}
      </button>
    </div>
  );
}
