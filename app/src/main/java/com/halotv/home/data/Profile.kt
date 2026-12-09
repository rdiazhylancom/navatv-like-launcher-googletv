package com.halotv.home.data

import android.content.Context

/**
 * Google TV profiles are accounts inside one Android user, so Halo keys its settings by the active profile.
 * The active profile is learned from Google TV's own "Choose an account" screen (see HomeKeyService).
 * Only the display name is kept; the settings file name is derived from a hash of it.
 */
object Profile {
    @Volatile var onChanged: (() -> Unit)? = null
    private fun store(ctx: Context) = ctx.applicationContext.getSharedPreferences("halo_profiles", Context.MODE_PRIVATE)
    @Volatile var onPhoto: (() -> Unit)? = null
    fun key(name: String) = "p" + Integer.toHexString(name.trim().lowercase().hashCode())

    fun photoFile(ctx: Context, name: String) = java.io.File(java.io.File(ctx.filesDir, "avatars").apply { mkdirs() }, key(name) + ".png")

    fun activeName(ctx: Context): String = store(ctx).getString("activeName", "") ?: ""

    /** Settings file for the active profile. The first profile Halo ever sees keeps the original "halo" file, so nobody loses their setup. */
    fun file(ctx: Context): String {
        val s = store(ctx); val name = s.getString("activeName", "").orEmpty()
        if (name.isBlank()) return "halo"
        val k = key(name); val legacy = s.getString("legacyOwner", null)
        if (legacy == null) { s.edit().putString("legacyOwner", k).apply(); return "halo" }
        return if (k == legacy) "halo" else "halo_$k"
    }

    /** Suffix for per-profile folders ("" for the original profile). */
    fun suffix(ctx: Context): String = file(ctx).removePrefix("halo").let { if (it.isEmpty()) "" else it }

    /** True while a Google kids (parental-controlled) profile is active: Halo then leaves Home to Google TV's Kids screen. */
    fun isKids(ctx: Context): Boolean = store(ctx).getBoolean("activeKids", false)

    /** Google's picker labels kids profiles (e.g. "Name, Google kids profile, ..."). */
    fun looksKids(desc: String?): Boolean = desc != null && (desc.contains("kids profile", true) || desc.contains("kid profile", true) || desc.contains("supervised", true))

    /** [desc] is the picker's full description of the chosen profile. */
    fun setActive(ctx: Context, name: String, desc: String? = null) {
        val n = name.trim()
        if (n.isBlank()) return
        val s = store(ctx)
        if (desc != null) {
            val kids = looksKids(desc)
            if (kids != s.getBoolean("activeKids", false)) s.edit().putBoolean("activeKids", kids).commit()
            android.util.Log.d("HaloProfile", "active '" + n + "' kids=" + kids)
        }
        if (s.getString("activeName", "") == n) return
        // Make sure the very first profile claims the original settings before the active one changes.
        file(ctx)
        s.edit().putString("activeName", n).apply()
        if (s.getString("legacyOwner", null) == null) s.edit().putString("legacyOwner", key(n)).apply()
        onChanged?.invoke()
    }
}
