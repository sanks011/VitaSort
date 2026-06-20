/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
/*
 * VitaSort Standalone Demo
 * ========================
 * Run this class to demonstrate the NEWS2 scoring engine without needing
 * a running OpenMRS instance. This is the "fallback" path described in
 * Section 5 of instructions.md.
 *
 * Usage (after building with Maven or compiling manually):
 *   javac -cp . NewsTwoScorer.java StandaloneDemo.java
 *   java StandaloneDemo
 *
 * Or from Maven: mvn exec:java -Dexec.mainClass="org.openmrs.module.vitasort.StandaloneDemo"
 */
package org.openmrs.module.vitasort;

/**
 * StandaloneDemo Simulates 4 patients in a queue with different vital sign profiles and shows how
 * VitaSort's NEWS2-based scoring would reorder them, compared to FIFO. Patient names and scenarios
 * are chosen to be clearly explainable on camera during the hackathon video.
 */
public class StandaloneDemo {
	
	public static void main(String[] args) {
		System.out.println("=============================================================");
		System.out.println("  VitaSort — NEWS2-Based Queue Prioritisation Demo");
		System.out.println("  Hackathon Submission | OpenMRS Module | 2026");
		System.out.println("=============================================================\n");
		
		// --- Define 4 patients (simulate QueueEntry data) ---
		
		PatientScenario[] patients = { patient("Alice Banda", "Arrived 1st — Minor headache", 18.0, // RR normal
		    98.0, // SpO2 normal
		    false, // no supplemental O2
		    122.0, // SBP normal
		    74.0, // HR normal
		    37.1, // Temp normal
		    "Alert"),
		        
		        patient("Bob Chikwanda", "Arrived 2nd — Chest tightness", 22.0, // RR mildly elevated → 2
		            94.0, // SpO2 borderline → 1
		            false, 108.0, // SBP borderline low → 1
		            95.0, // HR mildly elevated → 1
		            37.5, // Temp normal
		            "Alert"),
		        
		        patient("Carol Dlamini", "Arrived 3rd — Shortness of breath, confusion", 26.0, // RR high → 3
		            88.0, // SpO2 critical → 3
		            true, // on supplemental O2 → 2
		            88.0, // SBP critical low → 3
		            130.0, // HR high → 2
		            38.5, // Temp mildly high → 1
		            "Confused"), // → 3
		        
		        patient("David Eze", "Arrived 4th — Paperwork for prescription", 14.0, // RR normal
		            99.0, // SpO2 normal
		            false, 130.0, // SBP normal
		            68.0, // HR normal
		            36.8, // Temp normal
		            "Alert") };
		
		// --- Score each patient ---
		System.out.println("ARRIVAL ORDER (before VitaSort):");
		System.out.println("─────────────────────────────────────────────────────────────");
		System.out.printf("%-4s %-20s %-12s  %s%n", "#", "Patient", "NEWS2 Score", "Reason");
		System.out.println("─────────────────────────────────────────────────────────────");
		for (int i = 0; i < patients.length; i++) {
			PatientScenario p = patients[i];
			int score = NewsTwoScorer.score(p.vitals);
			System.out.printf("%-4d %-20s %-12d  %s%n", (i + 1), p.name, score, p.description);
		}
		
		System.out.println();
		
		// --- Sort by NEWS2 score descending (higher score = higher priority) ---
		PatientScenario[] sorted = patients.clone();
		java.util.Arrays.sort(sorted,
		    (a, b) -> Integer.compare(NewsTwoScorer.score(b.vitals), NewsTwoScorer.score(a.vitals)));
		
		System.out.println("VITASORT ORDER (after NEWS2 scoring — highest risk first):");
		System.out.println("─────────────────────────────────────────────────────────────");
		System.out.printf("%-4s %-20s %-12s  %s%n", "Pos", "Patient", "NEWS2 Score", "Risk Level");
		System.out.println("─────────────────────────────────────────────────────────────");
		for (int i = 0; i < sorted.length; i++) {
			PatientScenario p = sorted[i];
			int score = NewsTwoScorer.score(p.vitals);
			System.out.printf("%-4d %-20s %-12d  %s%n", (i + 1), p.name, score, riskLevel(score));
		}
		
		System.out.println();
		
		// --- Print score breakdown for the highest-risk patient ---
		PatientScenario highestRisk = sorted[0];
		System.out.println("─────────────────────────────────────────────────────────────");
		System.out.println("DETAILED BREAKDOWN for " + highestRisk.name + " (highest risk):");
		System.out.println("─────────────────────────────────────────────────────────────");
		System.out.println(NewsTwoScorer.explain(highestRisk.vitals));
		
		System.out.println("─────────────────────────────────────────────────────────────");
		System.out.println("RESULT: Carol Dlamini (arrived 3rd, might have waited) moves");
		System.out.println("        to POSITION 1 automatically — no nurse re-prioritisation");
		System.out.println("        needed. This is the gap VitaSort fills.");
		System.out.println("─────────────────────────────────────────────────────────────");
	}
	
	// ---
	
	private static String riskLevel(int score) {
		if (score >= 7)
			return "HIGH RISK ⚠";
		if (score >= 5)
			return "Medium risk";
		if (score >= 1)
			return "Low-medium risk";
		return "Low risk";
	}
	
	static PatientScenario patient(String name, String desc, double rr, double spo2, boolean o2, double sbp, double hr,
	        double temp, String consciousness) {
		PatientScenario p = new PatientScenario();
		p.name = name;
		p.description = desc;
		p.vitals = new NewsTwoScorer.VitalsBundle();
		p.vitals.respiratoryRate = rr;
		p.vitals.spo2 = spo2;
		p.vitals.onSupplementalO2 = o2;
		p.vitals.systolicBp = sbp;
		p.vitals.heartRate = hr;
		p.vitals.temperatureCelsius = temp;
		p.vitals.consciousnessCode = consciousness;
		return p;
	}
	
	static class PatientScenario {
		
		String name;
		
		String description;
		
		NewsTwoScorer.VitalsBundle vitals;
	}
}
