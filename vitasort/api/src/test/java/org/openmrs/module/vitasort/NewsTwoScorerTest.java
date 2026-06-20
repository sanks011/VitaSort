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

import org.junit.Test;
import static org.junit.Assert.*;

/**
 * Unit tests for NewsTwoScorer. These tests verify the NEWS2 sub-score thresholds against the
 * official Royal College of Physicians NEWS2 scoring table. They run without any OpenMRS context —
 * pure Java, fully offline.
 */
public class NewsTwoScorerTest {
	
	// -------------------------------------------------------------------
	// Respiratory Rate
	// -------------------------------------------------------------------
	
	@Test
	public void testRR_criticalLow() {
		assertEquals(3, NewsTwoScorer.scoreRespiratoryRate(6.0));
		assertEquals(3, NewsTwoScorer.scoreRespiratoryRate(8.0));
	}
	
	@Test
	public void testRR_low() {
		assertEquals(1, NewsTwoScorer.scoreRespiratoryRate(9.0));
		assertEquals(1, NewsTwoScorer.scoreRespiratoryRate(11.0));
	}
	
	@Test
	public void testRR_normal() {
		assertEquals(0, NewsTwoScorer.scoreRespiratoryRate(12.0));
		assertEquals(0, NewsTwoScorer.scoreRespiratoryRate(16.0));
		assertEquals(0, NewsTwoScorer.scoreRespiratoryRate(20.0));
	}
	
	@Test
	public void testRR_high() {
		assertEquals(2, NewsTwoScorer.scoreRespiratoryRate(21.0));
		assertEquals(2, NewsTwoScorer.scoreRespiratoryRate(24.0));
	}
	
	@Test
	public void testRR_veryHigh() {
		assertEquals(3, NewsTwoScorer.scoreRespiratoryRate(25.0));
		assertEquals(3, NewsTwoScorer.scoreRespiratoryRate(35.0));
	}
	
	@Test
	public void testRR_null() {
		assertEquals(0, NewsTwoScorer.scoreRespiratoryRate(null));
	}
	
	// -------------------------------------------------------------------
	// SpO2
	// -------------------------------------------------------------------
	
	@Test
	public void testSpO2_critical() {
		assertEquals(3, NewsTwoScorer.scoreSpO2(88.0, false));
		assertEquals(3, NewsTwoScorer.scoreSpO2(91.0, false));
	}
	
	@Test
	public void testSpO2_low() {
		assertEquals(2, NewsTwoScorer.scoreSpO2(92.0, false));
		assertEquals(2, NewsTwoScorer.scoreSpO2(93.0, false));
	}
	
	@Test
	public void testSpO2_borderline() {
		assertEquals(1, NewsTwoScorer.scoreSpO2(94.0, false));
		assertEquals(1, NewsTwoScorer.scoreSpO2(95.0, false));
	}
	
	@Test
	public void testSpO2_normal() {
		assertEquals(0, NewsTwoScorer.scoreSpO2(96.0, false));
		assertEquals(0, NewsTwoScorer.scoreSpO2(99.0, false));
	}
	
	@Test
	public void testSpO2_null() {
		assertEquals(0, NewsTwoScorer.scoreSpO2(null, false));
	}
	
	// -------------------------------------------------------------------
	// Supplemental O2
	// -------------------------------------------------------------------
	
	@Test
	public void testSupplementalO2_bonus() {
		assertEquals(2, NewsTwoScorer.scoreSupplementalO2(true));
		assertEquals(0, NewsTwoScorer.scoreSupplementalO2(false));
	}
	
	// -------------------------------------------------------------------
	// Systolic BP
	// -------------------------------------------------------------------
	
	@Test
	public void testSBP_criticalLow() {
		assertEquals(3, NewsTwoScorer.scoreSystolicBp(70.0));
		assertEquals(3, NewsTwoScorer.scoreSystolicBp(90.0));
	}
	
	@Test
	public void testSBP_low() {
		assertEquals(2, NewsTwoScorer.scoreSystolicBp(91.0));
		assertEquals(2, NewsTwoScorer.scoreSystolicBp(100.0));
	}
	
