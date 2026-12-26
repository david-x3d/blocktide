package app.blockgrid.data

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** How the blocks are drawn; the names are part of the stored settings. */
enum class BlockStyle { GEM, FLAT, GLASS, PIXEL, ROUND }

data class Settings(
    val fairPieces: Boolean = true,
    val sound: Boolean = true,
    val haptics: Boolean = true,
    val particles: Boolean = true,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val amoled: Boolean = false,
    val blockStyle: BlockStyle = BlockStyle.GEM,
)
