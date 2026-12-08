/*
  Copyright 2026 Adobe. All rights reserved.
  This file is licensed to you under the Apache License, Version 2.0 (the "License");
  you may not use this file except in compliance with the License. You may obtain a copy
  of the License at http://www.apache.org/licenses/LICENSE-2.0
  Unless required by applicable law or agreed to in writing, software distributed under
  the License is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR REPRESENTATIONS
  OF ANY KIND, either express or implied. See the License for the specific language
  governing permissions and limitations under the License.
*/

package com.adobe.marketing.mobile.services;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Decides which persisted stores belong to the Adobe Mobile SDK. SDK store names do not share one
 * prefix, so this is an explicit set of names plus a few prefixes. Extensions that use other names
 * are not covered and must be added here.
 */
final class SdkStorageAllowlist {

    private static final Set<String> EXACT_NAMES =
            new HashSet<>(
                    Arrays.asList(
                            "Acquisition",
                            "AAMDataStore",
                            "ADOBEMOBILE_TARGET",
                            "AnalyticsDataStorage",
                            "ADBMobileServices",
                            "visitorIDServiceDataStore",
                            "AdobeMobile_ConfigState",
                            "AdobeMobile_Lifecycle",
                            "APP_MEASUREMENT_CACHE",
                            "ADOBE_MOBILE_APP_STATE"));

    private static final List<String> PREFIXES =
            Arrays.asList(
                    "AdobeMobile_",
                    "ADOBEMOBILE_",
                    "ADBMobile",
                    "com.adobe.module.",
                    "com.adobe.edge",
                    "com.adobe.assurance.",
                    "com.adobe.mobile");

    private static final List<String> SQLITE_SIDECAR_SUFFIXES =
            Arrays.asList("-journal", "-wal", "-shm");

    private SdkStorageAllowlist() {}

    static boolean isSdkStore(final String name) {
        if (name == null || name.isEmpty()) {
            return false;
        }

        if (EXACT_NAMES.contains(name)) {
            return true;
        }

        for (final String prefix : PREFIXES) {
            if (name.startsWith(prefix)) {
                return true;
            }
        }

        return false;
    }

    static boolean isSqliteSidecar(final String fileName) {
        if (fileName == null) {
            return false;
        }

        for (final String suffix : SQLITE_SIDECAR_SUFFIXES) {
            if (fileName.endsWith(suffix)) {
                return true;
            }
        }

        return false;
    }
}
