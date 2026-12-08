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

import java.util.Collections;
import java.util.List;

/**
 * Result of a read-only inspection of a data queue database. Either the inspection succeeded
 * ({@link #getError()} is null) or it failed, in which case the count and entries are not
 * meaningful. A failure is never reported as an empty queue.
 */
public final class DataQueueInspection {

    /** The database was found in the app's database directory. */
    public static final String LOCATION_DATABASES = "databases";

    /** The database was found only in the legacy cache directory and has not been migrated. */
    public static final String LOCATION_CACHE = "cache";

    private final String location;
    private final int count;
    private final List<DataEntity> entries;
    private final boolean truncated;
    private final String error;

    private DataQueueInspection(
            final String location,
            final int count,
            final List<DataEntity> entries,
            final boolean truncated,
            final String error) {
        this.location = location;
        this.count = count;
        this.entries = entries;
        this.truncated = truncated;
        this.error = error;
    }

    static DataQueueInspection success(
            final String location,
            final int count,
            final List<DataEntity> entries,
            final boolean truncated) {
        return new DataQueueInspection(
                location, count, Collections.unmodifiableList(entries), truncated, null);
    }

    static DataQueueInspection failure(final String location, final String error) {
        return new DataQueueInspection(
                location, 0, Collections.<DataEntity>emptyList(), false, error);
    }

    /**
     * @return where the database was found, or null if it was not found
     */
    public String getLocation() {
        return location;
    }

    /**
     * @return the total number of rows in the queue; 0 and meaningless if {@link #getError()} is
     *     set
     */
    public int getCount() {
        return count;
    }

    /**
     * @return up to the requested number of entries, oldest first
     */
    public List<DataEntity> getEntries() {
        return entries;
    }

    /**
     * @return true if there are more rows than entries returned, or entry data was cut short
     */
    public boolean isTruncated() {
        return truncated;
    }

    /**
     * @return the reason the inspection failed, or null if it succeeded
     */
    public String getError() {
        return error;
    }
}