	@Test
	public void testSBP_borderline() {
		assertEquals(1, NewsTwoScorer.scoreSystolicBp(101.0));
		assertEquals(1, NewsTwoScorer.scoreSystolicBp(110.0));
	}
	
	@Test
	public void testSBP_normal() {
		assertEquals(0, NewsTwoScorer.scoreSystolicBp(120.0));
		assertEquals(0, NewsTwoScorer.scoreSystolicBp(219.0));
	}
	
	@Test
	public void testSBP_criticalHigh() {
		assertEquals(3, NewsTwoScorer.scoreSystolicBp(220.0));
		assertEquals(3, NewsTwoScorer.scoreSystolicBp(250.0));
	}
	
	@Test
	public void testSBP_null() {
		assertEquals(0, NewsTwoScorer.scoreSystolicBp(null));
	}
	
	// -------------------------------------------------------------------
	// Heart Rate
	// -------------------------------------------------------------------
	
	@Test
	public void testHR_criticalLow() {
		assertEquals(3, NewsTwoScorer.scoreHeartRate(30.0));
		assertEquals(3, NewsTwoScorer.scoreHeartRate(40.0));
	}
	
	@Test
	public void testHR_low() {
		assertEquals(1, NewsTwoScorer.scoreHeartRate(41.0));
		assertEquals(1, NewsTwoScorer.scoreHeartRate(50.0));
	}
	
	@Test
	public void testHR_normal() {
		assertEquals(0, NewsTwoScorer.scoreHeartRate(51.0));
		assertEquals(0, NewsTwoScorer.scoreHeartRate(90.0));
	}
	
	@Test
	public void testHR_mildlyHigh() {
		assertEquals(1, NewsTwoScorer.scoreHeartRate(91.0));
		assertEquals(1, NewsTwoScorer.scoreHeartRate(110.0));
	}
	
	@Test
	public void testHR_high() {
		assertEquals(2, NewsTwoScorer.scoreHeartRate(111.0));
		assertEquals(2, NewsTwoScorer.scoreHeartRate(130.0));
	}
	
	@Test
	public void testHR_criticalHigh() {
		assertEquals(3, NewsTwoScorer.scoreHeartRate(131.0));
		assertEquals(3, NewsTwoScorer.scoreHeartRate(180.0));
	}
	
	@Test
	public void testHR_null() {
		assertEquals(0, NewsTwoScorer.scoreHeartRate(null));
	}
	
	// -------------------------------------------------------------------
	// Temperature
	// -------------------------------------------------------------------
	
	@Test
	public void testTemp_criticalLow() {
		assertEquals(3, NewsTwoScorer.scoreTemperature(34.0));
		assertEquals(3, NewsTwoScorer.scoreTemperature(35.0));
	}
	
	@Test
	public void testTemp_low() {
		assertEquals(1, NewsTwoScorer.scoreTemperature(35.5));
		assertEquals(1, NewsTwoScorer.scoreTemperature(36.0));
	}
	
	@Test
	public void testTemp_normal() {
		assertEquals(0, NewsTwoScorer.scoreTemperature(36.5));
		assertEquals(0, NewsTwoScorer.scoreTemperature(38.0));
	}
	
	@Test
	public void testTemp_mildlyHigh() {
		assertEquals(1, NewsTwoScorer.scoreTemperature(38.5));
		assertEquals(1, NewsTwoScorer.scoreTemperature(39.0));
	}
	
	@Test
	public void testTemp_high() {
		assertEquals(2, NewsTwoScorer.scoreTemperature(39.5));
		assertEquals(2, NewsTwoScorer.scoreTemperature(41.0));
	}
	
	@Test
	public void testTemp_null() {
		assertEquals(0, NewsTwoScorer.scoreTemperature(null));
	}
	
	// -------------------------------------------------------------------
	// Consciousness
	// -------------------------------------------------------------------
	
	@Test
	public void testConsciousness_alert() {
		assertEquals(0, NewsTwoScorer.scoreConsciousness("Alert"));
		assertEquals(0, NewsTwoScorer.scoreConsciousness("ALERT"));
	}
	
