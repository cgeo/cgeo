package cgeo.geocaching.models;

import cgeo.geocaching.connector.ConnectorFactory;
import cgeo.geocaching.connector.IConnector;
import cgeo.geocaching.connector.capability.OnlineListCapability;
import cgeo.geocaching.connector.gc.GCConnector;

import android.net.Uri;
import android.os.Parcel;
import android.os.Parcelable;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * A pocket query or an online list (e.g. bookmark list) of the connector with the given name
 */
public final class GCList implements Parcelable {

    @NonNull private final String connectorName;

    private final String guid;

    private String shortGuid;

    private String pqHash;
    private final int caches;
    private final String name;
    private final boolean downloadable;
    private final long lastGenerationTime;
    private final int daysRemaining;
    private final boolean bookmarkList;

    @SuppressWarnings("PMD.ExcessiveParameterList")
    public GCList(@NonNull final String connectorName, final String guid, final String name, final int caches, final boolean downloadable, final long lastGenerationTime, final int daysRemaining, final boolean bookmarkList, final String shortGuid, final String pqHash) {
        this.connectorName = connectorName;
        this.guid = guid;
        this.name = name;
        this.caches = caches;
        this.downloadable = downloadable;
        this.lastGenerationTime = lastGenerationTime;
        this.daysRemaining = daysRemaining;
        this.bookmarkList = bookmarkList;
        this.shortGuid = shortGuid;
        this.pqHash = pqHash;
    }

    protected GCList(final Parcel in) {
        connectorName = in.readString();
        guid = in.readString();
        shortGuid = in.readString();
        pqHash = in.readString();
        caches = in.readInt();
        name = in.readString();
        downloadable = in.readInt() != 0;
        lastGenerationTime = in.readLong();
        daysRemaining = in.readInt();
        bookmarkList = in.readInt() != 0;
    }

    public static final Creator<GCList> CREATOR = new Creator<GCList>() {
        @Override
        public GCList createFromParcel(final Parcel in) {
            return new GCList(in);
        }

        @Override
        public GCList[] newArray(final int size) {
            return new GCList[size];
        }
    };

    @NonNull
    public String getConnectorName() {
        return connectorName;
    }

    /**
     * the connector hosting this list, or null if it has no online lists
     */
    @Nullable
    public OnlineListCapability getOnlineListConnector() {
        final IConnector connector = ConnectorFactory.getConnectorByName(connectorName);
        return connector instanceof OnlineListCapability ? (OnlineListCapability) connector : null;
    }

    public boolean isDownloadable() {
        return downloadable;
    }

    public boolean isBookmarkList() {
        return bookmarkList;
    }

    public String getGuid() {
        return guid;
    }

    public int getCaches() {
        return caches;
    }

    public String getName() {
        return name;
    }

    public long getLastGenerationTime() {
        return lastGenerationTime;
    }

    public int getDaysRemaining() {
        return daysRemaining;
    }

    /**
     * Whether the caches are available as a file, see {@link #getUri()}. If not, they can only be fetched from the connector.
     */
    public boolean hasDownloadFile() {
        return !isBookmarkList() || GCConnector.getInstance().getName().equals(connectorName);
    }

    public Uri getUri() {
        return isBookmarkList() ? Uri.parse("https://www.geocaching.com/api/live/v1/gpx/list/" + guid) : Uri.parse("https://www.geocaching.com/pocket/downloadpq.ashx?g=" + guid + "&src=web");
    }

    public String getMimeType() {
        return isBookmarkList() ? "application/xml" : "application/zip";
    }

    public String getShortGuid() {
        return shortGuid;
    }

    public String getPqHash() {
        return pqHash;
    }

    public void setShortGuid(final String shortGuid) {
        this.shortGuid = shortGuid;
    }

    public void setPqHash(final String pqHash) {
        this.pqHash = pqHash;
    }

    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public void writeToParcel(final Parcel dest, final int flags) {
        dest.writeString(connectorName);
        dest.writeString(guid);
        dest.writeString(shortGuid);
        dest.writeString(pqHash);
        dest.writeInt(caches);
        dest.writeString(name);
        dest.writeInt(downloadable ? 1 : 0);
        dest.writeLong(lastGenerationTime);
        dest.writeInt(daysRemaining);
        dest.writeInt(bookmarkList ? 1 : 0);
    }
}
