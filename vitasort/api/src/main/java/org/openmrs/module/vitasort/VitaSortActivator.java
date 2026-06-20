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

import java.util.logging.Logger;

import org.openmrs.module.BaseModuleActivator;

/**
 * VitaSortActivator Required by the OpenMRS module system. Called when the module is started or
 * stopped. All real wiring is handled by Spring (VitaSortWeightGenerator is a @Component bean
 * registered via moduleApplicationContext.xml).
 */
public class VitaSortActivator extends BaseModuleActivator {
	
	private static final Logger log = Logger.getLogger(VitaSortActivator.class.getName());
	
	@Override
	public void started() {
		log.info("[VitaSort] Module started — NEWS2 queue prioritisation is active.");
	}
	
	@Override
	public void stopped() {
		log.info("[VitaSort] Module stopped.");
	}
}
