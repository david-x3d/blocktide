package app.blockgrid.data

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class Settings(
    val fairPieces: Boolean = true,
    val sound: Boolean = true,
    val haptics: Boolean = true,
    val particles: Boolean = true,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val amoled: Boolean = false,
)
