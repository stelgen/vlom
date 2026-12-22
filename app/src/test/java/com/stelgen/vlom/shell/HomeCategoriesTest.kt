package com.stelgen.vlom.shell

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** R-12: группировка тайтлов в Vista-категории старт-экрана. */
class HomeCategoriesTest {

    private fun tile(id: String, pkg: String? = null, web: String? = null) =
        HomeTile(id = id, label = id, packageName = pkg, webUrl = web)

    @Test
    fun `built-in tiles go to vista categories in order`() {
        val cats = HomeCategories.groups(
            listOf(
                tile(BuiltInTiles.MUSIC),
                tile(BuiltInTiles.PICTURES),
                tile(BuiltInTiles.VIDEO),
                tile(BuiltInTiles.WEATHER),
                tile(BuiltInTiles.FRIGATE),
                tile(BuiltInTiles.SETTINGS),
            ),
        )
        assertEquals(
            listOf(
                HomeCategories.TV_MOVIES,
                HomeCategories.MUSIC,
                HomeCategories.PICTURES_VIDEOS,
                HomeCategories.ONLINE_MEDIA,
                HomeCategories.TASKS,
            ),
            cats.map { it.label },
        )
        assertEquals(listOf(BuiltInTiles.VIDEO), cats[0].tiles.map { it.id })
    }

    @Test
    fun `media apps to tv-movies, unknown apps to tasks, web to online`() {
        val cats = HomeCategories.groups(
            listOf(
                tile("user.wink", pkg = "ru.rw.wink"),
                tile("custom.app", pkg = "com.custom.app"),
                tile("web.x", web = "https://x.example"),
            ),
        )
        assertTrue(cats.first { it.label == HomeCategories.TV_MOVIES }.tiles.any { it.id == "user.wink" })
        assertTrue(cats.first { it.label == HomeCategories.TASKS }.tiles.any { it.id == "custom.app" })
        assertTrue(cats.first { it.label == HomeCategories.ONLINE_MEDIA }.tiles.any { it.id == "web.x" })
    }

    @Test
    fun `empty groups are dropped and order preserved`() {
        val cats = HomeCategories.groups(listOf(tile(BuiltInTiles.MUSIC)))
        assertEquals(1, cats.size)
        assertEquals(HomeCategories.MUSIC, cats[0].label)
    }
}
