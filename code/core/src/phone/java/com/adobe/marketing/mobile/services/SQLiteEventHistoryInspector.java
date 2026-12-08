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

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteException;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Reads the Event History database without modifying it. The file is opened read-only with no
 * create flag, and errors are reported in the result, never as an empty history.
 */
final class SQLiteEventHistoryInspector {

    private static final String TABLE_NAME = "Events";

    private SQLiteEventHistoryInspector() {}

    static EventHistoryInspection inspect(
            final File databaseFile, final String location, final int maxEntries) {
        if (databaseFile == null || !databaseFile.isFile()) {
            return EventHistoryInspection.failure(location, "database file not found");
        }

        SQLiteDatabase database = null;
        try {
            database =
                    SQLiteDatabase.openDatabase(
                            databaseFile.getPath(),
                            null,
                            SQLiteDatabase.OPEN_READONLY | SQLiteDatabase.NO_LOCALIZED_COLLATORS);

            final int count = readCount(database);
            final List<EventHistoryInspection.Entry> entries = new ArrayList<>();

            if (maxEntries > 0) {
                Cursor cursor = null;
                try {
                    cursor =
                            database.rawQuery(
                                    "SELECT eventHash, timestamp FROM "
                                            + TABLE_NAME
                                            + " ORDER BY timestamp DESC, rowid DESC LIMIT ?",
                                    new String[] {String.valueOf(maxEntries)});
                    while (cursor.moveToNext()) {
                        entries.add(
                                new EventHistoryInspection.Entry(
                                        cursor.getLong(0), cursor.getLong(1)));
                    }
                } finally {
                    if (cursor != null) {
                        cursor.close();
                    }
                }
            }

            return EventHistoryInspection.success(
                    location, count, entries, count > Math.max(maxEntries, 0));
        } catch (final SQLiteException | IllegalArgumentException e) {
            return EventHistoryInspection.failure(location, String.valueOf(e.getMessage()));
        } finally {
            if (database != null) {
                try {
                    database.close();
                } catch (final RuntimeException ignored) {
                    // nothing more to do for a read-only handle
                }
            }
        }
    }

    private static int readCount(final SQLiteDatabase database) {
        Cursor cursor = null;
        try {
            cursor = database.rawQuery("SELECT COUNT(*) FROM " + TABLE_NAME, null);
            return cursor.moveToFirst() ? cursor.getInt(0) : 0;
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
    }
}
