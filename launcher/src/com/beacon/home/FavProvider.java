package com.beacon.home;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;

/**
 * Serves this app's Live TV favourites to the other app (beacon <-> Live TV app). See {@link FavSync}.
 * Only apps holding {@link FavSync#PERMISSION} (signature: ours) may call it.
 */
public final class FavProvider extends ContentProvider {
    @Override public boolean onCreate() { return true; }

    @Override
    public Bundle call(String method, String arg, Bundle extras) {
        // call() isn't covered by the manifest's read/write permissions, so check here
        if (getContext().checkCallingPermission(FavSync.PERMISSION) != PackageManager.PERMISSION_GRANTED)
            throw new SecurityException("Not allowed");
        if (FavSync.M_GET.equals(method)) return FavSync.get(getContext());
        if (FavSync.M_PUT.equals(method) && extras != null) return FavSync.put(getContext(), extras);
        return null;
    }

    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) { return null; }
    @Override public String getType(Uri u) { return null; }
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
