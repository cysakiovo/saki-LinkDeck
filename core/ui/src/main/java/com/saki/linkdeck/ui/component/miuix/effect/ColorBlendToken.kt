// Modified by saki-LinkDeck, 2026-12-08: renamed package
// Mirrored from compose-miuix-ui example.
// License: Apache-2.0 — upstream compose-miuix-ui/miuix (https://github.com/miuix-kotlin-multiplatform/miuix redirects to compose-miuix-ui/miuix), example sources; root LICENSE is Apache-2.0.
// SPDX-License-Identifier: Apache-2.0

package com.saki.linkdeck.ui.component.miuix.effect

import androidx.compose.ui.graphics.Color
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode

object ColorBlendToken {

    val Pured_Regular_Light = listOf(
        BlendColorEntry(Color(0x340034F9), BlurBlendMode.Overlay),
        BlendColorEntry(Color(0xB3FFFFFF), BlurBlendMode.HardLight),
    )

    val Overlay_Thin_Light = listOf(
        BlendColorEntry(Color(0x4DA9A9A9), BlurBlendMode.Luminosity),
        BlendColorEntry(Color(0x1A9C9C9C), BlurBlendMode.PlusDarker),
    )
}
