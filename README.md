# Intelligent Payment Fraud Investigation & Dispute Resolution Agent

BFS capstone: an explainable, agentic assistant that helps a bank operations
analyst triage a disputed payment — collecting evidence through allow-listed
tools, retrieving the applicable synthetic policy via RAG, and recommending a
route. The final decision always stays with a human reviewer.

Built with **Spring Boot 3.5 + Spring AI 1.1 (ChatClient, prompts, memory,
structured output, VectorStore)** on Java 21, H2/JPA for persistence.

## Why this is agentic, not just a chatbot

`FraudCaseProcessor` implementations follow a plan → act → observe → reason
loop: the orchestrator plans the investigation, calls brokered tools
(transaction, customer-risk, device/geo, merchant, prior-disputes, policy
retrieval, SLA), observes structured results, then produces a
schema-validated recommendation. Every tool call is traced and every output
is validated against the contract before persistence.

## Prerequisites

- Java 21, Maven 3.8+
- **No API key required.** The default profile uses fully local,
  deterministic `ChatModel`/`EmbeddingModel` implementations so the entire
  workflow — LLM mode included — runs offline and reproducibly.
- Optional: `SPRING_AI_OPENAI_API_KEY` + `--spring.profiles.active=openai`
  to use a real model (see `src/main/resources/application-openai.yml`).

## Build, run, test

```bash
mvn clean verify          # build + all 20 tests (offline, deterministic)
mvn spring-boot:run       # or: java -jar target/fraud-investigation-agent-1.0.0.jar
```

Server: `http://localhost:8081` (8081 avoids a clash with a system Tomcat on
8080 — override with `--server.port=`). Health: `GET /actuator/health`.
H2 console: `/h2-console` (jdbc:h2:mem:fraudcase).

A minimal demo UI is served at `http://localhost:8081/` — case intake,
LLM/rules analysis, evidence/citation/trace inspection, case-scoped chat and
the human-review disposition. The UI is illustrative; the API below is the
authoritative contract.

## Demo walkthrough

```bash
# 1. Create the sample dispute case
curl -s -X POST localhost:8081/api/cases -H 'Content-Type: application/json' -d '{
  "channel":"CALL_CENTRE","customerRef":"CUST-9F2A","accountAgeBand":"OVER_2_YEARS",
  "statement":"I do not recognise two online purchases and I still have my card.",
  "consentToInvestigate":true,
  "transactions":[
    {"transactionId":"TXN-801","timestamp":"2026-12-20T14:32:00Z","amount":249.90,
     "currency":"USD","merchant":"MRC-STREAM-14","channel":"ECOMMERCE","status":"POSTED"},
    {"transactionId":"TXN-802","timestamp":"2026-12-20T14:34:00Z","amount":89.00,
     "currency":"USD","merchant":"MRC-STREAM-14","channel":"ECOMMERCE","status":"PENDING"}],
  "claim":{"recognisesMerchant":false,"cardPossession":true,
           "claimedIssue":"UNAUTHORISED","contactOutcome":"REACHED"}
}'
# -> {"caseId":"CASE-2026-00NN","state":"NEW"}

# 2. LLM-assisted analysis (evidence tools + RAG + structured output)
curl -s -X POST localhost:8081/api/cases/CASE-2026-00NN/analyze \
  -H 'Content-Type: application/json' -d '{"mode":"LLM"}'

# 3. Same case through deterministic rules — no model involved
curl -s -X POST localhost:8081/api/cases/CASE-2026-00NN/analyze \
  -H 'Content-Type: application/json' -d '{"mode":"RULES","force":true}'

# 4. Case-scoped follow-up chat (memory isolated per caseId)
curl -s -X POST localhost:8081/api/cases/CASE-2026-00NN/chat \
  -H 'Content-Type: application/json' -d '{"message":"why the fraud route?"}'

# 5. Human review — the reviewer owns the disposition
curl -s -X POST localhost:8081/api/cases/CASE-2026-00NN/review \
  -H 'Content-Type: application/json' \
  -d '{"disposition":"ACCEPT_ROUTE","reason":"signals agree","reviewerRef":"REV-07"}'

# 6. Inspect: full detail + append-only audit trail
curl -s localhost:8081/api/cases/CASE-2026-00NN
curl -s localhost:8081/api/cases/CASE-2026-00NN/audit

# 7. Knowledge pack inspection
curl -s -X POST localhost:8081/api/knowledge/ingest
curl -s "localhost:8081/api/knowledge/search?q=unrecognised+card-not-present+fraud"
```

