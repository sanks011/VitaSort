# VitaSort

**Automatic vital-sign-based queue prioritisation for OpenMRS using NEWS2.**

> An OpenMRS hackathon submission — Clinical Track.

---

## What is this?

OpenMRS's [queue module](https://github.com/openmrs/openmrs-module-queue) has a `SortWeightGenerator` extension point that lets you plug in a custom algorithm for deciding the order patients appear in a service queue. The two built-in implementations are:

- **FIFO** — pure first-come-first-served
- **Priority** — sorts by a static priority label a staff member picks from a dropdown

**Neither one ever looks at the patient's actual vital signs.**

VitaSort is a third implementation. It reads a patient's most recent vitals (stored in OpenMRS as Observations), scores them using **NEWS2 (National Early Warning Score 2)** — a published, clinically validated early warning algorithm — and uses that score to set the queue order. A patient whose oxygen saturation is quietly dropping automatically moves to the top of the queue without a nurse needing to notice and manually re-prioritise them.

---

## Architecture

```
OpenMRS Backend (same JVM)
│
├── openmrs-module-queue  ←  provides SortWeightGenerator interface
│
└── vitasort (this module)
    ├── VitaSortWeightGenerator  ←  @Component("vitaSortWeightGenerator")
    │   └── reads Obs via Context.getObsService() (no REST/FHIR)
    └── NewsTwoScorer            ←  pure Java, no framework dependencies
        └── computes NEWS2 from vital bundles
```

**Zero external calls.** Reads patient data via OpenMRS's own internal Java service APIs (server-side, same JVM). 100% offline. No GPU, no cloud, no additional infrastructure.

**Activated via one global property:** `queue.sortWeightGenerator = vitaSortWeightGenerator`

**Deactivated instantly** by clearing that property — instant fallback to existing queue behaviour.

---

## NEWS2 Scoring

NEWS2 (National Early Warning Score 2) is published by the Royal College of Physicians and is widely used in NHS and other healthcare settings.

| Parameter | Score 0 | Score 1 | Score 2 | Score 3 |
|-----------|---------|---------|---------|---------|
| Respiratory rate (br/min) | 12–20 | 9–11 | 21–24 | ≤8 or ≥25 |
| SpO2 (%) | ≥96 | 94–95 | 92–93 | ≤91 |
| Supplemental O2 | No | — | Yes | — |
| Systolic BP (mmHg) | 111–219 | 101–110 | 91–100 | ≤90 or ≥220 |
| Heart rate (bpm) | 51–90 | 41–50 or 91–110 | 111–130 | ≤40 or ≥131 |
| Temperature (°C) | 36.1–38.0 | 35.1–36.0 or 38.1–39.0 | ≥39.1 | ≤35.0 |
| Consciousness | Alert | — | — | CVPU (any non-alert) |

**Total score:** 0–20+. Higher = higher clinical risk = higher queue priority.

Risk thresholds:
- **0–4**: Low risk
- **5–6**: Medium risk  
- **7+**: High risk — consider urgent clinical review

---

## Module Structure

```
vitasort/
├── pom.xml                           (parent)
├── api/
│   ├── pom.xml
│   └── src/
│       ├── main/java/org/openmrs/module/vitasort/
│       │   ├── VitaSortWeightGenerator.java   ← Spring bean, OpenMRS integration
│       │   ├── NewsTwoScorer.java              ← NEWS2 algorithm (pure Java)
│       │   └── StandaloneDemo.java             ← console demo (no OpenMRS needed)
│       └── test/java/org/openmrs/module/vitasort/
│           └── NewsTwoScorerTest.java          ← JUnit tests
└── omod/
    ├── pom.xml
    └── src/main/resources/
        ├── config.xml                          ← OpenMRS module descriptor
        └── moduleApplicationContext.xml        ← Spring bean declaration
```

---

## Setup

### Prerequisites

- Docker + Docker Compose
- Java JDK 11 or 17
- Maven 3.6+

### 1. Start OpenMRS

```bash
cd openmrs-instance
docker compose pull
docker compose up -d
# Wait 5–15 min for first-time DB init
```

Visit `http://localhost/openmrs` — login: `admin` / `Admin123`

### 2. Build the module

```bash
cd vitasort
mvn clean install
```

Output: `omod/target/vitasort-1.0.0-SNAPSHOT.omod`

### 3. Deploy

1. `http://localhost/openmrs/admin/modules/module.list`
2. "Add or Upgrade Module" → upload the `.omod` file
3. Set global property: `queue.sortWeightGenerator = vitaSortWeightGenerator`

### 4. Run standalone demo (no OpenMRS needed)

```bash
cd vitasort
mvn exec:java -pl api -Dexec.mainClass="org.openmrs.module.vitasort.StandaloneDemo"
```

---

## Tests

```bash
cd vitasort
mvn test
```

All NEWS2 sub-score thresholds are independently tested in `NewsTwoScorerTest.java`.

---

## Why this matters

- **Zero new infrastructure** — works in existing OpenMRS deployments, critical for resource-constrained settings
- **Explainable** — every sub-score is visible and auditable (not a black box)
- **Safe to roll out** — one property toggle, instant rollback
- **Addresses a named community gap** — the queue module's own maintainers built this extension point explicitly for this purpose

---

## License

Mozilla Public License 2.0 with Healthcare Disclaimer — matching OpenMRS's own license.

See [LICENSE](LICENSE) for full text.

---

## References

- Royal College of Physicians. National Early Warning Score (NEWS) 2. London: RCP, 2017.
- OpenMRS Queue Module: https://github.com/openmrs/openmrs-module-queue
- OpenMRS Reference Application: https://github.com/openmrs/openmrs-distro-referenceapplication
