# JobMatch AI

Ferramenta de recolocação que lê um currículo em PDF, busca vagas de tecnologia ativas — expandindo a busca além das palavras literais do currículo — e gera, por vaga, um currículo adaptado para ATS, uma estimativa de faixa salarial e uma carta de apresentação, todos personalizados para aquela vaga específica.

O núcleo do sistema é a **expansão semântica de busca**: em vez de buscar só pelos termos exatos do currículo, um modelo de linguagem lê o perfil do candidato e gera termos relacionados/adjacentes (tecnologias equivalentes, cargos correlatos, conceitos mais amplos), o que evita perder vagas que descrevem a mesma vaga com outras palavras. O mesmo modelo é usado, por vaga, para reescrever o currículo priorizando a terminologia exata daquela descrição, estimando o quanto esse currículo adaptado adere ao que um ATS (Applicant Tracking System) buscaria — com uma regra fixa de nunca inventar experiência que não exista no currículo original.

## Stack

**Backend**
- Kotlin + Spring Boot 3 (WebFlux)
- Google Gemini API (camada gratuita) para leitura de currículo, expansão de busca, tailoring de ATS, estimativa salarial e carta de apresentação
- Adzuna API + ApiBR Vagas Aggregator para busca de vagas
- Apache PDFBox (parsing de currículo) + iText7 (geração de PDF)
- Gradle (Kotlin DSL) / Java 17

**Frontend**
- React 18 + TypeScript
- Vite
- Fetch API nativa (sem camada de state management externa — fluxo linear o suficiente pra não justificar Redux/Zustand)

**Infra**
- Deploy em Render (backend, Docker) e Vercel (frontend), ambos em camada gratuita

## Domínio

```
ResumeProfile (perfil extraído do currículo)
   │
   ├── coreSkills (termos literais do currículo)
   └── expandedSearchTerms (gerados por IA: sinônimos, cargos e tecnologias adjacentes)
            │
            ▼
      JobAggregationService ──┬──► Adzuna API (mercado amplo, BR)
                               └──► ApiBR Vagas Aggregator (dev, BR)
            │
            ▼
      Job (vaga individual, deduplicada por applyUrl)
            │
            ▼
      ResumeTailoringService (por vaga, sob demanda)
            │
            ├── AtsMatchResultDto.matchScore + matchedKeywords/missingKeywords
            ├── AtsMatchResultDto.salaryRange
            └── AtsMatchResultDto.coverLetterText
                     │
                     ▼
               PdfGenerationService ──► currículo adaptado (PDF) / carta (PDF)
```

- **ResumeProfile**: não é persistido — existe só durante a sessão do navegador (state do React), reenviado ao backend a cada ação.
- **Job**: normalizado a partir de dois formatos de origem diferentes (Adzuna e ApiBR) para um DTO comum antes de chegar ao frontend.
- **AtsMatchResultDto**: contrato central do tailoring — carrega o score, a análise de keywords, o currículo reescrito, a faixa salarial e a carta de apresentação numa única chamada ao modelo.

## Decisões de arquitetura

| Decisão | Racional |
|---|---|
| WebFlux (reativo) em vez de MVC tradicional | A maior parte do trabalho é I/O-bound — chamadas à Gemini, Adzuna e ApiBR em paralelo. Um modelo não-bloqueante evita segurar threads esperando resposta de terceiros. |
| Sem banco de dados (stateless) | Cada busca e cada geração de PDF é recalculada sob demanda. Simplifica o deploy (sem migration, sem schema) às custas de não guardar histórico — trade-off aceitável para o escopo atual, documentado como próxima evolução. |
| Parsing defensivo para a ApiBR, DTOs rígidos para a Adzuna | A ApiBR é um agregador comunitário sem contrato formal de API — o parser trata o payload como estruturalmente instável e descarta silenciosamente qualquer campo ausente em vez de derrubar a busca inteira. A Adzuna, com contrato de API estável, é tratada com parsing mais direto. |
| Refinamento em duas passadas no tailoring de ATS | Em vez de aceitar a primeira resposta do modelo, o `ResumeTailoringService` compara o `matchScore` contra um limiar e reenvia ao modelo as palavras-chave que faltaram, pedindo incorporação apenas com base em experiência real do candidato — nunca invenção de fatos. |
| Faixa salarial e carta de apresentação na mesma chamada do tailoring | Gerar os três artefatos (currículo, salário, carta) numa única resposta do modelo evita triplicar chamadas de IA por vaga só para dados que dependem do mesmo contexto (currículo + descrição da vaga). O endpoint `/tailor/preview` expõe esse resultado em JSON antes de qualquer PDF ser gerado, para a tela poder mostrar salário e carta sem forçar um download. |
| Google Gemini em vez de OpenAI | Camada gratuita permanente nos modelos Flash, sem cartão de crédito — viável para um projeto pessoal rodar indefinidamente sem custo recorrente. |

