# Decision log

## 2026-10-12 — Local frontend and XLSX parsing

- The frontend is buildless HTML, CSS, and browser JavaScript because this was explicitly requested. Its API modules still keep HTTP access separate from UI behavior.
- Apache POI is the only capability dependency added beyond the Spring base stack. It is needed to support the required `.xlsx` batch upload alongside CSV.
- The existing `Base-BE` Maven wrapper and project base are retained. On 2026-10-19 the active backend was moved into `org.hit.chiikaiwabe` using the base project layer folders (`controller`, `service`, `repository`, `domain`, `security`, etc.). The duplicate `com.learnflow.backend` source tree was removed after a backup was made in `Base-BE/source-before-chiikaiwabe-integration.tar.gz`. API paths and payloads remain compatible with the frontend.
- MySQL 8.4 runs in Docker only for local development, following the user's database override. Flyway owns schema changes and Hibernate is always set to `validate`.
- MySQL has no `TIMESTAMPTZ` type, so time columns use `TIMESTAMP(6)`, the JDBC/session timezone is forced to UTC, and Java continues to map timestamps as `Instant`.

## 2026-10-19 — Clinical roles and revised scope

- Implemented configured sole admin, DOCTOR/PATIENT registration and admin approval, linked records, scoped history, and row-level batch outcomes directly in org.hit.chiikaiwabe.
- Kept missing clinical values unknown; the AI service owns imputation. Canonical wc/rc keys accept wbcc/rbcc aliases at input.
- Excluded SHAP/LIME and eGFR/CKD staging at the user's explicit request. No sex field was added beyond the user's 24-feature list.
- Added Flyway migrations rather than editing applied V1. H2 local demo/tests retain ddl-auto=validate; deployment remains MySQL.
- Frontend remains HTML/CSS/JavaScript. Tokens now use tab-scoped sessionStorage.

## 2026-10-19 — Rename to Renal Insight

- Renamed the active backend package from org.hit.chiikaiwabe to org.hit.renalinsight while retaining its layer structure.
- Entry point: org.hit.renalinsight.RenalInsightApplication. Maven artifact and Spring service name: renal-insight-backend.
- Frontend package name: renal-insight-frontend. Existing database migrations and API paths are unchanged.

## 2026-11-18 — Model inputs and runtime compatibility

- The backend exposes the configured input contract to the frontend and applies it to single and batch screening. The local profile uses the bundled 13-feature Random Forest. External pipelines can use the 24-feature contract.
- The AI service pins scikit-learn to the bundled artifact's version, 1.6.1. It requires measured inputs for the standalone classifier. Missing-value processing for 24 inputs belongs to the fitted pipeline.
- The backend includes Flyway's MySQL database module. Hibernate maps account enums to the existing MySQL `VARCHAR` columns.

## 2026-11-18 — Fixed 13-feature classifier contract

- FastAPI, Spring Boot, and the screening form use the 13 inputs from `new_model.csv`. Batch uploads also include the patient record ID.
- FastAPI returns the class from the model's native prediction. The application shows the classification label, submission time, and measurements.
- Existing Flyway migrations preserve historical data. The application reads and writes the 13 measurements used for current screening.
