package com.niro.antivirus.feature.report.vendor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.niro.antivirus.core.Formatters
import java.util.concurrent.ConcurrentHashMap

/**
 * Maps the engine names returned by VirusTotal (e.g. "BitDefenderTheta", "TrendMicro-HouseCall",
 * "Microsoft") to a logo in the local [VendorLogoData] database. Matching is automatic and tolerant:
 * names are lower-cased, stripped of punctuation and compared by prefix. Unknown vendors return null.
 */
object VendorLogoMatcher {
    const val MICROSOFT = "microsoft"

    /** Prefix (normalised engine name) -> logo id in [VendorLogoData]. */
    private val prefixRules: List<Pair<String, String>> = listOf(
        "google" to "google",
        "kaspersky" to "kaspersky",
        "avast" to "avast",
        "bitdefender" to "bitdefender",
        "mcafee" to "mcafee",
        "malwarebytes" to "malwarebytes",
        "trendmicro" to "trendmicro",
        "symantec" to "symantec",
        "fortinet" to "fortinet",
        "avira" to "avira",
        "paloalto" to "paloaltonetworks",
        "baidu" to "baidu",
        "alibaba" to "alibabacloud",
        "elastic" to "elastic",
    )

    fun normalize(engineName: String): String = engineName.lowercase().filter { it.isLetterOrDigit() }

    /** Returns the logo id for [engineName] or null when no licensed logo is available. */
    fun logoIdFor(engineName: String): String? {
        val n = normalize(engineName)
        if (n.startsWith("microsoft")) return MICROSOFT
        return prefixRules.firstOrNull { n.startsWith(it.first) }?.second
    }
}

private val vectorCache = ConcurrentHashMap<String, ImageVector>()

/** Builds (once) and caches the vector for a glyph, so scrolling long vendor lists stays cheap. */
private fun vectorFor(glyph: LogoGlyph): ImageVector = vectorCache.getOrPut(glyph.id) {
    ImageVector.Builder(
        name = glyph.id,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).addPath(
        pathData = PathParser().parsePathString(glyph.pathData).toNodes(),
        fill = SolidColor(Color.Black),
    ).build()
}

/** Small vendor logo on a subtle low-opacity brand-coloured tile; initials when no logo exists. */
@Composable
fun VendorLogo(engineName: String, modifier: Modifier = Modifier, size: Dp = 32.dp) {
    val id = remember(engineName) { VendorLogoMatcher.logoIdFor(engineName) }
    val shape = RoundedCornerShape(8.dp)
    val darkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.3f

    when {
        id == VendorLogoMatcher.MICROSOFT -> {
            Box(modifier.size(size).clip(shape).background(Color(0xFF00A4EF).copy(alpha = 0.12f)), Alignment.Center) {
                Canvas(Modifier.size(size * 0.5f)) {
                    val gap = this.size.width * 0.08f
                    val cell = (this.size.width - gap) / 2f
                    val s = Size(cell, cell)
                    drawRect(Color(0xFFF25022), Offset(0f, 0f), s)
                    drawRect(Color(0xFF7FBA00), Offset(cell + gap, 0f), s)
                    drawRect(Color(0xFF00A4EF), Offset(0f, cell + gap), s)
                    drawRect(Color(0xFFFFB900), Offset(cell + gap, cell + gap), s)
                }
            }
        }

        id != null && VendorLogoData.glyphs[id] != null -> {
            val glyph = VendorLogoData.glyphs.getValue(id)
            val brand = Color(glyph.brandColor)
            // Very dark brand colours would vanish on a dark surface, so use the text colour there.
            val tint = if (darkSurface && brand.luminance() < 0.08f) MaterialTheme.colorScheme.onSurface else brand
            Box(modifier.size(size).clip(shape).background(brand.copy(alpha = 0.14f)), Alignment.Center) {
                Icon(vectorFor(glyph), contentDescription = glyph.brandName, tint = tint, modifier = Modifier.size(size * 0.6f))
            }
        }

        else -> {
            Box(modifier.size(size).clip(shape).background(MaterialTheme.colorScheme.surfaceVariant), Alignment.Center) {
                Text(
                    Formatters.initials(engineName),
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = (size.value * 0.34f).sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
