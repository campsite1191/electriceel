package com.liskovsoft.leanbackassistant.channels

import android.annotation.TargetApi
import android.content.ComponentName
import android.content.ContentUris
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.BaseColumns
import android.text.TextUtils
import android.util.Log
import androidx.annotation.DrawableRes
import androidx.annotation.WorkerThread
import androidx.tvprovider.media.tv.Channel
import androidx.tvprovider.media.tv.ChannelLogoUtils
import androidx.tvprovider.media.tv.PreviewProgram
import androidx.tvprovider.media.tv.TvContractCompat
import androidx.tvprovider.media.tv.TvContractCompat.Channels
import androidx.tvprovider.media.tv.WatchNextProgram
import com.liskovsoft.leanbackassistant.media.Clip
import com.liskovsoft.leanbackassistant.media.Playlist
import com.liskovsoft.leanbackassistant.media.scheduler.ClipData
import com.liskovsoft.leanbackassistant.utils.AppUtil

@Suppress("RestrictedApi")
object ChannelsProvider {
    private const val TAG = "ChannelsProvider"
    private const val SCHEME = "tvhomescreenchannels"
    private const val APPS_LAUNCH_HOST = "com.google.android.tvhomescreenchannels"
    private const val PLAY_VIDEO_ACTION_PATH = "playvideo"

    /**
     * Index into "WATCH_NEXT_MAP_PROJECTION" and if that changes, this should change too.
     */
    private const val COLUMN_WATCH_NEXT_ID_INDEX = 0
    private const val COLUMN_WATCH_NEXT_INTERNAL_PROVIDER_ID_INDEX = 1
    private const val COLUMN_WATCH_NEXT_COLUMN_BROWSABLE_INDEX = 2

    private val WATCH_NEXT_MAP_PROJECTION = arrayOf(
        BaseColumns._ID,
        TvContractCompat.WatchNextPrograms.COLUMN_INTERNAL_PROVIDER_ID,
        TvContractCompat.WatchNextPrograms.COLUMN_BROWSABLE
    )

    private val PREVIEW_PROGRAMS_CONTENT_URI: Uri =
        Uri.parse("content://android.media.tv/preview_program")

    @TargetApi(21)
    private val CHANNEL_COLUMNS = arrayOf(
        TvContractCompat.Channels._ID,
        TvContractCompat.Channels.COLUMN_DISPLAY_NAME,
        TvContractCompat.Channels.COLUMN_BROWSABLE,
        TvContractCompat.Channels.COLUMN_SYSTEM_CHANNEL_KEY,
        TvContractCompat.Channels.COLUMN_INTERNAL_PROVIDER_ID
    )

    @JvmStatic
    private fun createInputId(context: Context): String {
        // TODO: tv input service component name
        val cName = ComponentName(context, ChannelsProvider::class.java.name)
        return TvContractCompat.buildInputId(cName)
    }

    /**
     * Writes a drawable as the channel logo.
     *
     * @param channelId  identifies the channel to write the logo.
     * @param drawableId resource to write as the channel logo. This must be a bitmap and not, say
     *                   a vector drawable.
     */
    @JvmStatic
    @WorkerThread
    private fun writeChannelLogo(context: Context, channelId: Long, @DrawableRes drawableId: Int) {
        if (channelId != -1L && drawableId != -1) {
            BitmapFactory.decodeResource(context.resources, drawableId)?.let { bitmap ->
                ChannelLogoUtils.storeChannelLogo(context, channelId, bitmap)
            }
        }
    }

