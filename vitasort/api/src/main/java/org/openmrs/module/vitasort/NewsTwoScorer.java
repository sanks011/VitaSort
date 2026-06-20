/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.vitasort;

/**
 * NewsTwoScorer A deterministic, rules-based implementation of the NEWS2 (National Early Warning
 * Score 2) clinical scoring system. Reference: Royal College of Physicians. National Early Warning
 * Score (NEWS) 2. London: RCP, 2017.
 * https://www.rcplondon.ac.uk/projects/outputs/national-early-warning-score-news-2 NEWS2 scores six
 * physiological parameters on a 0–3 scale each, plus a 2-point bonus for any supplemental oxygen
 * use, giving a maximum theoretical score of 20. A score of 7+ indicates high clinical risk; 5–6
 * medium risk; 0–4 low risk. This class is intentionally kept separate from the OpenMRS integration
 * layer (VitaSortWeightGenerator) so it is independently unit-testable and so the scoring logic is
 * transparent and auditable without any framework dependency.
 */
public class NewsTwoScorer {
	
	// Private constructor — static utility class, do not instantiate.
	private NewsTwoScorer() {
	}
	
	// ------------------------------------------------------------------
	// Consciousness constants (ACVPU scale)
	// ------------------------------------------------------------------
	/** Prefix/keyword matching for ACVPU levels. */
	private static final String ALERT = "alert";
	
	private static final String CONFUSED = "confus"; // matches "confused", "confusion", "new confusion"
	
	private static final String VOICE = "voice";
	
	private static final String PAIN = "pain";
	
	private static final String UNRESPONSIVE = "unresponsive";
	
	// ------------------------------------------------------------------
	// Public API
	// ------------------------------------------------------------------
	
	/**
	 * Computes the NEWS2 score for the provided vitals bundle.
	 * <p>
	 * Any individual vital that is {@code null} contributes 0 to the sub-score (i.e., it is treated as
	 * normal rather than as worst-case), consistent with the principle that missing data should not
	 * falsely escalate a patient's priority. This is a deliberate design choice — it differs from some
	 * clinical guidelines that treat missing vitals as high-risk, but it is safer for a software system
	 * with incomplete data than the alternative of over-triggering.
	 * </p>
	 *
	 * @param vitals the patient's most recent vital signs
	 * @return integer NEWS2 score in the range 0–20 (or slightly above if multiple 3s)
	 */
	public static int score(VitalsBundle vitals) {
		int total = 0;
		total += scoreRespiratoryRate(vitals.respiratoryRate);
		total += scoreSpO2(vitals.spo2, vitals.onSupplementalO2);
		total += scoreSupplementalO2(vitals.onSupplementalO2);
		total += scoreSystolicBp(vitals.systolicBp);
		total += scoreHeartRate(vitals.heartRate);
		total += scoreTemperature(vitals.temperatureCelsius);
		total += scoreConsciousness(vitals.consciousnessCode);
		return total;
	}
	
	/**
	 * Returns a human-readable breakdown of each sub-score. Useful for logging, debug views, and
	 * explaining the score to clinicians.
	 */
	public static String explain(VitalsBundle vitals) {
		StringBuilder sb = new StringBuilder();
		sb.append("NEWS2 Score Breakdown:\n");
		sb.append(String.format("  Respiratory rate (%s breaths/min): %d\n", fmt(vitals.respiratoryRate),
		    scoreRespiratoryRate(vitals.respiratoryRate)));
		sb.append(String.format("  SpO2 (%s%%, supplementalO2=%b): %d\n", fmt(vitals.spo2), vitals.onSupplementalO2,
		    scoreSpO2(vitals.spo2, vitals.onSupplementalO2)));
		sb.append(String.format("  Supplemental O2 bonus (%b): %d\n", vitals.onSupplementalO2,
		    scoreSupplementalO2(vitals.onSupplementalO2)));
		sb.append(
		    String.format("  Systolic BP (%s mmHg): %d\n", fmt(vitals.systolicBp), scoreSystolicBp(vitals.systolicBp)));
		sb.append(String.format("  Heart rate (%s bpm): %d\n", fmt(vitals.heartRate), scoreHeartRate(vitals.heartRate)));
		sb.append(String.format("  Temperature (%s°C): %d\n", fmt(vitals.temperatureCelsius),
		    scoreTemperature(vitals.temperatureCelsius)));
		sb.append(String.format("  Consciousness (%s): %d\n", vitals.consciousnessCode,
		    scoreConsciousness(vitals.consciousnessCode)));
		sb.append(String.format("  TOTAL: %d\n", score(vitals)));
		return sb.toString();
	}
	
	// ------------------------------------------------------------------
	// Sub-score methods — each mirrors the official NEWS2 scoring table
	// ------------------------------------------------------------------
	
	/**
	 * Respiratory Rate sub-score (breaths per minute). <pre>
	 * ≤8        → 3
	 * 9–11      → 1
	 * 12–20     → 0  (normal)
	 * 21–24     → 2
	 * ≥25       → 3
	 * null      → 0  (treat as unknown/normal)
	 * </pre>
	 */
	static int scoreRespiratoryRate(Double rr) {
		if (rr == null)
			return 0;
		if (rr <= 8)
			return 3;
		if (rr <= 11)
			return 1;
		if (rr <= 20)
			return 0;
		if (rr <= 24)
			return 2;
		return 3; // ≥25
	}
	
