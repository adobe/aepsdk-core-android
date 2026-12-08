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

import android.content.Context;
import androidx.annotation.NonNull;
import com.adobe.marketing.mobile.internal.util.FileUtils;
import com.adobe.marketing.mobile.util.StringUtils;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Class to create instances of {@link DataQueue}. It caches the instances of DataQueue to ensure
 * one instance is created per database.
 */
class DataQueueService implements DataQueuing {

    private static final String LOG_TAG = "DataQueueService";
    // Event History is stored in its own database with a different schema, not a data queue.
    private static final String EVENT_HISTORY_DATABASE_NAME = "com.adobe.module.core.eventhistory";
    private static final String EVENT_HISTORY_LEGACY_DATABASE_NAME = "EventHistory";
    // getDatabasePath only resolves a path, it does not create the file; used to find the dir.
    private static final String DATABASE_DIR_PROBE = "probe";
    private final Map<String, DataQueue> dataQueueCache;

    DataQueueService() {
        dataQueueCache = new HashMap<>();
    }

    @SuppressWarnings("checkstyle:NestedIfDepth")
    @Override
    public DataQueue getDataQueue(final String databaseName) {
        if (StringUtils.isNullOrEmpty(databaseName)) {
            Log.warning(
                    ServiceConstants.LOG_TAG,
                    LOG_TAG,
                    "Failed to create DataQueue, database name is null");
            return null;
        }
        DataQueue dataQueue = dataQueueCache.get(databaseName);

        if (dataQueue == null) {
            synchronized (this) {
                dataQueue = dataQueueCache.get(databaseName);

                if (dataQueue == null) {
                    final File databaseDirDataQueue = openOrMigrateExistingDataQueue(databaseName);

                    if (databaseDirDataQueue == null) {
                        Log.warning(
                                ServiceConstants.LOG_TAG,
                                LOG_TAG,
                                "Failed to create DataQueue for database (%s).",
                                databaseName);
                        return null;
                    }
                    dataQueue = new SQLiteDataQueue(databaseName, databaseDirDataQueue.getPath());
                    dataQueueCache.put(databaseName, dataQueue);
                }
            }
        }

        return dataQueue;
    }

    @Override
    public List<String> getDataQueueNames() {
        final Context appContext =
                ServiceProvider.getInstance().getAppContextService().getApplicationContext();
        if (appContext == null) {
            Log.debug(
                    ServiceConstants.LOG_TAG,
                    LOG_TAG,
                    "Unable to list data queues: the ApplicationContext is unavailable");
            return Collections.emptyList();
        }

        final Set<String> names = new TreeSet<>();
        collectDatabaseNames(appContext.getDatabasePath(DATABASE_DIR_PROBE).getParentFile(), names);
        collectDatabaseNames(
                ServiceProvider.getInstance().getDeviceInfoService().getApplicationCacheDir(),
                names);
        names.remove(EVENT_HISTORY_DATABASE_NAME);
        return new ArrayList<>(names);
    }

    @Override
    public DataQueueInspection inspectDataQueue(
            final String databaseName, final int maxEntries, final int maxEntryChars) {
        if (StringUtils.isNullOrEmpty(databaseName)) {
            return DataQueueInspection.failure(null, "database name is null or empty");
        }

        final String cleanedDatabaseName = FileUtils.removeRelativePath(databaseName);
        if (!SdkStorageAllowlist.isSdkStore(cleanedDatabaseName)) {
            return DataQueueInspection.failure(null, "not an Adobe Mobile SDK database");
        }

        final Context appContext =
                ServiceProvider.getInstance().getAppContextService().getApplicationContext();
        if (appContext == null) {
            return DataQueueInspection.failure(null, "application context unavailable");
        }

        final File databaseDirFile = appContext.getDatabasePath(cleanedDatabaseName);
        if (databaseDirFile.isFile()) {
            return SQLiteDataQueueInspector.inspect(
                    databaseDirFile,
                    DataQueueInspection.LOCATION_DATABASES,
                    maxEntries,
                    maxEntryChars);
        }

        final File cacheDir =
                ServiceProvider.getInstance().getDeviceInfoService().getApplicationCacheDir();
        if (cacheDir != null) {
            final File legacyFile = new File(cacheDir, cleanedDatabaseName);
            if (legacyFile.isFile()) {
                return SQLiteDataQueueInspector.inspect(
                        legacyFile, DataQueueInspection.LOCATION_CACHE, maxEntries, maxEntryChars);
            }
        }

        return DataQueueInspection.failure(null, "database not found");
    }

