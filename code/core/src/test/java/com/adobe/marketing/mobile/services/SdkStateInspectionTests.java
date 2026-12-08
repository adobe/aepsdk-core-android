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

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import android.app.Application;
import android.content.SharedPreferences;
import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class SdkStateInspectionTests {

    private static final String QUEUE_NAME = "com.adobe.module.inspection";
    private static final String EVENT_HISTORY_NAME = "com.adobe.module.core.eventhistory";

    private Application app;
    private File databaseDir;
    private File cacheDir;
    private DataQueueService dataQueueService;
    private LocalDataStoreService dataStoreService;

    @Before
    public void setUp() {
        app = RuntimeEnvironment.getApplication();
        final AppContextService appContextService = mock(AppContextService.class);
        when(appContextService.getApplicationContext()).thenReturn(app);
        when(appContextService.getApplication()).thenReturn(app);
        ServiceProviderModifier.setAppContextService(appContextService);

        databaseDir = app.getDatabasePath("probe").getParentFile();
        databaseDir.mkdirs();
        cacheDir = app.getCacheDir();
        cacheDir.mkdirs();
        dataQueueService = new DataQueueService();
        dataStoreService = new LocalDataStoreService();
    }

    // ---- allowlist ----

    @Test
    public void allowlist_acceptsSdkNamesAndRejectsOthers() {
        assertTrue(SdkStorageAllowlist.isSdkStore("AdobeMobile_ConfigState"));
        assertTrue(SdkStorageAllowlist.isSdkStore("ADBMobileServices"));
        assertTrue(SdkStorageAllowlist.isSdkStore("visitorIDServiceDataStore"));
        assertTrue(SdkStorageAllowlist.isSdkStore("com.adobe.module.messaging"));
        assertTrue(SdkStorageAllowlist.isSdkStore("com.adobe.assurance.preferences"));
        assertTrue(SdkStorageAllowlist.isSdkStore("com.adobe.edge.identity"));
        assertFalse(SdkStorageAllowlist.isSdkStore("my_app_prefs"));
        assertFalse(SdkStorageAllowlist.isSdkStore("com.example.app"));
        assertFalse(SdkStorageAllowlist.isSdkStore(""));
        assertFalse(SdkStorageAllowlist.isSdkStore(null));
        assertTrue(SdkStorageAllowlist.isSqliteSidecar("x-journal"));
        assertTrue(SdkStorageAllowlist.isSqliteSidecar("x-wal"));
        assertTrue(SdkStorageAllowlist.isSqliteSidecar("x-shm"));
        assertFalse(SdkStorageAllowlist.isSqliteSidecar("x"));
    }

    // ---- default methods on the public interfaces ----

    @Test
    public void defaultMethods_throwUnsupportedOperation() {
        final DataQueuing queuing =
                new DataQueuing() {
                    @Override
                    public DataQueue getDataQueue(final String databaseName) {
                        return null;
                    }
                };
        final DataStoring storing =
                new DataStoring() {
                    @Override
                    public NamedCollection getNamedCollection(final String collectionName) {
                        return null;
                    }
                };

        try {
            queuing.getDataQueueNames();
            fail("expected UnsupportedOperationException");
        } catch (final UnsupportedOperationException expected) {
            // expected
        }
        try {
            queuing.inspectDataQueue("x", 1, 1);
            fail("expected UnsupportedOperationException");
        } catch (final UnsupportedOperationException expected) {
            // expected
        }
        try {
            storing.getNamedCollectionNames();
            fail("expected UnsupportedOperationException");
        } catch (final UnsupportedOperationException expected) {
            // expected
        }
    }

    // ---- data queue inspection ----

    @Test
    public void inspect_returnsCountAndOldestEntriesFirst() {
        createQueueDatabase(new File(databaseDir, QUEUE_NAME), 3, "abcdef");

        final DataQueueInspection result = dataQueueService.inspectDataQueue(QUEUE_NAME, 2, 100);

        assertNull(result.getError());
        assertEquals(DataQueueInspection.LOCATION_DATABASES, result.getLocation());
        assertEquals(3, result.getCount());
        assertEquals(2, result.getEntries().size());
        assertEquals("id0", result.getEntries().get(0).getUniqueIdentifier());
        assertEquals("id1", result.getEntries().get(1).getUniqueIdentifier());
        assertEquals(1000L, result.getEntries().get(0).getTimestamp().getTime());
        assertTrue("more rows than returned", result.isTruncated());
    }

    @Test
    public void inspect_allRowsReturned_isNotTruncated() {
        createQueueDatabase(new File(databaseDir, QUEUE_NAME), 2, "abc");

        final DataQueueInspection result = dataQueueService.inspectDataQueue(QUEUE_NAME, 10, 100);

        assertNull(result.getError());
        assertEquals(2, result.getEntries().size());
        assertFalse(result.isTruncated());
    }

    @Test
    public void inspect_emptyQueue_isSuccessWithZeroCount() {
        createQueueDatabase(new File(databaseDir, QUEUE_NAME), 0, "abc");

        final DataQueueInspection result = dataQueueService.inspectDataQueue(QUEUE_NAME, 10, 100);

        assertNull(result.getError());
        assertEquals(0, result.getCount());
        assertTrue(result.getEntries().isEmpty());
    }

    @Test
    public void inspect_cutsLongEntryDataAndMarksTruncated() {
        createQueueDatabase(new File(databaseDir, QUEUE_NAME), 1, "abcdef");

        final DataQueueInspection result = dataQueueService.inspectDataQueue(QUEUE_NAME, 10, 3);

        assertNull(result.getError());
        assertEquals("abc", result.getEntries().get(0).getData());
        assertTrue(result.isTruncated());
    }

    @Test
    public void inspect_missingDatabase_failsAndDoesNotCreateIt() {
        final DataQueueInspection result = dataQueueService.inspectDataQueue(QUEUE_NAME, 10, 100);

        assertEquals("database not found", result.getError());
        assertFalse(new File(databaseDir, QUEUE_NAME).exists());
        assertFalse(new File(cacheDir, QUEUE_NAME).exists());
    }

    @Test
    public void inspect_databaseWithoutQueueTable_reportsErrorNotEmptyQueue() {
        final File file = new File(databaseDir, QUEUE_NAME);
        final SQLiteDatabase database = SQLiteDatabase.openOrCreateDatabase(file, null);
        database.execSQL("CREATE TABLE other (id INTEGER)");
        database.close();

        final DataQueueInspection result = dataQueueService.inspectDataQueue(QUEUE_NAME, 10, 100);

        assertNotNull(result.getError());
        assertEquals(0, result.getCount());
    }

    @Test
    public void inspect_corruptDatabase_reportsErrorNotEmptyQueue() throws Exception {
        final File file = new File(databaseDir, QUEUE_NAME);
        try (FileOutputStream out = new FileOutputStream(file)) {
            final byte[] garbage = new byte[4096];
            Arrays.fill(garbage, (byte) 0x7F);
            out.write(garbage);
        }

        final DataQueueInspection result = dataQueueService.inspectDataQueue(QUEUE_NAME, 10, 100);

        assertNotNull(result.getError());
    }

    @Test
    public void inspect_doesNotModifyTheDatabaseFile() throws Exception {
        final File file = new File(databaseDir, QUEUE_NAME);
        createQueueDatabase(file, 3, "abcdef");
        final byte[] before = Files.readAllBytes(file.toPath());

        dataQueueService.inspectDataQueue(QUEUE_NAME, 10, 100);

        assertArrayEquals(before, Files.readAllBytes(file.toPath()));
    }

    @Test
    public void inspect_rejectsDatabasesThatAreNotSdkOwned() {
        createQueueDatabase(new File(databaseDir, "other_app.db"), 1, "abc");

        final DataQueueInspection result =
                dataQueueService.inspectDataQueue("other_app.db", 10, 100);

        assertEquals("not an Adobe Mobile SDK database", result.getError());
        assertTrue(result.getEntries().isEmpty());
    }

    @Test
    public void inspect_legacyCacheDatabase_isReadInPlaceAndNotMigrated() {
        final File legacy = new File(cacheDir, QUEUE_NAME);
        createQueueDatabase(legacy, 2, "abc");

        final DataQueueInspection result = dataQueueService.inspectDataQueue(QUEUE_NAME, 10, 100);

        assertNull(result.getError());
        assertEquals(DataQueueInspection.LOCATION_CACHE, result.getLocation());
        assertEquals(2, result.getCount());
        assertTrue("still in cache", legacy.exists());
        assertFalse("not migrated", new File(databaseDir, QUEUE_NAME).exists());
    }

    @Test
    public void inspect_databasesCopyWinsOverLegacyCopy() {
        createQueueDatabase(new File(databaseDir, QUEUE_NAME), 3, "abc");
        createQueueDatabase(new File(cacheDir, QUEUE_NAME), 1, "abc");

        final DataQueueInspection result = dataQueueService.inspectDataQueue(QUEUE_NAME, 10, 100);

        assertEquals(DataQueueInspection.LOCATION_DATABASES, result.getLocation());
        assertEquals(3, result.getCount());
    }

    // ---- name discovery ----

    @Test
    public void dataQueueNames_listsOnlySdkDatabasesAcrossBothLocations() throws Exception {
        createQueueDatabase(new File(databaseDir, "com.adobe.module.a"), 1, "x");
        new File(databaseDir, "com.adobe.module.a-journal").createNewFile();
        new File(databaseDir, "other_app.db").createNewFile();
        createQueueDatabase(new File(databaseDir, EVENT_HISTORY_NAME), 1, "x");
        createQueueDatabase(new File(cacheDir, "com.adobe.module.b"), 1, "x");

        final List<String> names = dataQueueService.getDataQueueNames();

        assertEquals(Arrays.asList("com.adobe.module.a", "com.adobe.module.b"), names);
    }

    @Test
    public void dataQueueNames_noStorage_isEmptyAndCreatesNothing() {
        final String[] before = databaseDir.list();

        final List<String> names = dataQueueService.getDataQueueNames();

        assertTrue(names.isEmpty());
        assertArrayEquals(before, databaseDir.list());
    }

    @Test
    public void namedCollectionNames_listsOnlySdkCollectionsThatExist() {
        writePreference("AdobeMobile_Inspection", "k", "v");
        writePreference("my_app_prefs", "k", "v");

        final List<String> names = dataStoreService.getNamedCollectionNames();

        assertTrue(names.contains("AdobeMobile_Inspection"));
        assertFalse(names.contains("my_app_prefs"));
    }

    @Test
    public void namedCollectionNames_doesNotCreateCollections() {
        dataStoreService.getNamedCollectionNames();

        final File prefsDir = new File(app.getApplicationInfo().dataDir, "shared_prefs");
        final String[] files = prefsDir.list();
        assertTrue(files == null || files.length == 0);
    }

    // ---- getAll ----

    @Test
    public void getAll_returnsEveryStoredEntryAsStored() {
        final NamedCollection collection =
                dataStoreService.getNamedCollection("AdobeMobile_Inspection");
        collection.setString("s", "value");
        collection.setInt("i", 7);
        collection.setBoolean("b", true);
        collection.setLong("l", 9L);

        final Map<String, Object> all = collection.getAll();

        assertEquals(4, all.size());
        assertEquals("value", all.get("s"));
        assertEquals(7, all.get("i"));
        assertEquals(true, all.get("b"));
        assertEquals(9L, all.get("l"));
    }

    @Test
    public void getAll_isACopy() {
        final NamedCollection collection =
                dataStoreService.getNamedCollection("AdobeMobile_Inspection");
        collection.setString("s", "value");

        collection.getAll().clear();

        assertEquals("value", collection.getString("s", null));
    }

    // ---- event history ----

    @Test
    public void eventHistory_returnsCountAndMostRecentFirst() {
        createEventHistoryDatabase(new File(databaseDir, EVENT_HISTORY_NAME), 5);

        final EventHistoryInspection result = dataQueueService.inspectEventHistory(2);

        assertNull(result.getError());
        assertEquals(DataQueueInspection.LOCATION_DATABASES, result.getLocation());
        assertEquals(5, result.getCount());
        assertEquals(2, result.getEntries().size());
        assertEquals(104L, result.getEntries().get(0).getTimestamp());
        assertEquals(1004L, result.getEntries().get(0).getEventHash());
        assertEquals(103L, result.getEntries().get(1).getTimestamp());
        assertTrue(result.isTruncated());
    }

    @Test
    public void eventHistory_emptyTable_isSuccessWithZeroCount() {
        createEventHistoryDatabase(new File(databaseDir, EVENT_HISTORY_NAME), 0);

        final EventHistoryInspection result = dataQueueService.inspectEventHistory(10);

        assertNull(result.getError());
        assertEquals(0, result.getCount());
        assertTrue(result.getEntries().isEmpty());
        assertFalse(result.isTruncated());
    }

    @Test
    public void eventHistory_missing_hasNoLocationAndCreatesNothing() {
        final EventHistoryInspection result = dataQueueService.inspectEventHistory(10);

        assertEquals("database not found", result.getError());
        assertNull(result.getLocation());
        assertFalse(new File(databaseDir, EVENT_HISTORY_NAME).exists());
        assertFalse(new File(cacheDir, "EventHistory").exists());
    }

    @Test
    public void eventHistory_legacyCacheCopy_isReadInPlaceAndNotMigrated() {
        final File legacy = new File(cacheDir, "EventHistory");
        createEventHistoryDatabase(legacy, 3);

        final EventHistoryInspection result = dataQueueService.inspectEventHistory(10);

        assertNull(result.getError());
        assertEquals(DataQueueInspection.LOCATION_CACHE, result.getLocation());
        assertEquals(3, result.getCount());
        assertTrue(legacy.exists());
        assertFalse(new File(databaseDir, EVENT_HISTORY_NAME).exists());
    }

    @Test
    public void eventHistory_corruptDatabase_reportsErrorNotEmptyHistory() throws Exception {
        try (FileOutputStream out =
                new FileOutputStream(new File(databaseDir, EVENT_HISTORY_NAME))) {
            final byte[] garbage = new byte[4096];
            Arrays.fill(garbage, (byte) 0x7F);
            out.write(garbage);
        }

        final EventHistoryInspection result = dataQueueService.inspectEventHistory(10);

        assertNotNull(result.getError());
        assertNotNull("a found-but-unreadable database still has a location", result.getLocation());
    }

    @Test
    public void eventHistory_doesNotModifyTheDatabaseFile() throws Exception {
        final File file = new File(databaseDir, EVENT_HISTORY_NAME);
        createEventHistoryDatabase(file, 3);
        final byte[] before = Files.readAllBytes(file.toPath());

        dataQueueService.inspectEventHistory(10);

        assertArrayEquals(before, Files.readAllBytes(file.toPath()));
    }

    @Test
    public void eventHistoryDefault_throwsUnsupportedOperation() {
        final DataQueuing queuing =
                new DataQueuing() {
                    @Override
                    public DataQueue getDataQueue(final String databaseName) {
                        return null;
                    }
                };

        try {
            queuing.inspectEventHistory(1);
            fail("expected UnsupportedOperationException");
        } catch (final UnsupportedOperationException expected) {
            // expected
        }
    }

    // ---- helpers ----

    private static void createEventHistoryDatabase(final File file, final int rows) {
        final SQLiteDatabase database = SQLiteDatabase.openOrCreateDatabase(file, null);
        database.execSQL(
                "CREATE TABLE IF NOT EXISTS Events (eventHash INTEGER, timestamp INTEGER);");
        for (int i = 0; i < rows; i++) {
            database.execSQL(
                    "INSERT INTO Events (eventHash, timestamp) VALUES (?, ?)",
                    new Object[] {1000L + i, 100L + i});
        }
        database.close();
    }

    private void writePreference(final String name, final String key, final String value) {
        final SharedPreferences prefs = app.getSharedPreferences(name, 0);
        prefs.edit().putString(key, value).commit();
    }

    private static void createQueueDatabase(final File file, final int rows, final String data) {
        final SQLiteDatabase database = SQLiteDatabase.openOrCreateDatabase(file, null);
        database.execSQL(
                "CREATE TABLE IF NOT EXISTS TB_AEP_DATA_ENTITY (id INTEGER NOT NULL PRIMARY KEY"
                        + " AUTOINCREMENT UNIQUE, uniqueIdentifier TEXT NOT NULL UNIQUE, timestamp"
                        + " INTEGER NOT NULL, data TEXT);");
        for (int i = 0; i < rows; i++) {
            database.execSQL(
                    "INSERT INTO TB_AEP_DATA_ENTITY (uniqueIdentifier, timestamp, data) VALUES"
                            + " (?, ?, ?)",
                    new Object[] {"id" + i, 1000L + i, data});
        }
        database.close();
    }
}