    @JvmStatic
    @WorkerThread
    fun addWatchNextContinue(context: Context, clipData: ClipData) {
        val clipId = clipData.clipId
        val contentId = clipData.contentId

        // Check if program "key" has already been added.
        var isProgramPresent = false
        context.contentResolver.query(
            TvContractCompat.WatchNextPrograms.CONTENT_URI,
            WATCH_NEXT_MAP_PROJECTION,
            null,
            null,
            null
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                if (!cursor.isNull(COLUMN_WATCH_NEXT_INTERNAL_PROVIDER_ID_INDEX) &&
                    TextUtils.equals(
                        clipId,
                        cursor.getString(COLUMN_WATCH_NEXT_INTERNAL_PROVIDER_ID_INDEX)
                    )
                ) {
                    // Found a row that contains an equal COLUMN_INTERNAL_PROVIDER_ID.
                    val watchNextProgramId = cursor.getLong(COLUMN_WATCH_NEXT_ID_INDEX)
                    // If the clip exists in watch next programs, there are 2 cases:
                    // 1. The program was not removed by the user (browsable == 1) and we
                    // only need to update the existing info for that program
                    // 2. The program was removed by the user from watch next
                    // (browsable== 0), in which case we will first remove it from watch
                    // next database and then treat it as a new watch next program to be
                    // inserted.
                    if (cursor.getInt(COLUMN_WATCH_NEXT_COLUMN_BROWSABLE_INDEX) == 0) {
                        val rowsDeleted = context.contentResolver.delete(
                            TvContractCompat.buildWatchNextProgramUri(watchNextProgramId),
                            null,
                            null
                        )
                        if (rowsDeleted < 1) {
                            Log.e(TAG, "Delete program failed")
                        }
                    } else {
                        val existingProgram = WatchNextProgram.fromCursor(cursor)
                        // Updating the following columns since when a program is added
                        // manually through the launcher interface to the WatchNext row:
                        // 1. watchNextType is set to WATCH_NEXT_TYPE_WATCHLIST which
                        // should be changed to WATCH_NEXT_TYPE_CONTINUE when at least 1
                        // minute of the video is played.
                        // 2. The duration may not have been set for the programs in a
                        // channel row since the video wasn't processed then to set this
                        // column. Also setting lastPlaybackPosition to maintain the
                        // correct progressBar upon returning to the launcher.
                        val builder = WatchNextProgram.Builder(existingProgram)
                            .setWatchNextType(
                                TvContractCompat.WatchNextPrograms.WATCH_NEXT_TYPE_CONTINUE
                            )
                            .setLastPlaybackPositionMillis(clipData.progress.toInt())
                            .setDurationMillis(clipData.duration.toInt())
                        val contentValues = builder.build().toContentValues()
                        val watchNextProgramUri =
                            TvContractCompat.buildWatchNextProgramUri(watchNextProgramId)
                        val rowsUpdated = context.contentResolver.update(
                            watchNextProgramUri,
                            contentValues,
                            null,
                            null
                        )
                        if (rowsUpdated < 1) {
                            Log.e(TAG, "Update program failed")
                        }
                        isProgramPresent = true
                    }
                }
            }
        }
        if (!isProgramPresent) {
            val builder = WatchNextProgram.Builder()
                .setType(TvContractCompat.WatchNextPrograms.TYPE_CLIP)
                .setWatchNextType(TvContractCompat.WatchNextPrograms.WATCH_NEXT_TYPE_CONTINUE)
                .setLastEngagementTimeUtcMillis(System.currentTimeMillis())
                .setTitle(clipData.title)
                .setDescription(clipData.description)
                .setPosterArtUri(clipData.cardImageUrl?.let { Uri.parse(it) })
                .setIntentUri(
                    Uri.parse(
                        "$SCHEME://$APPS_LAUNCH_HOST/$PLAY_VIDEO_ACTION_PATH/$clipId"
                    )
                )
                .setInternalProviderId(clipId)
                // Setting the contentId to avoid having duplicate programs with the same
                // content added to the watch next row (The launcher will use the contentId
                // to detect duplicates). Note that, programs of different channels can
                // still point to the same content i.e. their contentId can be the same.
                .setContentId(contentId)
                .setLastPlaybackPositionMillis(clipData.progress.toInt())
                .setDurationMillis(clipData.duration.toInt())
            val contentValues = builder.build().toContentValues()
            val programUri = context.contentResolver.insert(
                TvContractCompat.WatchNextPrograms.CONTENT_URI,
                contentValues
            )
            if (programUri == null || programUri == Uri.EMPTY) {
                Log.e(TAG, "Insert watch next program failed")
            }
        }

