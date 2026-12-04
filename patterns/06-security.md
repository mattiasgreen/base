# 06 — Security: Secure by Design, OWASP ASVS & Supply Chain

Grounded in **Dan Bergh Johnsson, Daniel Deogun & Daniel Sawano** (*Secure by Design*), **OWASP ASVS**, and **Adam Shostack** (*Threat Modeling / STRIDE*).

---

## 1. Domain Primitives (*Secure by Design*)

The security twin of *Domain Modeling Made Functional*: **never pass raw primitive strings across trust boundaries** (`filePath`, `url`, `email`, `tenantId`, `sql`, `commandArg`).

- **Parse, Don't Validate at the Trust Boundary:** Every Driving Adapter (`cli/`, `web/`, `api/`) parses untrusted external input into validated **Domain Primitives** that enforce invariants on construction:
  - Strict allowlists over denylists.
  - Explicit length, size, and cardinality bounds.
  - Canonical path containment (resolve/normalize paths and assert `startsWith(allowedRoot)` before any filesystem access).
- Once a value is constructed as a Domain Primitive, `core/` trusts its invariants unconditionally.

---

## 2. Type-Level Confidentiality (`Secret<T>` & `Pii<T>`)

Make accidental leakage of secrets or raw PII **structurally impossible**:

- **`Secret<T>`:** Wraps passwords, API keys, tokens, private keys, and session credentials directly in the domain model.
  - Default string representation (`toString` / debug / JSON serialization) **always** outputs `"[REDACTED]"`.
  - Exposes raw value only via an explicit `.reveal()` method, mechanically banned from logging, error-reporting, and diagnostic packages.
- **`Pii<T>`:** Wraps personally identifiable information (email, name, IP, account number, SSN).
  - Default string representation outputs a deterministic masked or salted-hash form (e.g., `m***@e***.com` or `[PII:8f3a1c2b]`) so logs remain correlatable without exposing raw PII.
- **Mechanical Guardrail:** Architecture tests flag raw string fields in `core/` matching sensitive names (`*secret*`, `*token*`, `*password*`, `*apiKey*`, `*ssn*`, `*email*`) unless wrapped in `Secret<T>` or `Pii<T>`.

---

## 3. Authentication, Authorization & Boundary Hardening (OWASP ASVS)

- **Default Deny & Explicit AuthZ in `shell/`:** Every privileged operation checks authorization explicitly at the application shell boundary — never rely solely on UI hiding or implicit trust.
- **Least Privilege:** Run processes, database roles, tokens, and CI runners with minimal required permissions.
- **Localhost & Browser Mutation Protection:**
  - Local developer web UIs bind strictly to loopback (`127.0.0.1`), never `0.0.0.0` by default.
  - Validate `Origin` and `Host` headers on all state-mutating requests (`POST`, `PUT`, `PATCH`, `DELETE`) to prevent CSRF and DNS-rebinding attacks.
- **Browser Output & Header Defenses:**
  - Context-aware output encoding (`textContent` by default; mandatory `escapeHtml` when rendering HTML).
  - Strict **Content-Security-Policy (CSP)** (`default-src 'self'`, no `'unsafe-inline'` scripts), `X-Content-Type-Options: nosniff`, `Referrer-Policy: no-referrer` (or `strict-origin-when-cross-origin`), and `HttpOnly` / `Secure` / `SameSite` cookies.

---

## 4. Cryptography, Secrets & Zero-Credential-Inspection

- **Standard Primitives Only:** Use vetted standard-library / platform cryptography (AEAD such as AES-GCM, SHA-256/512, CSPRNG, Argon2/PBKDF2/scrypt for passwords). Never invent custom crypto or use broken hashes (MD5/SHA-1) for security.
- **Zero Hardcoded Secrets:** Enforce secret scanning (e.g., Gitleaks) in pre-commit and CI.
- **Agent Zero-Credential-Inspection Policy:** Coding agents must never inspect, dump, or extract user credentials, OS keychains, `~/.ssh`, `~/.netrc`, `~/.aws`, `~/.git-credentials`, or secret environment variables.

---

## 5. Supply Chain Security

- **Zero-Dependency Runtimes First:** Eliminating third-party runtime dependencies removes the majority of CVE churn and supply-chain attack surface by construction.
- **Verified Dev & Library Dependencies:** Pin dependency versions, verify artifact checksums/lockfiles where supported by the stack, run static security analyzers (SAST), and monitor CVEs continuously.

---

## 6. Lightweight Threat Modeling (STRIDE)

During specification (`/to-spec`), run a concise **STRIDE** pass whenever introducing a new network listener, authentication/authorization boundary, filesystem write, external integration, or persisted secret:

- **S**poofing · **T**ampering · **R**epudiation · **I**nformation Disclosure · **D**enial of Service · **E**levation of Privilege

Record non-obvious security trade-offs as ADRs.
