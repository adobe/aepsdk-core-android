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

/** Represents the service for persisting key-value pairs */
public interface DataStoring {
    /**
     * Get a NamedCollection containing persistent key-value pairs
     *
     * @param collectionName name of the Collection
     * @return NamedCollection object containing persisted data for collectionName.
     */
    NamedCollection getNamedCollection(String collectionName);

    /**
     * Lists the names of the persisted named collections that belong to the Adobe Mobile SDK and
     * currently exist on disk. This never creates a collection.
     *
     * @return the sorted names of existing SDK named collections
     * @throws UnsupportedOperationException if this implementation does not support enumeration
     */
    default List<String> getNamedCollectionNames() {
        throw new UnsupportedOperationException(
                "getNamedCollectionNames is not supported by this DataStoring");
    }
}
