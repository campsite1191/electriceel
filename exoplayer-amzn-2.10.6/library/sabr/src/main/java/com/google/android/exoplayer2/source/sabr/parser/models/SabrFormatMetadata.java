package com.google.android.exoplayer2.source.sabr.parser.models;

import android.os.Parcel;
import android.os.Parcelable;

import androidx.annotation.Nullable;
import androidx.media3.common.Format;
import androidx.media3.common.Metadata;

import java.util.Objects;

/** Carries YouTube's SABR format discriminator through ExoPlayer track selection. */
public final class SabrFormatMetadata implements Metadata.Entry {
    public final String xTags;
    public final String audioTrackId;
    public final long lastModified;
    public final boolean isDrc;
    public final boolean isVb;

    public SabrFormatMetadata(String xTags, String audioTrackId) {
        this(xTags, audioTrackId, Format.NO_VALUE, false, false);
    }

    public SabrFormatMetadata(String xTags, String audioTrackId, long lastModified, boolean isDrc, boolean isVb) {
        this.xTags = xTags;
        this.audioTrackId = audioTrackId;
        this.lastModified = lastModified;
        this.isDrc = isDrc;
        this.isVb = isVb;
    }

    private SabrFormatMetadata(Parcel in) {
        this.xTags = in.readString();
        this.audioTrackId = in.readString();
        this.lastModified = in.readLong();
        this.isDrc = in.readInt() != 0;
        this.isVb = in.readInt() != 0;
    }

    /** The SABR metadata of a format, or null when it carries none. */
    @Nullable
    public static SabrFormatMetadata from(Format format) {
        if (format.metadata == null) {
            return null;
        }

        for (int i = 0; i < format.metadata.length(); i++) {
            Metadata.Entry entry = format.metadata.get(i);

            if (entry instanceof SabrFormatMetadata sabrMetadata) {
                return sabrMetadata;
            }
        }

        return null;
    }

    // Parcelable (Media3's Metadata.Entry no longer extends it, but Format's bundle round-trip uses it)
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeString(xTags);
        dest.writeString(audioTrackId);
        dest.writeLong(lastModified);
        dest.writeInt(isDrc ? 1 : 0);
        dest.writeInt(isVb ? 1 : 0);
    }

    public int describeContents() {
        return 0;
    }

    @Override
    public boolean equals(Object obj) {
        return this == obj || obj instanceof SabrFormatMetadata sabrMetadata
                && Objects.equals(xTags, sabrMetadata.xTags)
                && Objects.equals(audioTrackId, sabrMetadata.audioTrackId)
                && lastModified == sabrMetadata.lastModified
                && isDrc == sabrMetadata.isDrc
                && isVb == sabrMetadata.isVb;
    }

    @Override
    public int hashCode() {
        return Objects.hash(xTags, audioTrackId, lastModified, isDrc, isVb);
    }

    public static final Parcelable.Creator<SabrFormatMetadata> CREATOR =
            new Parcelable.Creator<SabrFormatMetadata>() {
                @Override
                public SabrFormatMetadata createFromParcel(Parcel in) {
                    return new SabrFormatMetadata(in);
                }

                @Override
                public SabrFormatMetadata[] newArray(int size) {
                    return new SabrFormatMetadata[size];
                }
            };
}
