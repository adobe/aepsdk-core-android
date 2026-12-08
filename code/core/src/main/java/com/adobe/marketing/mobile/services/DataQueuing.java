/*
  Copyright 2022 Adobe. All rights reserved.
  This file is licensed to you under the Apache License, Version 2.0 (the "License");
  you may not use this file except in compliance with the License. You may obtain a copy
  of the License at http://www.apache.org/licenses/LICENSE-2.0
  Unless required by applicable law or agreed to in writing, software distributed under
  the License is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR REPRESENTATIONS
  OF ANY KIND, either express or implied. See the License for the specific language
  governing permissions and limitations under the License.
*/

package com.adobe.marketing.mobile.services;

import java.util.List;

/** Creates and return instances of {@link DataQueue}. */
public interface DataQueuing {
    /**
     * Creates an instance of {@link DataQueue} if it was not previously cached, otherwise the
     * cached instance is returned.
     *
     * @param databaseName {@link String}: name of the database, to be created for {@link
     *     DataEntity} persistence.
     * @return instance of DataQueue.
     */
    DataQueue getDataQueue(final String databaseName);

    /**
     * Lists the names of the data queue databases that belong to the Adobe Mobile SDK and currently
     * exist on disk, including ones not yet migrated from the legacy cache directory. This never
     * creates a database.
     *
     * @return the sorted names of existing SDK data queue databases
     * @throws UnsupportedOperationException if this implementation does not support enumeration
     */
    default List<String> getDataQueueNames() {
        throw new UnsupportedOperationException(
                "getDataQueueNames is not supported by this DataQueuing");
    }

    /**
     * Reads a data queue database without modifying it: the database is opened read-only, and no
     * table is created, no file is migrated and nothing is repaired. Failures are reported in the
     * result instead of being returned as an empty queue.
     *
     * @param databaseName name of an existing data queue database
     * @param maxEntries maximum number of entries (oldest first) to include
     * @param maxEntryChars maximum number of characters of each entry's data to include
     * @return the inspection result, never null
     * @throws UnsupportedOperationException if this implementation does not support inspection
     */
    default DataQueueInspection inspectDataQueue(
            final String databaseName, final int maxEntries, final int maxEntryChars) {
        throw new UnsupportedOperationException(
                "inspectDataQueue is not supported by this DataQueuing");
    }

    /**
     * Reads the Event History database without modifying it, with the same guarantees as {@link
     * #inspectDataQueue(String, int, int)}: opened read-only, nothing created, migrated or
     * repaired, and failures reported in the result. A legacy copy in the cache directory is read
     * in place. If no Event History database exists, the result has no location and an error.
     *
     * @param maxEntries maximum number of entries (most recent first) to include
     * @return the inspection result, never null
     * @throws UnsupportedOperationException if this implementation does not support inspection
     */
    default EventHistoryInspection inspectEventHistory(final int maxEntries) {
        throw new UnsupportedOperationException(
                "inspectEventHistory is not supported by this DataQueuing");
    }
}