        // TODO: update api
        //SampleContentDb.getInstance(context).updateClipProgress(clipId, clipData.getProgress());
    }

    @JvmStatic
    @WorkerThread
    fun deleteWatchNextContinue(context: Context, clipId: String?) {
        context.contentResolver.query(
            TvContractCompat.WatchNextPrograms.CONTENT_URI,
            WATCH_NEXT_MAP_PROJECTION,
            null,
            null,
            null
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                if (!cursor.isNull(COLUMN_WATCH_NEXT_INTERNAL_PROVIDER_ID_INDEX) &&
                    TextUtils.equals(
                        clipId,
                        cursor.getString(COLUMN_WATCH_NEXT_INTERNAL_PROVIDER_ID_INDEX)
                    )
                ) {
                    val watchNextProgramId = cursor.getLong(COLUMN_WATCH_NEXT_ID_INDEX)
                    val rowsDeleted = context.contentResolver.delete(
                        TvContractCompat.buildWatchNextProgramUri(watchNextProgramId),
                        null,
                        null
                    )
                    if (rowsDeleted < 1) {
                        Log.e(TAG, "Delete program failed")
                    }

                    // TODO: delete api
                    //SampleContentDb.getInstance(context).deleteClipProgress(clipId);
                }
            }
        }
    }

    @JvmStatic
    @WorkerThread
    fun createOrUpdateChannel(context: Context, playlist: Playlist) {
        val publishedId = playlist.publishedId

        if (publishedId != -1L) {
            Log.d(
                TAG,
                "Oops: channel already published. Doing update instead... publishedId: $publishedId"
            )
            updateChannel(context, playlist)
            //addClipsToChannel(context, publishedId, Helpers.isGoogleTVLauncher(context) || channel.isBrowsable() ? playlist.getClips() : Collections.emptyList());
            addClipsToChannel(context, publishedId, playlist.clips)
            return
        }

        val channel = findChannelByProviderId(context, playlist.playlistId)

        if (channel != null) {
            Log.d(
                TAG,
                "Oops: channel already published but not memorized by the app. Doing update instead... foundId: ${channel.id}"
            )
            playlist.publishedId = channel.id
            updateChannel(context, playlist)
            //addClipsToChannel(context, channel.getId(), Helpers.isGoogleTVLauncher(context) || channel.isBrowsable() ? playlist.getClips() : Collections.emptyList());
            addClipsToChannel(context, channel.id, playlist.clips)
            return
        }

        Log.d(TAG, "Creating channel: ${playlist.name}")

        val channelId = createChannel(context, playlist)

        // The channels are disabled by default (don't populate to save resources)
        //addClipsToChannel(context, channelId, Collections.emptyList());
        addClipsToChannel(context, channelId, playlist.clips)
    }

    @JvmStatic
    private fun createChannel(context: Context, playlist: Playlist): Long {
        val builder = createChannelBuilder(context, playlist)

        var channelUri: Uri? = null

        try {
            channelUri = context.contentResolver.insert(
                Channels.CONTENT_URI,
                builder.build().toContentValues()
            )
        } catch (e: Exception) { // channels not supported
            Log.e(TAG, e.message ?: e.toString())
            e.printStackTrace()
        }

        if (channelUri == null || channelUri == Uri.EMPTY) {
            Log.e(TAG, "Insert channel failed")
            return -1
        }

        val channelId = ContentUris.parseId(channelUri)

        playlist.publishedId = channelId

        writeChannelLogo(context, channelId, playlist.logoResId)

        // Google TV fix (no dialog to enable the channels)
        if (playlist.isDefault) {
            TvContractCompat.requestChannelBrowsable(context, channelId)
        }

        return channelId
    }

    @JvmStatic
    @WorkerThread
    private fun addClipsToChannel(context: Context, channelId: Long, clips: List<Clip>?) {
        if (channelId == -1L) {
            Log.d(TAG, "Cant add clips: channelId == -1")
            return
        }

        if (clips == null || clips.isEmpty()) {
            Log.d(TAG, "Cant add clips: clips null or empty")
            return
        }

        cleanupChannel(context, channelId)

        var weight = clips.size
        for (i in clips.indices) {
            val clip = clips[i]

            publishProgram(context, clip, channelId, weight)
            --weight
        }
    }

    @JvmStatic
    private fun cleanupChannel(context: Context, channelId: Long) {
        context.contentResolver.delete(
            TvContractCompat.buildPreviewProgramsUriForChannel(channelId),
            null,
            null
        )
    }

    @JvmStatic
    @WorkerThread
    private fun updateChannel(context: Context, playlist: Playlist) {
        val channelId = playlist.publishedId

        if (channelId == -1L) {
            Log.d(TAG, "Error: channel not published yet: $channelId")
            return
        }

        writeChannelLogo(context, channelId, playlist.logoResId)

        val builder = createChannelBuilder(context, playlist)

        val rowsUpdated = context.contentResolver.update(
            TvContractCompat.buildChannelUri(channelId),
            builder.build().toContentValues(),
            null,
            null
        )

        if (rowsUpdated < 1) {
            Log.e(TAG, "Update channel failed")
        } else {
            Log.d(TAG, "Channel updated ${playlist.name}")
        }
    }

    @JvmStatic
    @WorkerThread
    fun deleteAllChannels(context: Context) {
        visitChannels(context) { channel ->
            deleteChannel(context, channel.id)
            true
        }
    }

    /**
     * Deletes the channels of the app, except the given ones
     */
    @JvmStatic
    @WorkerThread
    fun deleteChannelsExcept(context: Context, keptProviderIds: Set<String>) {
        visitChannels(context) { channel ->
            val providerId = channel.internalProviderId

            if (providerId == null || !keptProviderIds.contains(providerId)) {
                Log.d(TAG, "Channel deleted. ProviderId: $providerId")
                deleteChannel(context, channel.id)
            }

            true // continue visiting
        }
    }

    @JvmStatic
    @WorkerThread
    fun deleteChannel(context: Context, channelId: Long) {
        if (channelId == -1L) {
            Log.d(TAG, "Invalid channel id $channelId")
            return
        }

        val rowsDeleted = context.contentResolver.delete(
            TvContractCompat.buildChannelUri(channelId),
            null,
            null
        )
        if (rowsDeleted < 1) {
            Log.e(TAG, "Delete channel failed")
        }
    }

    @JvmStatic
    @WorkerThread
    fun deleteProgram(context: Context, clip: Clip) {
        deleteProgram(context, clip.programId)
    }

    @JvmStatic
    @WorkerThread
    private fun deleteProgram(context: Context, programId: Long) {
        val rowsDeleted = context.contentResolver.delete(
            TvContractCompat.buildPreviewProgramUri(programId),
            null,
            null
        )
        if (rowsDeleted < 1) {
            Log.e(TAG, "Delete program failed")
        }
    }

    @JvmStatic
    private fun publishProgram(context: Context, clip: Clip, channelId: Long, weight: Int) {
        if (clip.programId != -1L) {
            Log.e(TAG, "Clip already published. Skipping...")
            return
        }

        if (clip.videoUrl == null) {
            // Seems like this is an ads
            Log.e(TAG, "Clip doesn't contain url. Skipping...")
            return
        }

        val builder = createProgramBuilder(context, clip)
            .setWeight(weight)
            .setChannelId(channelId)

        var programUri: Uri? = null

        try {
            programUri = context.contentResolver.insert(
                PREVIEW_PROGRAMS_CONTENT_URI,
                builder.build().toContentValues()
            )
        } catch (e: Exception) {
            Log.e(TAG, e.message ?: e.toString())
            e.printStackTrace()
        }

        if (programUri == null || programUri == Uri.EMPTY) {
            Log.e(TAG, "Insert program failed")
            return
        }

        clip.programId = ContentUris.parseId(programUri)
    }

    @JvmStatic
    fun decodeVideoId(uri: Uri): String {
        val paths = uri.pathSegments.orEmpty()
        if (paths.size == 2 && TextUtils.equals(paths[0], PLAY_VIDEO_ACTION_PATH)) {
            return paths[1]
        }

        return ""
    }

    @JvmStatic
    @WorkerThread
    fun setProgramViewCount(context: Context, programId: Long, numberOfViews: Int) {
        val programUri = TvContractCompat.buildPreviewProgramUri(programId)
        val cursor = context.contentResolver.query(programUri, null, null, null, null) ?: return
        cursor.use {
            if (!it.moveToFirst()) {
                return
            }
            val existingProgram = PreviewProgram.fromCursor(it)
            val builder = PreviewProgram.Builder(existingProgram)
                .setInteractionCount(numberOfViews.toLong())
                .setInteractionType(
                    TvContractCompat.PreviewProgramColumns.INTERACTION_TYPE_VIEWS
                )
            val rowsUpdated = context.contentResolver.update(
                TvContractCompat.buildPreviewProgramUri(programId),
                builder.build().toContentValues(),
                null,
                null
            )
            if (rowsUpdated != 1) {
                Log.e(TAG, "Update program failed")
            }
        }
    }

    @JvmStatic
    private fun createProgramBuilder(context: Context, clip: Clip): PreviewProgram.Builder {
        return createProgramBuilder(PreviewProgram.Builder(), context, clip)
    }

    @JvmStatic
    private fun createProgramBuilder(
        baseBuilder: PreviewProgram.Builder,
        context: Context,
        clip: Clip
    ): PreviewProgram.Builder {
        val previewUri = clip.previewVideoUrl?.let { Uri.parse(it) }
        val cardUri = clip.cardImageUrl?.let { Uri.parse(it) }

        return baseBuilder
            .setTitle(clip.title)
            .setDescription(clip.description)
            .setDurationMillis(clip.durationMs.toInt())
            .setLive(clip.isLive)
            .setPosterArtUri(cardUri)
            .setIntent(AppUtil.getInstance(context).createAppIntent(clip.videoUrl))
            .setPreviewVideoUri(previewUri)
            .setInternalProviderId(clip.clipId)
            .setContentId(clip.contentId)
            .setThumbnailAspectRatio(clip.aspectRatio)
            .setPosterArtAspectRatio(clip.aspectRatio)
            .setType(TvContractCompat.PreviewPrograms.TYPE_MOVIE)
    }

    @JvmStatic
    private fun createChannelBuilder(context: Context, playlist: Playlist): Channel.Builder {
        return Channel.Builder()
            .setDisplayName(playlist.name)
            // Playlist keeps the same fixed description and its property is currently private.
            .setDescription("playlist description")
            .setType(TvContractCompat.Channels.TYPE_PREVIEW)
            .setInputId(createInputId(context))
            .setAppLinkIntent(AppUtil.getInstance(context).createAppIntent(playlist.playlistUrl))
            .setSystemChannelKey(playlist.channelKey)
            .setInternalProviderId(playlist.playlistId)
    }

    /**
     * Not robust way because its behavior depends on current locale
     */
    @JvmStatic
    private fun findChannelByName(context: Context, name: String): Long {
        var channelId = -1L

        visitChannels(context) { channel ->
            if (name == channel.displayName) {
                if (channelId == -1L) {
                    Log.d(TAG, "Channel found. DisplayName: $name")
                    channelId = channel.id
                } else {
                    Log.d(TAG, "Duplicate channel deleted. DisplayName: $name")
                    deleteChannel(context, channel.id)
                }
            }

            true // continue visiting
        }

        return channelId
    }

    @JvmStatic
    private fun findChannelByProviderId(context: Context, providerId: String): Channel? {
        var myChannel: Channel? = null

        visitChannels(context) { channel ->
            if (providerId == channel.internalProviderId) {
                if (myChannel == null) {
                    Log.d(TAG, "Channel found. ProviderId: $providerId")
                    myChannel = channel
                } else {
                    Log.d(TAG, "Duplicate channel deleted. ProviderId: $providerId")
                    deleteChannel(context, channel.id)
                }
            }

            true // continue visiting
        }

        return myChannel
    }

    @JvmStatic
    private fun findChannelByChannelKey(context: Context, channelKey: String): Long {
        var channelId = -1L

        visitChannels(context) { channel ->
            if (channelKey == channel.systemChannelKey) {
                if (channelId == -1L) {
                    Log.d(TAG, "Channel found. ProviderId: $channelKey")
                    channelId = channel.id
                } else {
                    Log.d(TAG, "Duplicate channel deleted. ProviderId: $channelKey")
                    deleteChannel(context, channel.id)
                }
            }

            true // continue visiting
        }

        return channelId
    }

    @JvmStatic
    private fun visitChannels(context: Context, visitor: (Channel) -> Boolean) {
        context.contentResolver.query(
            TvContractCompat.Channels.CONTENT_URI,
            CHANNEL_COLUMNS,
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                do {
                    val channel = Channel.fromCursor(cursor)
                    Log.d(TAG, "visitChannels. Channel found: $channel")
                    val continueVisiting = visitor(channel)

                    if (!continueVisiting) {
                        break
                    }
                } while (cursor.moveToNext())
            }
        }
    }
}
