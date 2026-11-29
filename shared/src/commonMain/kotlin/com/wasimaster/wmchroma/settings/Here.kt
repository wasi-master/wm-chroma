package com.wasimaster.wmchroma.settings

import com.wasimaster.wmchroma.prefs.Setting

// Settings for what only a phone has. They stay in the registry, so a settings file made on a
// phone goes through here and back unchanged, but their rows and pages are not shown.

private val PHONE_ONLY = setOf(
    S.wideGamut, S.averaging, S.lockOnWhite, S.cameraSample, S.torch, S.historyFromCapture, S.keepPhotos, S.screenTrigger, S.bigLoupe,
    S.androidBackup, S.readClipboard, S.shake, S.haptics, S.hapticDetents, S.hapticDrag, S.hapticConfirm, S.hapticStrength,
).mapTo(HashSet()) { it.key }

val Setting<*>.isHere: Boolean get() = key !in PHONE_ONLY && page != Page.SYSTEM.route

/** Pages with a setting shown, and About. */
val pagesHere: List<Page> by lazy { Page.entries.filter { page -> page == Page.ABOUT || S.onPage(page.route).any { it.isHere } } }

/** A choice setting's options without the phone's wallpaper colours. */
fun optionsHere(s: Setting<*>, options: List<Pair<String, Int>>): List<Pair<String, Int>> =
    if (s.key == S.look.key) options.filter { it.first != "WALLPAPER" } else options
