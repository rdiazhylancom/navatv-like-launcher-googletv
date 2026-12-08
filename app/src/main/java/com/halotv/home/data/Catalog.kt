package com.halotv.home.data

/** Hand-written blurbs for well-known TV apps. Text is original; logos come from the installed apps themselves. */
data class CatalogEntry(val category: String, val description: String, val rank: Int)

object Catalog {
    const val MOVIES = "Movies & TV"
    const val VIDEO = "Video"
    const val LIVE = "Live TV"
    const val MUSIC = "Music"
    const val GAMES = "Games"
    const val ANIME = "Anime"
    const val SPORTS = "Sports"
    const val TOOLS = "Tools"
    const val OTHER = "Apps"

    val categoryOrder = listOf(MOVIES, VIDEO, LIVE, ANIME, SPORTS, MUSIC, GAMES, TOOLS, OTHER)

    private val known = mapOf(
        "com.netflix.ninja" to CatalogEntry(MOVIES, "Series, films and documentaries you can watch anytime.", 1),
        "com.hulu.livingroomplus" to CatalogEntry(MOVIES, "Current-season episodes, originals and hit movies.", 2),
        "com.amazon.amazonvideo.livingroom" to CatalogEntry(MOVIES, "Movies, series and Amazon Originals.", 3),
        "com.disney.disneyplus" to CatalogEntry(MOVIES, "Disney, Pixar, Marvel, Star Wars and National Geographic.", 4),
        "com.wbd.stream" to CatalogEntry(MOVIES, "HBO originals, blockbuster films and series.", 5),
        "com.hbo.hbonow" to CatalogEntry(MOVIES, "HBO originals, blockbuster films and series.", 5),
        "com.peacocktv.peacockandroid" to CatalogEntry(MOVIES, "NBC shows, live sports and Peacock originals.", 6),
        "com.cbs.ott" to CatalogEntry(MOVIES, "CBS shows, Paramount films and live sports.", 7),
        "com.apple.atve.androidtv.appletv" to CatalogEntry(MOVIES, "Apple Originals: award-winning series and films.", 8),
        "com.google.android.youtube.tv" to CatalogEntry(VIDEO, "Videos, creators and music from around the world.", 9),
        "com.google.android.youtube.tvunplugged" to CatalogEntry(LIVE, "Live TV from major broadcast and cable networks.", 10),
        "com.google.android.apps.youtube.unplugged" to CatalogEntry(LIVE, "Live TV from major broadcast and cable networks.", 10),
        "com.tubitv" to CatalogEntry(MOVIES, "Thousands of free movies and shows.", 11),
        "tv.pluto.android" to CatalogEntry(LIVE, "Free live channels and on-demand movies.", 12),
        "com.plexapp.android" to CatalogEntry(MOVIES, "Your media library, plus free movies and live TV.", 13),
        "com.crunchyroll.crunchyroid" to CatalogEntry(ANIME, "The world's largest anime library.", 14),
        "tv.twitch.android.app" to CatalogEntry(VIDEO, "Live streams of games, music and more.", 15),
        "com.spotify.tv.android" to CatalogEntry(MUSIC, "Music and podcasts on the big screen.", 16),
        "com.google.android.youtube.tvmusic" to CatalogEntry(MUSIC, "Songs, albums and music videos.", 17),
        "com.vimeo.android.videoapp" to CatalogEntry(VIDEO, "High-quality videos from independent creators.", 18),
        "com.mubi" to CatalogEntry(MOVIES, "Hand-picked cinema from around the world.", 19),
        "com.espn.score_center" to CatalogEntry(SPORTS, "Live games, highlights and sports news.", 20),
        "com.fubo.firetv.screen" to CatalogEntry(SPORTS, "Live sports and TV channels.", 21),
        "com.sling" to CatalogEntry(LIVE, "Live TV channels without the cable box.", 22),
        "com.google.android.videos" to CatalogEntry(MOVIES, "Your purchased and rented movies and shows.", 23),
        "com.android.vending" to CatalogEntry(TOOLS, "Get more apps and games for your TV.", 90),
        "com.android.tv.settings" to CatalogEntry(TOOLS, "System settings for your TV.", 95),
        "com.google.android.tvlauncher" to CatalogEntry(TOOLS, "The original Google TV home screen.", 99),
        "com.google.android.apps.tv.launcherx" to CatalogEntry(TOOLS, "The original Google TV home screen.", 99),
    )

    fun entry(pkg: String): CatalogEntry? = known[pkg]
}
