package com.codex.youtubelive

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class SavedChannelStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "youtube_live_channels",
        Context.MODE_PRIVATE
    )

    fun load(): List<LiveChannel> {
        val raw = prefs.getString(KEY_CHANNELS, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.getJSONObject(index)
                    val id = item.optString("id")
                    val name = item.optString("name")
                    val url = item.optString("url")
                    if (id.isNotBlank() && name.isNotBlank() && url.startsWith("https://")) {
                        add(
                            LiveChannel(
                                id = id,
                                name = name,
                                groupName = item.optString("groupName", "我的频道")
                                    .ifBlank { "我的频道" },
                                url = url
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun save(channels: List<LiveChannel>) {
        val array = JSONArray()
        channels.forEach { channel ->
            array.put(
                JSONObject()
                    .put("id", channel.id)
                    .put("name", channel.name)
                    .put("groupName", channel.groupName)
                    .put("url", channel.url)
            )
        }
        prefs.edit().putString(KEY_CHANNELS, array.toString()).apply()
    }

    fun loadHiddenBundledIds(): Set<String> {
        return prefs.getStringSet(KEY_HIDDEN_BUNDLED, emptySet())
            ?.toSet()
            .orEmpty()
    }

    fun saveHiddenBundledIds(ids: Set<String>) {
        prefs.edit().putStringSet(KEY_HIDDEN_BUNDLED, ids.toSet()).apply()
    }

    fun isCctvChannelsSeeded(): Boolean {
        return prefs.getBoolean(KEY_CCTV_CHANNELS_SEEDED, false)
    }

    fun markCctvChannelsSeeded() {
        prefs.edit().putBoolean(KEY_CCTV_CHANNELS_SEEDED, true).apply()
    }

    fun isYangshipinChannelsRemoved(): Boolean {
        return prefs.getBoolean(KEY_YANGSHIPIN_CHANNELS_REMOVED, false)
    }

    fun markYangshipinChannelsRemoved() {
        prefs.edit().putBoolean(KEY_YANGSHIPIN_CHANNELS_REMOVED, true).apply()
    }

    private companion object {
        const val KEY_CHANNELS = "saved_channels"
        const val KEY_HIDDEN_BUNDLED = "hidden_bundled_channels"
        const val KEY_CCTV_CHANNELS_SEEDED = "cctv_channels_seeded_v3"
        const val KEY_YANGSHIPIN_CHANNELS_REMOVED = "yangshipin_channels_removed_v1"
    }
}