## Funcionalidades

- Upload de currículo em PDF, com extração e estruturação automática do perfil (nome, headline, skills, tempo de experiência, resumo).
- Expansão de busca via IA: gera de 10 a 20 termos relacionados/adjacentes aos do currículo antes de buscar vagas.
- Busca paralela em duas fontes (Adzuna + ApiBR Vagas Aggregator), com janela de tempo configurável (24h / 3 dias / semana) e deduplicação de vagas repetidas entre fontes.
- Análise por vaga: score estimado de aderência ATS, palavras-chave presentes/ausentes, faixa salarial estimada em reais (ou extraída diretamente da vaga, quando informada) e carta de apresentação personalizada.
- Geração de currículo adaptado em PDF, reescrito com a terminologia exata da vaga, sem fabricar experiência inexistente.
- Geração de carta de apresentação em PDF, personalizada por vaga e empresa.

## API

| Método | Rota | Descrição |
|---|---|---|
| `POST` | `/api/resume/parse` | Recebe o PDF do currículo, retorna o perfil estruturado (skills, termos expandidos, resumo) |
| `POST` | `/api/jobs/search` | Recebe o perfil e a janela de tempo, retorna vagas deduplicadas das duas fontes |
| `POST` | `/api/tailor/preview` | Retorna a análise da vaga em JSON: score, keywords, faixa salarial e carta de apresentação — sem gerar PDF |
| `POST` | `/api/tailor/pdf` | Gera e retorna o currículo adaptado à vaga, em PDF |
| `POST` | `/api/tailor/cover-letter/pdf` | Gera e retorna a carta de apresentação da vaga, em PDF |

## Rodando localmente

**Pré-requisitos**: Java 17, Node 20+, chave gratuita da Adzuna e do Google Gemini.

### Backend

```bash
cd backend
```

Configure as variáveis de ambiente (via IntelliJ Run Configuration, ou exportando no shell):

```
ADZUNA_APP_ID=seu_app_id
ADZUNA_APP_KEY=sua_app_key
GEMINI_API_KEY=sua_chave_gemini
FRONTEND_ORIGIN=http://localhost:5173
```

Rode a classe principal (`JobMatchAiApplication`) pela IDE, ou:

```bash
./gradlew bootRun
```

### Frontend

```bash
cd frontend
cp .env.example .env
npm install
npm run dev
```

Acesse `http://localhost:5173`.

## Deploy

Backend e frontend foram deployados como serviços independentes, cada um no seu provedor (Render para o backend via Docker, Vercel para o frontend via build estático), sem acoplamento entre os dois ciclos de vida — o frontend consome o backend só via `VITE_API_BASE_URL`, configurável por ambiente.

## Como conseguir as chaves de API (todas gratuitas)

- **Adzuna:** crie uma conta gratuita em https://developer.adzuna.com/ e gere um
  `app_id` + `app_key`. Free tier tem limite diário de chamadas — suficiente para uso
  pessoal do projeto.
- **Google Gemini:** crie uma chave gratuita em https://aistudio.google.com/apikey
  (não pede cartão de crédito). A camada free cobre os modelos Flash/Flash-Lite com
  limite de requisições por minuto e por dia — suficiente pra uso pessoal contínuo.

## Possíveis evoluções

- Persistência de histórico (buscas anteriores, currículos e cartas já gerados por vaga)
- Cache do resultado de tailoring por par currículo+vaga, evitando recalcular ao clicar em "analisar", "baixar currículo" e "baixar carta" separadamente para a mesma vaga
- Autenticação, caso o projeto deixe de ser single-user
- Exportação do currículo adaptado também em `.docx`, além de PDF

## Limitações conhecidas

- **Render free tier "dorme"**: se o backend ficar 15 minutos sem receber requisições,
  ele hiberna e a primeira chamada seguinte demora ~30-60s pra "acordar". É normal —
  não é bug.
- **Limites da Gemini free tier**: poucas requisições por minuto/dia. Se aparecer erro
  de "muitas requisições", é só esperar um pouco.
- O agregador **ApiBR Vagas** é um serviço comunitário; o schema de resposta dele pode
  mudar sem aviso. O parsing no `ApiBrJobsClient` foi feito de forma defensiva (ignora
  campos ausentes), mas vale conferir o formato atual em `apibr.com/ui/vagas` antes de
  depender 100% dele em produção.

---0000

## 👨‍💻 Autor

**Antonio Kerr**

- [LinkedIn](https://www.linkedin.com/in/antoniokerr/)
- [GitHub](https://github.com/tonykerr07)