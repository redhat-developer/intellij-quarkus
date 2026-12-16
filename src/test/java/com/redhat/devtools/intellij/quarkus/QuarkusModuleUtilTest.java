/*******************************************************************************
 * Copyright (c) 2021 Red Hat, Inc.
 * Distributed under license by Red Hat, Inc. All rights reserved.
 * This program is made available under the terms of the
 * Eclipse Public License v2.0 which accompanies this distribution,
 * and is available at http://www.eclipse.org/legal/epl-v20.html
 *
 * Contributors:
 * Red Hat, Inc. - initial API and implementation
 ******************************************************************************/
package com.redhat.devtools.intellij.quarkus;

import org.junit.Test;

import static com.redhat.devtools.intellij.quarkus.QuarkusModuleUtil.isApplicationPropertiesFileName;
import static com.redhat.devtools.intellij.quarkus.QuarkusModuleUtil.isApplicationYamlFileName;
import static com.redhat.devtools.intellij.quarkus.QuarkusModuleUtil.isMicroProfileConfigPropertiesFileName;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class QuarkusModuleUtilTest {
    @Test
    public void checkApplicationPropertiesMatches() {
        assertTrue(isApplicationPropertiesFileName("application.properties"));
    }

    @Test
    public void checkApplicationPropertiesWithOnlyDashDoesntMatch() {
        assertFalse(isApplicationPropertiesFileName("application-.properties"));
    }

    @Test
    public void checkApplicationPropertiesWithoutDashDoesntMatch() {
        assertFalse(isApplicationPropertiesFileName("applicationdev.properties"));
    }

    @Test
    public void checkApplicationPropertiesWithProfileMatches() {
        assertTrue(isApplicationPropertiesFileName("application-dev.properties"));
    }

    @Test
    public void checkApplicationYAMLMatches() {
        assertTrue(isApplicationYamlFileName("application.yaml"));
    }

    @Test
    public void checkApplicationYAMLWithOnlyDashDoesntMatch() {
        assertFalse(isApplicationYamlFileName("application-.yaml"));
    }

    @Test
    public void checkApplicationYAMLWithoutDashDoesntMatch() {
        assertFalse(isApplicationYamlFileName("applicationdev.yaml"));
    }

    @Test
    public void checkApplicationYAMLWithProfileMatches() {
        assertTrue(isApplicationYamlFileName("application-dev.yaml"));
    }

    @Test
    public void checkApplicationYMLMatches() {
        assertTrue(isApplicationYamlFileName("application.yml"));
    }

    @Test
    public void checkApplicationYMLWithOnlyDashDoesntMatch() {
        assertFalse(isApplicationYamlFileName("application-.yml"));
    }

    @Test
    public void checkApplicationYMLWithoutDashDoesntMatch() {
        assertFalse(isApplicationYamlFileName("applicationdev.yml"));
    }

    @Test
    public void checkApplicationYMLWithProfileMatches() {
        assertTrue(isApplicationYamlFileName("application-dev.yml"));
    }

    @Test
    public void checkMicroprofileConfigPropertiesMatches() {
        assertTrue(isMicroProfileConfigPropertiesFileName("microprofile-config.properties"));
    }

    @Test
    public void checkMicroprofileConfigPropertiesWithOnlyDashDoesntMatch() {
        assertFalse(isMicroProfileConfigPropertiesFileName("microprofile-config-.properties"));
    }

    @Test
    public void checkMicroprofileConfigPropertiesWithoutDashDoesntMatch() {
        assertFalse(isMicroProfileConfigPropertiesFileName("microprofile-configdev.properties"));
    }

    @Test
    public void checkMicroprofileConfigPropertiesWithProfileMatches() {
        assertTrue(isMicroProfileConfigPropertiesFileName("microprofile-config-dev.properties"));
    }

}
