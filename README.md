# JobMatch AI

Ferramenta full-stack gratuita que lê um currículo em PDF, busca vagas ativas de
tecnologia (ampliando a busca além das palavras literais do currículo) e gera, para
cada vaga, um PDF de currículo adaptado e otimizado para ATS (Applicant Tracking System).

## Decisões de arquitetura

- **WebFlux (reativo) em vez de MVC tradicional no backend**: a maior parte do trabalho
  do serviço é I/O-bound (chamadas à Gemini, Adzuna e ApiBR em paralelo), então um
  modelo não-bloqueante evita segurar threads esperando resposta de terceiros.
- **Parsing defensivo para a ApiBR Vagas**: por ser um agregador comunitário sem contrato
  formal de API, o `ApiBrJobsClient`/`JobAggregationService` trata o payload como
  estruturalmente instável — qualquer campo ausente é descartado silenciosamente em vez
  de derrubar a busca inteira. A Adzuna, por ter contrato de API estável, é tratada com
  DTOs mais rígidos.
- **Estratégia de refinamento em duas passadas para o ATS**: em vez de aceitar a primeira
  resposta do modelo, o `ResumeTailoringService` compara o `matchScore` contra um limiar
  e reenvia ao modelo as palavras-chave que faltaram, pedindo incorporação apenas com
  base em experiência real do candidato — nunca invenção de fatos. Isso troca uma
  chamada extra de API por uma aderência mais realista ao ATS da vaga.
- **Stateless por design**: sem banco de dados nesta fase — cada busca e geração de PDF
  é recalculada sob demanda. Simplifica o deploy (sem migrations, sem gerenciamento de
  schema) às custas de não guardar histórico; é um trade-off aceitável para um MVP de
  portfólio, documentado como próximo passo caso o produto cresça.
- **Sem autenticação**: escopo definido como single-user; adicionar login seria overhead
  desnecessário para a proposta atual da ferramenta.

## Stack (só serviços com camada gratuita)

- **Backend:** Kotlin + Spring Boot (WebFlux para chamadas externas, PDFBox para leitura
  de currículo, iText7 para geração do PDF adaptado).
- **Frontend:** React + TypeScript + Vite.
- **IA generativa:** Google Gemini API (`gemini-2.5-flash` por padrão) — camada gratuita
  permanente, sem cartão de crédito, para expansão de busca, análise de currículo e
  geração de conteúdo adaptado à vaga.
- **Fontes de vagas:** Adzuna API (gratuita, mercado amplo, cobre Brasil) e ApiBR Vagas
  Aggregator (agregador comunitário gratuito de vagas dev, brasileiro e open source).
- **Hospedagem:** Render (backend, free tier) e Vercel (frontend, free tier).

## Estrutura

```
jobmatch-ai/
├── backend/    Kotlin + Spring Boot
└── frontend/   React + TypeScript + Vite
```

## Como rodar localmente

### Backend

```bash
cd backend
export ADZUNA_APP_ID=seu_app_id
export ADZUNA_APP_KEY=sua_app_key
export GEMINI_API_KEY=sua_api_key
./gradlew bootRun
```

> Se `gradlew` não existir ainda na sua máquina, rode `gradle wrapper` uma vez
> (com o Gradle instalado localmente ou pela IDE) para gerar `gradlew`,
> `gradlew.bat` e `gradle-wrapper.jar` — esses arquivos binários não vêm
> pré-gerados neste pacote.

O backend sobe em `http://localhost:8080`.

### Frontend

```bash
cd frontend
cp .env.example .env
npm install
npm run dev
```

O frontend sobe em `http://localhost:5173`.

## Deploy

### Backend → Render (free tier)

1. Suba o conteúdo da pasta `backend/` para um repositório Git.
2. No Render, crie um "Web Service" a partir do repositório, usando o `Dockerfile`
   incluído (o `render.yaml` já descreve o serviço, então o Render pode detectar
   automaticamente via "Blueprint"). Escolha o plano **Free**.
3. Configure as variáveis de ambiente no painel do Render:
   - `ADZUNA_APP_ID`
   - `ADZUNA_APP_KEY`
   - `GEMINI_API_KEY`
   - `GEMINI_MODEL` (opcional, padrão `gemini-2.5-flash`)
   - `FRONTEND_ORIGIN` (URL do seu frontend na Vercel, ex: `https://jobmatch-ai.vercel.app`)

### Frontend → Vercel (free tier)

1. Suba o conteúdo da pasta `frontend/` para um repositório Git (pode ser o mesmo repo,
   em pastas separadas, configurando o "Root Directory" da Vercel como `frontend`).
2. Framework preset: **Vite**.
3. Configure a variável de ambiente na Vercel:
   - `VITE_API_BASE_URL` = URL do backend no Render + `/api` (ex:
     `https://jobmatch-ai-backend.onrender.com/api`)

## Como conseguir as chaves de API (todas gratuitas)

- **Adzuna:** crie uma conta gratuita em https://developer.adzuna.com/ e gere um
  `app_id` + `app_key`. Free tier tem limite diário de chamadas — suficiente para uso
  pessoal do projeto.
- **Google Gemini:** crie uma chave gratuita em https://aistudio.google.com/apikey
  (não pede cartão de crédito). A camada free cobre os modelos Flash/Flash-Lite com
  limite de requisições por minuto e por dia — suficiente pra uso pessoal contínuo.

## Limitações conhecidas / próximos passos

- **Render free tier "dorme"**: se o backend ficar 15 minutos sem receber requisições,
  ele hiberna e a primeira chamada seguinte demora ~30-60s pra "acordar". É normal —
  não é bug.
- **Limites da Gemini free tier**: poucas requisições por minuto/dia. Se aparecer erro
  de "muitas requisições", é só esperar um pouco.
- O agregador **ApiBR Vagas** é um serviço comunitário; o schema de resposta dele pode
  mudar sem aviso. O parsing no `ApiBrJobsClient` foi feito de forma defensiva (ignora
  campos ausentes), mas vale conferir o formato atual em `apibr.com/ui/vagas` antes de
  depender 100% dele em produção.
- O score de aderência ATS (`matchScore`) é uma estimativa gerada pela IA a partir do
  texto da vaga e do currículo — o sistema tenta refinar automaticamente uma vez quando
  o score fica abaixo de 95%, mas não há garantia matemática de atingir esse número em
  todos os casos, já que isso depende da aderência real entre o perfil do candidato e a
  vaga.
- Não há persistência em banco de dados nesta versão (MVP stateless) — cada busca e
  geração de PDF é feita sob demanda.
- Não há autenticação de usuário nesta versão — é um projeto single-user por design.