    @Override
    public EventHistoryInspection inspectEventHistory(final int maxEntries) {
        final Context appContext =
                ServiceProvider.getInstance().getAppContextService().getApplicationContext();
        if (appContext == null) {
            return EventHistoryInspection.failure(null, "application context unavailable");
        }

        final File databaseDirFile = appContext.getDatabasePath(EVENT_HISTORY_DATABASE_NAME);
        if (databaseDirFile.isFile()) {
            return SQLiteEventHistoryInspector.inspect(
                    databaseDirFile, DataQueueInspection.LOCATION_DATABASES, maxEntries);
        }

        final File cacheDir =
                ServiceProvider.getInstance().getDeviceInfoService().getApplicationCacheDir();
        if (cacheDir != null) {
            final File legacyFile = new File(cacheDir, EVENT_HISTORY_LEGACY_DATABASE_NAME);
            if (legacyFile.isFile()) {
                return SQLiteEventHistoryInspector.inspect(
                        legacyFile, DataQueueInspection.LOCATION_CACHE, maxEntries);
            }
        }

        return EventHistoryInspection.failure(null, "database not found");
    }

    private static void collectDatabaseNames(final File directory, final Set<String> names) {
        if (directory == null) {
            return;
        }

        final File[] files = directory.listFiles();
        if (files == null) {
            return;
        }

        for (final File file : files) {
            final String name = file.getName();
            if (file.isFile()
                    && !SdkStorageAllowlist.isSqliteSidecar(name)
                    && SdkStorageAllowlist.isSdkStore(name)) {
                names.add(name);
            }
        }
    }

    /**
     * Returns the database if it exists in the path returned by {@link
     * Context#getDatabasePath(String)} Else copies the existing database from {@link
     * Context#getCacheDir()} to {@code Context#getDatabasePath(String)} Database is migrated from
     * cache directory because of Android 12 app hibernation changes which can clear app's cache
     * folder when user doesn't interact with app for few months.
     *
     * @param databaseName name of the database to be migrated or opened
     * @return {@code File} representing the database in {@code Context#getDatabasePath(String)}
     */
    private File openOrMigrateExistingDataQueue(@NonNull final String databaseName) {
        Context appContext =
                ServiceProvider.getInstance().getAppContextService().getApplicationContext();
        if (appContext == null) {
            Log.debug(
                    ServiceConstants.LOG_TAG,
                    LOG_TAG,
                    "Failed to create DataQueue for database (%s), the ApplicationContext is null",
                    databaseName);
            return null;
        }

        final String cleanedDatabaseName = FileUtils.removeRelativePath(databaseName);
        final File databaseDirDataQueue = appContext.getDatabasePath(cleanedDatabaseName);

        // Return the db which exists in database directory.
        if (databaseDirDataQueue.exists()) {
            return databaseDirDataQueue;
        }

        // If db exists in cache directory, migrate it to new path.
        try {
            final File cacheDir =
                    ServiceProvider.getInstance().getDeviceInfoService().getApplicationCacheDir();
            if (cacheDir != null) {
                final File cacheDirDataQueue = new File(cacheDir, cleanedDatabaseName);
                if (cacheDirDataQueue.exists()) {
                    FileUtils.moveFile(cacheDirDataQueue, databaseDirDataQueue);
                    Log.debug(
                            ServiceConstants.LOG_TAG,
                            LOG_TAG,
                            "Successfully moved DataQueue for database (%s) from cache directory"
                                    + " to database directory",
                            databaseName);
                }
            }
        } catch (Exception ex) {
            Log.debug(
                    ServiceConstants.LOG_TAG,
                    LOG_TAG,
                    "Failed to move DataQueue for database (%s) from cache directory to database"
                            + " directory",
                    databaseName);
        }

        return databaseDirDataQueue;
    }
}
