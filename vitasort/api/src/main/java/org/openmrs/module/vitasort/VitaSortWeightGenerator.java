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

import java.util.Date;
import java.util.List;
import java.util.logging.Logger;

import org.openmrs.Concept;
import org.openmrs.Obs;
import org.openmrs.Patient;
import org.openmrs.api.ConceptService;
import org.openmrs.api.ObsService;
import org.openmrs.api.context.Context;
import org.openmrs.module.queue.api.sort.SortWeightGenerator;
import org.openmrs.module.queue.model.QueueEntry;
import org.springframework.stereotype.Component;

/**
 * VitaSortWeightGenerator A drop-in {@link SortWeightGenerator} implementation that scores a
 * patient's most recent vitals using the NEWS2 (National Early Warning Score 2) algorithm and maps
 * that score to a queue sort weight. Higher NEWS2 score → higher sort weight → patient appears
 * earlier in the queue. QueueEntries are ordered by sortWeight DESCENDING, so this mapping is
 * correct. The module reads data entirely through OpenMRS internal Java service APIs — no REST
 * calls, no FHIR calls, no external network traffic. This means it works 100% offline. Graceful
 * degradation: if vitals are missing or stale (older than {@code STALE_HOURS}), a neutral weight of
 * 0.0 is returned. This never crashes the queue renderer.
 */
@Component("vitaSortWeightGenerator")
public class VitaSortWeightGenerator implements SortWeightGenerator {
	
	private static final Logger log = Logger.getLogger(VitaSortWeightGenerator.class.getName());
	
	/**
	 * Observations older than this (in hours) are considered stale and ignored. A patient with only
	 * stale vitals receives a neutral weight, not a high one, to avoid falsely elevating someone whose
	 * vitals may now be normal.
	 */
	private static final int STALE_HOURS = 24;
	
	/**
	 * Neutral sort weight returned when vitals are absent or stale. This ensures the patient stays in
	 * normal queue order rather than jumping to top (which would be misleading) or bottom (unfair).
	 */
	private static final double NEUTRAL_WEIGHT = 0.0;
	
	// -------------------------------------------------------------------
	// OpenMRS concept names for vital sign observations.
	// These are the standard concept names used in the reference application.
	// Adjust to match whatever concept names exist in your deployment if needed.
	// -------------------------------------------------------------------
	private static final String CONCEPT_RESPIRATORY_RATE = "Respiratory rate";
	
	private static final String CONCEPT_SPO2 = "Arterial blood oxygen saturation (pulse oximetry)";
	
	private static final String CONCEPT_SUPPLEMENTAL_O2 = "Supplemental oxygen";
	
	private static final String CONCEPT_SYSTOLIC_BP = "Systolic blood pressure";
	
	private static final String CONCEPT_HEART_RATE = "Pulse";
	
	private static final String CONCEPT_TEMPERATURE = "Temperature (C)";
	
	// Consciousness is recorded as a coded concept in OpenMRS; we look for an obs
	// whose value concept name contains one of the ACVPU terms.
	private static final String CONCEPT_CONSCIOUSNESS = "Level of consciousness";
	
	// ------------------------------------------------------------------
	