## API surface

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/cases` | Create + validate a case (server-side `caseId`) |
| POST | `/api/cases/{id}/analyze` | Run `llm`/`rules` analysis; persists recommendation |
| GET | `/api/cases/{id}` | Case + evidence + traces + recommendation + reviews |
| GET | `/api/cases/{id}/audit` | Append-only audit events |
| POST | `/api/cases/{id}/chat` | Case-scoped follow-up (memory keyed by caseId) |
| POST | `/api/cases/{id}/review` | Record human disposition + reason |
| POST | `/api/knowledge/ingest` | (Re)ingest synthetic policy documents |
| GET | `/api/knowledge/search?q=` | Inspect retrieved chunks + scores |
| GET | `/actuator/health` | Health |

## Configuration

`src/main/resources/application.yml` — `capstone.*` keys control processor
mode (`llm|rules`), retrieval (`top-k`, `similarity-threshold`), the
deterministic tool seed, memory window and safety switches. The seed
`training-v118` makes the documented sample case produce strong fraud
signals — change it and all mock signals change deterministically.

## Design notes & guardrails

- **Two processors, one contract.** `RulesFraudCaseAgent` (deterministic,
  rule IDs recorded) and `SpringAiFraudCaseAgent` (ChatClient + prompt
  templates + local/OpenAI model) both implement `FraudCaseProcessor`.
  The digest of verified facts (`FactsDigest`) is the model's only input —
  the same facts the rules engine sees.
- **LLM fallback.** Invalid/malformed model output is retried (bounded,
  `capstone.max-model-attempts`), then a labelled deterministic fallback is
  persisted and audited (`ANALYSIS_FALLBACK`).
- **Tool safety.** All evidence tools are deterministic mocks derived from
  `SHA-256(seed | reference)`. No real banking calls; a `transactionId`
  containing `UNAVAILABLE`/`UNKNOWN` simulates lookup failure.
- **RAG.** Six synthetic policy documents (with documentId/version/owner
  headers) are chunked by section and embedded into `SimpleVectorStore`.
  Top-K + similarity-threshold; no chunks above threshold ⇒ manual review
  rather than invented procedure.
- **Memory.** `MessageWindowChatMemory` via `MessageChatMemoryAdvisor`,
  conversation id = `caseId`. Cross-case leakage is covered by a test.
- **No autonomy.** No card blocks, refunds, credits, reports or customer
  contact — `humanReviewRequired` is always true and enforced by validation.
- **Audit.** Append-only `audit_event` plus `tool_trace`, evidence items,
  recommendations (with model/prompt version and raw response), citations
  and human reviews.

## Layout

```
src/main/java/com/capstone/fraudcase/
  api/           controllers + DTOs + error contract
  domain/        states, enums, output contract, context, evidence
  application/   FraudCaseService, processors iface, audit, memory, validator
  agent/         RuleEvaluator, RulesFraudCaseAgent, SpringAiFraudCaseAgent,
                 EvidenceGatherer, local/ deterministic models
  tools/         EvidenceTools (mocks), ToolBroker (traced allow-list)
  knowledge/     PolicyKnowledgeService (ingest + retrieve + cite)
  persistence/   JPA entities + repositories
  config/        CapstoneProperties, AiConfig, KnowledgeBootstrap
src/main/resources/  prompts/, knowledge/*.md, application*.yml
src/test/java/       unit + integration + evaluation tests
```

## Limitations (lab scope)

- Local model mimics the structured contract using the same rules — it is a
  deterministic stand-in, not a reasoning engine; the `openai` profile swaps
  in a real model with identical plumbing.
- Hash-term embeddings provide real similarity ordering but are weaker than
  neural embeddings; thresholds are tuned accordingly.
- In-memory H2 + in-memory vector store + in-memory chat repository are
  prototype choices; persistence adapters (e.g. Chroma, JDBC chat memory)
  are documented extension points.