	@Test
	public void testConsciousness_confused() {
		assertEquals(3, NewsTwoScorer.scoreConsciousness("Confused"));
		assertEquals(3, NewsTwoScorer.scoreConsciousness("New confusion"));
	}
	
	@Test
	public void testConsciousness_voice() {
		assertEquals(3, NewsTwoScorer.scoreConsciousness("Voice"));
		assertEquals(3, NewsTwoScorer.scoreConsciousness("Responds to voice"));
	}
	
	@Test
	public void testConsciousness_pain() {
		assertEquals(3, NewsTwoScorer.scoreConsciousness("Pain"));
		assertEquals(3, NewsTwoScorer.scoreConsciousness("Responds to pain"));
	}
	
	@Test
	public void testConsciousness_unresponsive() {
		assertEquals(3, NewsTwoScorer.scoreConsciousness("Unresponsive"));
	}
	
	@Test
	public void testConsciousness_null() {
		assertEquals(0, NewsTwoScorer.scoreConsciousness(null));
	}
	
	// -------------------------------------------------------------------
	// End-to-end scoring scenarios
	// -------------------------------------------------------------------
	
	@Test
	public void testScore_healthyPatient() {
		NewsTwoScorer.VitalsBundle v = new NewsTwoScorer.VitalsBundle();
		v.respiratoryRate = 16.0;
		v.spo2 = 98.0;
		v.onSupplementalO2 = false;
		v.systolicBp = 120.0;
		v.heartRate = 72.0;
		v.temperatureCelsius = 37.0;
		v.consciousnessCode = "Alert";
		assertEquals(0, NewsTwoScorer.score(v));
	}
	
	@Test
	public void testScore_criticalPatient_lowSpO2() {
		// SpO2=88 → 3, supplemental O2=true → 2, rest normal → 0 each
		// Total expected = 5
		NewsTwoScorer.VitalsBundle v = new NewsTwoScorer.VitalsBundle();
		v.respiratoryRate = 16.0;
		v.spo2 = 88.0;
		v.onSupplementalO2 = true;
		v.systolicBp = 120.0;
		v.heartRate = 72.0;
		v.temperatureCelsius = 37.0;
		v.consciousnessCode = "Alert";
		assertEquals(5, NewsTwoScorer.score(v));
	}
	
	@Test
	public void testScore_highRiskMultiple() {
		// RR=8 → 3, SpO2=88 → 3, supplemental O2 → 2, SBP=85 → 3, HR=135 → 3,
		// Temp=34 → 3, Consciousness=Unresponsive → 3
		// Total = 3+3+2+3+3+3+3 = 20
		NewsTwoScorer.VitalsBundle v = new NewsTwoScorer.VitalsBundle();
		v.respiratoryRate = 8.0;
		v.spo2 = 88.0;
		v.onSupplementalO2 = true;
		v.systolicBp = 85.0;
		v.heartRate = 135.0;
		v.temperatureCelsius = 34.0;
		v.consciousnessCode = "Unresponsive";
		assertEquals(20, NewsTwoScorer.score(v));
	}
	
	@Test
	public void testScore_partialVitals_noOverestimate() {
		// Only SpO2 present. Should not be treated as high risk
		NewsTwoScorer.VitalsBundle v = new NewsTwoScorer.VitalsBundle();
		v.spo2 = 97.0;
		// all others null / default false
		assertEquals(0, NewsTwoScorer.score(v));
	}
	
	@Test
	public void testExplain_returnsNonEmpty() {
		NewsTwoScorer.VitalsBundle v = new NewsTwoScorer.VitalsBundle();
		v.respiratoryRate = 18.0;
		v.spo2 = 95.0;
		v.onSupplementalO2 = false;
		v.systolicBp = 115.0;
		v.heartRate = 80.0;
		v.temperatureCelsius = 37.2;
		v.consciousnessCode = "Alert";
		String explanation = NewsTwoScorer.explain(v);
		assertNotNull(explanation);
		assertTrue(explanation.contains("TOTAL"));
	}
}