	@Override
	public Double generateSortWeight(QueueEntry queueEntry) {
		if (queueEntry == null) {
			return NEUTRAL_WEIGHT;
		}
		
		Patient patient = queueEntry.getPatient();
		if (patient == null) {
			log.warning("[VitaSort] QueueEntry has no patient — returning neutral weight.");
			return NEUTRAL_WEIGHT;
		}
		
		try {
			ObsService obsService = Context.getObsService();
			ConceptService conceptService = Context.getConceptService();
			Date staleThreshold = hoursAgo(STALE_HOURS);
			
			// Fetch the most recent obs for each vital
			Double respiratoryRate = latestObsValue(obsService, conceptService, patient, CONCEPT_RESPIRATORY_RATE,
			    staleThreshold);
			Double spo2 = latestObsValue(obsService, conceptService, patient, CONCEPT_SPO2, staleThreshold);
			Double supplementalO2 = latestObsValue(obsService, conceptService, patient, CONCEPT_SUPPLEMENTAL_O2,
			    staleThreshold);
			Double systolicBp = latestObsValue(obsService, conceptService, patient, CONCEPT_SYSTOLIC_BP, staleThreshold);
			Double heartRate = latestObsValue(obsService, conceptService, patient, CONCEPT_HEART_RATE, staleThreshold);
			Double temperature = latestObsValue(obsService, conceptService, patient, CONCEPT_TEMPERATURE, staleThreshold);
			String consciousnessText = latestCodedObsValue(obsService, conceptService, patient, CONCEPT_CONSCIOUSNESS,
			    staleThreshold);
			
			// If ALL key vitals are missing, return neutral weight rather than score=0
			if (respiratoryRate == null && spo2 == null && systolicBp == null && heartRate == null && temperature == null) {
				log.info("[VitaSort] No recent vitals found for patient " + patient.getPatientId()
				        + " — returning neutral weight.");
				return NEUTRAL_WEIGHT;
			}
			
			// Build the vitals bundle for the scorer
			NewsTwoScorer.VitalsBundle vitals = new NewsTwoScorer.VitalsBundle();
			vitals.respiratoryRate = respiratoryRate;
			vitals.spo2 = spo2;
			vitals.onSupplementalO2 = (supplementalO2 != null && supplementalO2 > 0.0);
			vitals.systolicBp = systolicBp;
			vitals.heartRate = heartRate;
			vitals.temperatureCelsius = temperature;
			vitals.consciousnessCode = consciousnessText;
			
			int news2Score = NewsTwoScorer.score(vitals);
			
			// Map: NEWS2 range 0–20+. Sort weight = score directly.
			// Higher score → higher weight → appears first (DESC order confirmed in queue module).
			double sortWeight = (double) news2Score;
			
			log.info(
			    "[VitaSort] Patient " + patient.getPatientId() + " NEWS2=" + news2Score + " → sortWeight=" + sortWeight);
			
			return sortWeight;
			
		}
		catch (Exception e) {
			// Safety net: NEVER crash the queue renderer. Log and return neutral.
			log.warning(
			    "[VitaSort] Exception computing sort weight for patient " + patient.getPatientId() + ": " + e.getMessage());
			return NEUTRAL_WEIGHT;
		}
	}
	
	// -------------------------------------------------------------------
	// Private helpers
	// -------------------------------------------------------------------
	
	/**
	 * Fetches the numeric value of the most recent non-voided Obs for a given concept name and patient,
	 * filtered to observations more recent than {@code after}.
	 *
	 * @return the numeric value, or {@code null} if no qualifying obs found
	 */
	private Double latestObsValue(ObsService obsService, ConceptService conceptService, Patient patient, String conceptName,
	        Date after) {
		Concept concept = conceptService.getConceptByName(conceptName);
		if (concept == null) {
			log.fine("[VitaSort] Concept not found: " + conceptName);
			return null;
		}
		List<Obs> obsList = obsService.getObservationsByPersonAndConcept(patient, concept);
		if (obsList == null || obsList.isEmpty()) {
			return null;
		}
		// obsList is already sorted most-recent-first by the service
		for (Obs obs : obsList) {
			if (!obs.getVoided() && obs.getObsDatetime() != null && obs.getObsDatetime().after(after)
			        && obs.getValueNumeric() != null) {
				return obs.getValueNumeric();
			}
		}
		return null;
	}
	
	/**
	 * Fetches the coded/text value of the most recent non-voided Obs for a given concept name,
	 * returning the concept name of the value concept (or its name).
	 */
	private String latestCodedObsValue(ObsService obsService, ConceptService conceptService, Patient patient,
	        String conceptName, Date after) {
		Concept concept = conceptService.getConceptByName(conceptName);
		if (concept == null) {
			return null;
		}
		List<Obs> obsList = obsService.getObservationsByPersonAndConcept(patient, concept);
		if (obsList == null || obsList.isEmpty()) {
			return null;
		}
		for (Obs obs : obsList) {
			if (!obs.getVoided() && obs.getObsDatetime() != null && obs.getObsDatetime().after(after)) {
				if (obs.getValueCoded() != null && obs.getValueCoded().getName() != null) {
					return obs.getValueCoded().getName().getName();
				}
				if (obs.getValueText() != null) {
					return obs.getValueText();
				}
			}
		}
		return null;
	}
	
	/** Returns a Date that is {@code hours} hours in the past. */
	private Date hoursAgo(int hours) {
		return new Date(System.currentTimeMillis() - (long) hours * 3600000L);
	}
}
