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
 * Result of a read-only inspection of the Event History database. Either the inspection succeeded
 * ({@link #getError()} is null) or it failed, in which case the count and entries are not
 * meaningful. A failure is never reported as an empty history.
 */
public final class EventHistoryInspection {

    /** One recorded event: the hash of the event data and when it was recorded. */
    public static final class Entry {
        private final long eventHash;
        private final long timestamp;

        Entry(final long eventHash, final long timestamp) {
            this.eventHash = eventHash;
            this.timestamp = timestamp;
        }

        /**
         * @return the hash of the recorded event's data
         */
        public long getEventHash() {
            return eventHash;
        }

        /**
         * @return the time the event was recorded, in milliseconds since the epoch
         */
        public long getTimestamp() {
            return timestamp;
        }
    }

    private final String location;
    private final int count;
    private final List<Entry> entries;
    private final boolean truncated;
    private final String error;

    private EventHistoryInspection(
            final String location,
            final int count,
            final List<Entry> entries,
            final boolean truncated,
            final String error) {
        this.location = location;
        this.count = count;
        this.entries = entries;
        this.truncated = truncated;
        this.error = error;
    }

    static EventHistoryInspection success(
            final String location,
            final int count,
            final List<Entry> entries,
            final boolean truncated) {
        return new EventHistoryInspection(
                location, count, Collections.unmodifiableList(entries), truncated, null);
    }

    static EventHistoryInspection failure(final String location, final String error) {
        return new EventHistoryInspection(
                location, 0, Collections.<Entry>emptyList(), false, error);
    }

    /**
     * @return where the database was found ({@link DataQueueInspection#LOCATION_DATABASES} or
     *     {@link DataQueueInspection#LOCATION_CACHE}), or null if no Event History database exists
     */
    public String getLocation() {
        return location;
    }

    /**
     * @return the total number of recorded events; meaningless if {@link #getError()} is set
     */
    public int getCount() {
        return count;
    }

    /**
     * @return up to the requested number of entries, most recent first
     */
    public List<Entry> getEntries() {
        return entries;
    }

    /**
     * @return true if there are more recorded events than entries returned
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