	/**
	 * SpO2 sub-score. NEWS2 defines two scales: Scale 1 is for patients NOT known to have hypercapnic
	 * respiratory failure. Scale 2 (for COPD patients requiring O2) is not distinguishable without
	 * additional diagnostic context, so we use Scale 1 as the universal default. Scale 1: <pre>
	 * ≤91%     → 3
	 * 92–93%   → 2
	 * 94–95%   → 1
	 * ≥96%     → 0  (normal)
	 * null     → 0
	 * </pre>
	 */
	static int scoreSpO2(Double spo2, boolean onSupplementalO2) {
		// Scale 1 (default for all patients unless COPD/hypercapnic respiratory failure noted)
		if (spo2 == null)
			return 0;
		if (spo2 <= 91)
			return 3;
		if (spo2 <= 93)
			return 2;
		if (spo2 <= 95)
			return 1;
		return 0; // ≥96%
	}
	
	/**
	 * Supplemental oxygen bonus. Any supplemental oxygen use = +2 regardless of flow rate.
	 */
	static int scoreSupplementalO2(boolean onSupplementalO2) {
		return onSupplementalO2 ? 2 : 0;
	}
	
	/**
	 * Systolic Blood Pressure sub-score (mmHg). <pre>
	 * ≤90      → 3
	 * 91–100   → 2
	 * 101–110  → 1
	 * 111–219  → 0  (normal)
	 * ≥220     → 3
	 * null     → 0
	 * </pre>
	 */
	static int scoreSystolicBp(Double sbp) {
		if (sbp == null)
			return 0;
		if (sbp <= 90)
			return 3;
		if (sbp <= 100)
			return 2;
		if (sbp <= 110)
			return 1;
		if (sbp <= 219)
			return 0;
		return 3; // ≥220
	}
	
	/**
	 * Heart Rate sub-score (beats per minute). <pre>
	 * ≤40      → 3
	 * 41–50    → 1
	 * 51–90    → 0  (normal)
	 * 91–110   → 1
	 * 111–130  → 2
	 * ≥131     → 3
	 * null     → 0
	 * </pre>
	 */
	static int scoreHeartRate(Double hr) {
		if (hr == null)
			return 0;
		if (hr <= 40)
			return 3;
		if (hr <= 50)
			return 1;
		if (hr <= 90)
			return 0;
		if (hr <= 110)
			return 1;
		if (hr <= 130)
			return 2;
		return 3; // ≥131
	}
	
	/**
	 * Temperature sub-score (°C). <pre>
	 * ≤35.0    → 3
	 * 35.1–36.0→ 1
	 * 36.1–38.0→ 0  (normal)
	 * 38.1–39.0→ 1
	 * ≥39.1    → 2
	 * null     → 0
	 * </pre>
	 */
	static int scoreTemperature(Double tempC) {
		if (tempC == null)
			return 0;
		if (tempC <= 35.0)
			return 3;
		if (tempC <= 36.0)
			return 1;
		if (tempC <= 38.0)
			return 0;
		if (tempC <= 39.0)
			return 1;
		return 2; // ≥39.1
	}
	
	/**
	 * Level of consciousness sub-score (ACVPU scale). <pre>
	 * Alert                       → 0  (normal)
	 * Confused (new confusion)    → 3
	 * Voice                       → 3
	 * Pain                        → 3
	 * Unresponsive                → 3
	 * null / unknown              → 0
	 * </pre> NEWS2 awards 3 points for ANY deviation from Alert, including new confusion.
	 */
	static int scoreConsciousness(String consciousness) {
		if (consciousness == null)
			return 0;
		String lower = consciousness.toLowerCase();
		if (lower.contains(ALERT))
			return 0;
		if (lower.contains(CONFUSED) || lower.contains(VOICE) || lower.contains(PAIN) || lower.contains(UNRESPONSIVE)) {
			return 3;
		}
		// Unknown/unrecognised coded value — treat as alert (conservative)
		return 0;
	}
	
	// ------------------------------------------------------------------
	// Helper
	// ------------------------------------------------------------------
	private static String fmt(Double d) {
		return d == null ? "null" : String.format("%.1f", d);
	}
	
	// ------------------------------------------------------------------
	// Inner data class
	// ------------------------------------------------------------------
	
	/**
	 * Holds the patient's most recent vital sign readings, ready for scoring. Fields may be
	 * {@code null} if the corresponding obs was not found or was stale.
	 */
	public static class VitalsBundle {
		
		/** Breaths per minute */
		public Double respiratoryRate;
		
		/** Peripheral oxygen saturation (%) */
		public Double spo2;
		
		/** Whether the patient is receiving any supplemental oxygen */
		public boolean onSupplementalO2;
		
		/** Systolic blood pressure (mmHg) */
		public Double systolicBp;
		
		/** Heart rate / pulse (beats per minute) */
		public Double heartRate;
		
		/** Body temperature (°C) */
		public Double temperatureCelsius;
		
		/** ACVPU consciousness level (coded concept name or free text) */
		public String consciousnessCode;
	}
}
