# VitaSort — Build Instructions for Coding Agent

**Read this entire file before writing any code. Follow it in order. Do not skip the fallback sections — they exist because specific steps in this stack are known to fail intermittently, and you need a working demo by the end of today regardless.**

This file is the single source of truth for the project. If anything in here conflicts with your own assumptions about OpenMRS, follow this file — it was written after checking the actual current OpenMRS GitHub repos and the actual hackathon submission form, not from general training knowledge.

---

## 0. What we are building, in one paragraph

OpenMRS has a module called `openmrs-module-queue` that manages patient queues (who's waiting, in what order). It has a pluggable interface called `SortWeightGenerator` that decides the order patients appear in a queue. The two built-in implementations are dumb: one just preserves whatever order patients arrived in (FIFO), the other sorts by a static priority label a human picked from a dropdown (e.g. "Emergency" vs "Normal"). **Neither one looks at the patient's actual vital signs.** We are building a third implementation, `VitaSortWeightGenerator`, that reads a patient's most recent vitals (already stored in OpenMRS as Observations/"obs"), computes a clinical risk score using the NEWS2 early warning score algorithm, and uses that score to set the sort weight — so a patient whose vitals are deteriorating automatically moves up the queue without a nurse manually re-prioritizing them.

This plugs into OpenMRS via one official, documented extension point. No core OpenMRS code is touched. No external AI API is called. It runs 100% offline, inside the same Java process as OpenMRS itself.

**Deliverable by end of day:** a working OpenMRS instance running locally, our custom module installed and active, a 3–5 minute screen-recorded video showing it working, and the hackathon submission form filled out.

---

## 1. Prerequisites — install these first, in this order

Check each one. Do not proceed to step 2 until all of these are confirmed working.

1. **Docker + Docker Compose** — required to run OpenMRS itself.
   - Check: `docker --version` and `docker compose version`
   - If missing: install Docker Desktop (Mac/Windows) or Docker Engine + compose plugin (Linux).

2. **Java JDK 11 or 17** — required to compile the OpenMRS module.
   - Check: `java -version`
   - If missing: install via your package manager (e.g. `sdk install java 17.0.9-tem` via SDKMAN, or `apt install openjdk-17-jdk`).

3. **Maven 3.6+** — required to build the module jar (OMOD file).
   - Check: `mvn -version`
   - If missing: install via package manager or https://maven.apache.org/install.html

4. **Git** — to clone reference code if needed.
   - Check: `git --version`

5. **A screen recorder** — OBS Studio, QuickTime (Mac), or even the browser's built-in tab recorder. Decide now, don't scramble for it later.

**Do not attempt to use the OpenMRS SDK (`mvn openmrs-sdk:setup`) for this task.** It is a heavier, more interactive tool meant for long-term module development and it is known to have setup friction (interactive wizards, Maven settings.xml edits) that will burn hours we don't have. We are using plain Docker + a minimal standalone Maven module instead. This is a deliberate scope decision, not a shortcut taken out of ignorance — note this in the technical writeup if asked.

---

## 2. Spin up OpenMRS (target: under 30 minutes)

We use the official OpenMRS 3.x Reference Application Docker images. These are **pre-built images pulled from Docker Hub** — do NOT run `docker compose build` from source, because building the frontend image from source is a documented, recurring source of failures in this exact repo (npm/webpack build errors unrelated to anything we're doing). Pulling pre-built images avoids this entirely.

### 2.1 Get the compose file

```bash
mkdir -p ~/vitasort-project && cd ~/vitasort-project
mkdir openmrs-instance && cd openmrs-instance
curl -O https://raw.githubusercontent.com/openmrs/openmrs-distro-referenceapplication/main/docker-compose.yml
```

### 2.2 Start it using pre-built images only

```bash
docker compose pull
docker compose up -d
```

This starts three services: `db` (MySQL), `backend` (OpenMRS Java server, port 8080), `frontend` (O3 nginx, fronts the backend). First startup takes several minutes while the backend initializes the database schema and demo data — be patient, don't kill it early.

Check backend health:
```bash
docker compose logs -f backend
```
Wait until you see it report the webapp has started (look for Tomcat/Spring startup completion messages, no repeating errors). This can take 5–15 minutes on first run.

### 2.3 Confirm it's running

- Visit `http://localhost/openmrs` (this is the legacy admin UI, served by backend) — you should get a login page.
- Visit `http://localhost/openmrs/spa` (this is the O3 frontend) — you should get the modern UI login page.
- **Login credentials (default reference app demo data):** username `admin`, password `Admin123`

If login fails or the page won't load after 20+ minutes:
- Run `docker compose logs backend` and look for actual errors (not just info logs).
- Common fix: `docker compose down -v && docker compose up -d` (the `-v` wipes the volume and forces a clean re-init — only do this if the first attempt is actually broken, since it adds another 10+ minutes).

### 2.4 Confirm demo patients exist

In the O3 frontend (`http://localhost/openmrs/spa`), after logging in, navigate to a clinical location's Service Queues screen (in the left nav, look for "Service Queues" or similar — exact label may vary slightly by version). The reference app ships with demo patients. If the queue list is empty, you'll need to register 3–4 test patients and add them to a queue manually — that's fine, do this now so you have test data ready (see Section 5 for exactly what to set up).

---

## 3. Install the Queue module (if not already present)

The reference application **may or may not** include `openmrs-module-queue` by default depending on the exact version pulled. Check first before assuming you need to install it.

### 3.1 Check if it's already installed

Go to `http://localhost/openmrs/admin/modules/module.list` (legacy admin UI, logged in as admin). Look for "Queue" or "openmrs-queue" in the list of installed modules. If present and started, skip to Section 4.

### 3.2 If not present, install it manually

1. Download the latest queue module OMOD from the releases page: https://github.com/openmrs/openmrs-module-queue/releases — get the `.omod` file from the latest release (e.g. `queue-3.0.0.omod` or newer if available).
2. Go to `http://localhost/openmrs/admin/modules/module.list`, click "Add or Upgrade Module", upload the `.omod` file.
3. Start the module if it doesn't auto-start.
4. Restart the backend container if prompted: `docker compose restart backend`

### 3.3 Configure required global properties

The queue module requires three global properties to be set before it works (these reference Concept Sets — the reference app's demo data should already have suitable concepts, but verify):

Go to `http://localhost/openmrs/admin/maintenance/index.htm` → Manage Global Properties (or `/openmrs/admin/observations/globalProps.list`), and set:
- `queue.serviceConceptSetName` — a Concept Set name covering queue services
- `queue.statusConceptSetName` — a Concept Set name covering statuses (e.g. "Waiting for Service", "In Service")
- `queue.priorityConceptSetName` — a Concept Set name covering priorities (e.g. "Normal", "Emergency"), **ordered from lowest to highest priority** in the concept set membership

If these concept sets don't exist in your demo data, you will need to create them via the legacy admin UI (Dictionary → Concepts → create a new Concept Set, then add members in priority order). This is fiddly — budget 30–45 minutes if you have to create these from scratch. If the reference app's demo data already has something usable (it likely does, since the O3 service queues feature ships in the default distro), just point the global properties at the existing concept set names instead of creating new ones.

**Do not skip configuring these three properties** — the queue module will not function as a queue without them, and the demo will have nothing to show.

---

## 4. Build the VitaSort module

### 4.1 Why a standalone module, and what "interacting with OpenMRS" means here

This is a backend-only OpenMRS module (an OMOD), written in Java, that:
- Depends on `openmrs-module-queue` (so it has access to the `SortWeightGenerator` interface and `QueueEntry` class)
- Registers a Spring bean implementing that interface
- Reads `Obs` (vitals), `Patient` (for age), and `Condition` (active conditions) via OpenMRS's own internal Java service APIs (`ObsService`, `PatientService`, etc.) — **not** REST, **not** FHIR, because this code runs server-side, inside the same JVM as OpenMRS core. This is a deliberate and correct architecture choice: it means zero network calls, zero external dependencies, and zero added latency. State this explicitly in the submission form's "Technical Architecture" field — it's a selling point, not a limitation.
- Writes its computed score into `QueueEntry.sortWeight`
- The existing, unmodified O3 Service Queues frontend automatically displays the new order — because it's already querying queue entries sorted by `sortWeight`. **We do not touch any frontend code.**

### 4.2 Create the module skeleton

You can hand-roll this faster than using the Maven archetype wizard (which is interactive and slow). Create this directory structure:

```
vitasort/
├── pom.xml                  (parent)
├── api/
│   ├── pom.xml
│   └── src/main/java/org/openmrs/module/vitasort/
│       ├── VitaSortWeightGenerator.java
│       └── NewsTwoScorer.java
└── omod/
    ├── pom.xml
    └── src/main/resources/
        └── config.xml
```

This mirrors the standard two-module-per-OpenMRS-module pattern (`api` = Java logic, `omod` = the deployable packaging + Spring config + module descriptor). Use `openmrs-module-queue`'s own repo (https://github.com/openmrs/openmrs-module-queue) as your structural reference for `pom.xml` dependency versions and `config.xml` format — copy its parent POM's OpenMRS platform version and Maven coordinates conventions so your module is binary-compatible with the running server.

**Module id:** `vitasort`
**Group id:** `org.openmrs.module`
**Required platform version:** match whatever the queue module's `pom.xml` declares (check the file at the link above before hardcoding a version)

### 4.3 The core logic file: `VitaSortWeightGenerator.java`

Implement:

```java
package org.openmrs.module.vitasort;

import org.openmrs.module.queue.api.SortWeightGenerator;
import org.openmrs.module.queue.model.QueueEntry;
import org.springframework.stereotype.Component;

@Component("vitaSortWeightGenerator")
public class VitaSortWeightGenerator implements SortWeightGenerator {

    @Override
    public Double generateSortWeight(QueueEntry queueEntry) {
        // 1. Get the patient from queueEntry.getPatient()
        // 2. Fetch most recent Obs for: respiratory rate, SpO2, supplemental O2 use,
        //    systolic BP, heart rate, temperature, level of consciousness
        //    (use Context.getObsService().getObservations(...) filtered by concept and patient,
        //     sorted by obsDatetime descending, take most recent per concept)
        // 3. Pass these into NewsTwoScorer to get a 0-20+ integer risk score (see 4.4)
        // 4. Map risk score to sortWeight: HIGHER risk score = HIGHER sortWeight
        //    (confirm sort direction against the queue module's actual ordering —
        //     its README states sortWeight is ordered DESCENDING, so higher = higher priority = correct)
        // 5. If vitals are missing/stale (e.g. no obs in the last X hours), fall back
        //    gracefully: return a neutral weight, do NOT throw, do NOT crash the queue.
        //    A missing-data case must never break queue rendering — log a warning instead.
    }
}
```

**Confirm the exact interface method signature against the live source** before finalizing — view the actual file at `openmrs-module-queue/api/src/main/java/org/openmrs/module/queue/api/SortWeightGenerator.java` on GitHub (or in your local Maven dependency jar once you've added the dependency) and match it exactly. Do not guess the method name or return type. If it differs from `generateSortWeight(QueueEntry)`, use whatever the actual interface declares.

### 4.4 The scoring file: `NewsTwoScorer.java`

Implement NEWS2 (National Early Warning Score 2) — this is a real, published, widely-used clinical scoring system, not something invented for this hackathon. That matters for credibility in the demo and the impact statement. Standard NEWS2 parameters and thresholds (look up the official NEWS2 scoring table from a clinical reference to get exact threshold breakpoints — respiratory rate, SpO2 scale 1 vs scale 2, supplemental oxygen, temperature, systolic BP, heart rate, level of consciousness) and implement each as a 0–3 point sub-score, summed into a total. Keep this in its own class, separate from the OpenMRS integration class, so it's independently testable and so the scoring logic itself is transparent and explainable in the video (this also matters for the "explainable, not a black box" point in the impact statement).

**Do not call any external AI/LLM API for this scoring.** It must be a deterministic, auditable rule-based calculation. This is intentional: for a v1 clinical safety tool, an explainable rules engine is more appropriate and more honest than a black-box ML model trained on insufficient data, and it's also what keeps this 100% offline. If asked "where's the AI," the answer is: the intelligence is in applying a validated clinical algorithm automatically and in real time at the point of care, replacing manual nurse judgment calls under time pressure — that is the automation value, and it is honest framing, not a stretch.

### 4.5 `config.xml` (in `omod/src/main/resources/`)

This is the module descriptor OpenMRS reads to know what your module is and what it requires. Pattern it directly off `openmrs-module-queue`'s own `omod/src/main/resources/config.xml` (view that exact file in the queue module repo). Key things yours must declare:
- module id `vitasort`, package `org.openmrs.module.vitasort`
- a `<require_modules>` entry depending on the queue module's module id (check the queue module's own id string — likely `queue` — confirm in their config.xml) at a compatible minimum version
- the Spring bean component-scan covering `org.openmrs.module.vitasort`

### 4.6 Build it

```bash
cd vitasort
mvn clean install
```

This produces `omod/target/vitasort-1.0.0-SNAPSHOT.omod` (or similar — exact filename depends on version you set).

If the build fails on dependency resolution for `openmrs-module-queue`, you likely need to add the OpenMRS Maven repository to your `pom.xml` (`https://mavenrepo.openmrs.org/...` — check the exact repo URL in the queue module's own pom.xml/parent pom.xml and copy it) since the queue module's artifacts aren't on Maven Central.

### 4.7 Deploy it

1. Go to `http://localhost/openmrs/admin/modules/module.list`
2. "Add or Upgrade Module" → upload your `.omod` file
3. Start the module
4. `docker compose restart backend` if it doesn't pick up automatically

### 4.8 Activate it

Set the global property:
- Key: `queue.sortWeightGenerator`
- Value: `vitaSortWeightGenerator` (must exactly match the Spring bean name from the `@Component(...)` annotation in step 4.3)

---

## 5. Fallback plan — if the module won't deploy cleanly in time

**Decide by your halfway time checkpoint today whether you're on track. If the OMOD build/deploy is fighting you and you're burning more than ~3 hours on infrastructure alone, switch to this fallback rather than losing the whole day:**

Build and unit-test the `VitaSortWeightGenerator` + `NewsTwoScorer` logic as a **standalone Java/Maven project** (no OpenMRS server dependency at the build level beyond the queue module's API jar for the interface contract), with a small `main()` or JUnit test harness that:
1. Constructs a few fake `QueueEntry`-equivalent objects with sample vitals (hardcoded, mirroring real OpenMRS Obs shapes)
2. Runs them through the scorer
3. Prints the resulting sort order

Then for the video: show the real OpenMRS O3 queue UI with patients in default FIFO order (this part is 100% real and live), narrate "here is what the algorithm computes for each of these patients" while showing your scorer's console output side-by-side, and be explicit and honest in the video and in the submission form that the live runtime wiring into the queue module's Spring context was still in final integration as of submission, while the scoring engine itself is complete, tested, and ready to wire in. **Do not fake the OpenMRS screen recording to look like the live integration is working if it isn't** — judges in this community are developers themselves and will likely dig into the repo; honesty about exact integration status is both an ethical requirement and a credibility asset, since it shows engineering maturity rather than vaporware.

This fallback is still a legitimate, demoable, honest submission — it's just narrower in scope. Prefer the full live integration (Section 4) if at all possible; only fall back if time genuinely runs out.

---

## 6. Set up demo data for the video (do this regardless of which path above you took)

You need a queue with at least 3, ideally 4, patients, where the demo clearly shows a reordering event.

1. In O3, register (or use existing demo) patients. Suggest naming them clearly for the video, e.g. "Patient A", "Patient B", "Patient C" — or use whatever demo names already exist, just note them down so you can refer to them by name on camera.
2. Add all of them to the same service queue, in a simple arrival order, all with default/Normal priority — confirm in the queue screen that they show up in plain arrival order (this is your "before" state).
3. For ONE mid-queue or bottom-queue patient (not the first), record an Obs that should trigger a high NEWS2 score — the cleanest, most visually obvious one for a demo is low SpO2 (e.g. 88%, no supplemental O2) and/or low systolic BP. Enter this through the actual OpenMRS UI (vitals form) so the obs is real, not synthetic/injected via a script — the video should show this being entered live.
4. Refresh the queue screen. If the integration is live (Section 4 path), that patient should now appear at or near the top.
5. Keep this exact sequence reproducible — you'll run it again on camera.

---

## 7. The video — exact structure, exact talking points

**Hard requirement from the hackathon form: 3–5 minutes, must state the core problem, show a live demo, and show interaction with OpenMRS. Loom, YouTube, or Drive link.**

Script it to these beats. Do not improvise the opening — the problem framing is what gets you taken seriously in the first 30 seconds.

**0:00–0:40 — The problem**
State, plainly:
> "OpenMRS's queue module decides who gets seen next. Right now it has two ways to order a queue: pure first-come-first-served, or a static priority label a staff member picks from a dropdown. Neither one ever looks at the patient. A patient whose oxygen saturation is quietly dropping waits in exactly the same position as someone with a paper cut, unless a human happens to notice and manually re-prioritizes them. This is a known, named gap — a contributor flagged this exact problem on OpenMRS Talk a few months ago, and the queue module's own documentation describes this as an open extension point others are invited to fill."

(Optional, strengthens credibility: briefly show the Talk thread or the queue module README on screen for 2–3 seconds while saying this.)

**0:40–1:00 — What we built, one sentence**
> "VitaSort is a drop-in replacement sort algorithm for that exact extension point. It reads the patient's most recent vitals — already sitting in OpenMRS — scores them with NEWS2, a standard, published clinical early warning score, and re-orders the queue automatically. No new infrastructure, no external AI service, no change to the existing screen nurses already use."

**1:00–3:30 — Live demo**
Screen-record, in this order:
1. Show the queue with patients in plain order (point out it's FIFO/default priority).
2. Open the patient who's about to get the critical vitals — show their current position in the queue clearly (e.g. "3rd in line").
3. Enter the vitals through the real OpenMRS vitals form, live — e.g. SpO2 88%.
4. Go back to the queue screen, refresh, show the reorder happening — that patient is now at or near the top.
5. Briefly show *why* — your score breakdown (a log line, an admin debug view, or even just narrating the NEWS2 sub-scores out loud) so it's clear this is an explainable rule, not a black box guess.

**3:30–4:15 — How it's built (architecture, said out loud, matching what goes in the form)**
> "This is implemented as a single Spring bean that satisfies the queue module's `SortWeightGenerator` interface — an extension point the module's own maintainers built specifically for this. It's registered with one global property, `queue.sortWeightGenerator`. There's no REST call, no FHIR call, no external API — it reads patient data through OpenMRS's own internal services because it runs inside the same server process. That also means it runs 100% offline, with zero additional hardware beyond whatever's already running OpenMRS. If we disable it, the queue instantly falls back to the existing default behavior — there's no migration risk."

**4:15–4:50 — Why this matters / close**
> "This isn't a hypothetical — it directly answers a gap the community already named. It's small, safe to roll out, explainable to a clinician (not a black box), and needs zero new infrastructure in exactly the resource-constrained settings where OpenMRS is deployed most. We think this is one of the lowest-friction places to bring real clinical intelligence into an actual point-of-care workflow today."

Keep total runtime inside 5:00. Practice once before the final recording so you're not narrating live discovery of bugs.

---

## 8. Filling out the actual submission form

Use this exact language (adapt only where the fallback path in Section 5 was used — be honest about integration status if so):

**Project Name:** VitaSort

**Target Track:** 🩺 Clinical Track

**Technical Architecture (paste/adapt):**
> Implements the `SortWeightGenerator` interface defined by `openmrs-module-queue`, registered as a Spring bean and activated via the `queue.sortWeightGenerator` global property — zero changes to OpenMRS core or to the existing O3 frontend. Reads `Obs` (vitals), `Patient`, and `Condition` data through OpenMRS's internal Java service APIs (server-side, same JVM) — no REST or FHIR call required for core functionality. Computes a NEWS2 (National Early Warning Score 2) clinical risk score and maps it to `QueueEntry.sortWeight`. Repository: [your GitHub link]. License: open source, [match OpenMRS's own MPL 2.0 with Healthcare Disclaimer license — state this explicitly]. Distribution: standard OMOD file, installable through the existing OpenMRS module management UI.

**Infrastructure Requirements:**
> 100% Offline. No external AI/model API calls, no GPU, no internet dependency — runs entirely within the existing OpenMRS Java server process. Minimum hardware: identical to whatever already runs OpenMRS at a given facility; no additional infrastructure required.

**Community Impact Statement (max 250 words — draft, trim/adjust to fit and to match actual integration status):**
> The OpenMRS queue module's `SortWeightGenerator` interface was explicitly designed by its maintainers to support custom prioritization logic, but both built-in implementations are blind to the patient — one preserves arrival order, the other maps a static priority label to a number. Neither responds to a patient's actual clinical trajectory. This gap was independently named by a community contributor on OpenMRS Talk, who identified the exact same extension point.
>
> VitaSort fills that gap with a transparent, rules-based implementation: it scores patients using NEWS2, a published, clinically validated early warning score, and uses that score to drive queue order — automatically surfacing deteriorating patients without requiring a staff member to notice and manually intervene.
>
> Three properties make this realistic to adopt today, not just impressive in a demo: it requires zero new infrastructure (runs in-process, no external API, no GPU, no network dependency — critical for the low-connectivity settings where OpenMRS is deployed most); it is explainable rather than a black box (a NEWS2 sub-score breakdown can be shown to any clinician); and it is safe to roll out incrementally (toggled on/off via a single global property, with instant fallback to existing behavior).
>
> We see this as one of the lowest-friction ways to bring real clinical decision support into an actual point-of-care workflow that's already running in production deployments today.

(Trim to fit 250 words exactly before submitting — this draft is close but verify word count.)

---

## 9. Final checklist before submitting

- [ ] OpenMRS instance running, accessible, login works
- [ ] Queue module configured with all 3 required global properties
- [ ] VitaSort module built and deployed (or fallback path executed and clearly labeled as such)
- [ ] Demo data set up exactly as in Section 6, reproducible
- [ ] Video recorded, 3–5 minutes, uploaded to Loom/YouTube/Drive, link works and is NOT private/restricted
- [ ] GitHub repo for the module is public, has a README, has a license file
- [ ] Submission form filled out completely, all 5 sections, before the deadline
- [ ] Double-check the video link permissions one more time after upload — a broken link is the single most avoidable way to lose points

---

## 10. If something in this file turns out to be wrong

OpenMRS's actual current GitHub state may have shifted slightly from what's described here (module versions, exact UI labels, exact global property defaults). Where this file says "check the actual repo" or "confirm against the live source," do that — don't silently guess and don't silently skip. If a contradiction is severe enough to block progress, prioritize getting *something* live and demoable over perfectly matching every detail in this file. The goal is a working, honest, well-explained submission by the deadline — not literal adherence to this document at the cost of the deadline.
