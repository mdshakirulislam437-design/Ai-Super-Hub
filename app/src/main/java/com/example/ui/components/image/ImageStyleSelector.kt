package com.example.ui.components.image

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Animation
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ColorLens
import androidx.compose.material.icons.outlined.CropSquare
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.Forest
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.image.ImageProviderCapabilityInfo
import com.example.image.ImageStyle
import kotlin.math.ceil

@Composable
fun ImageStyleSelector(
    styles: List<ImageStyle>,
    selectedStyle: ImageStyle,
    onSelectStyle: (ImageStyle) -> Unit,
    headerLabel: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = headerLabel,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .testTag("image_style_selector")
        ) {
            styles.forEach { style ->
                FilterChip(
                    selected = style == selectedStyle,
                    onClick = { onSelectStyle(style) },
                    shape = RoundedCornerShape(12.dp),
                    leadingIcon = {
                        Icon(
                            imageVector = styleIcon(style),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text(style.label) },
                    modifier = Modifier.testTag("image_style_${style.wireId}")
                )
            }
        }
    }
}

@Composable
fun ImageProviderAndModelBar(
    providerHeader: String,
    providers: List<ImageProviderCapabilityInfo>,
    selectedProviderId: String,
    selectedModelId: String?,
    availableModels: List<String>,
    onSelectProvider: (String) -> Unit,
    onSelectModel: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = providerHeader,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .testTag("image_provider_selector")
        ) {
            val anyConnected = providers.any { it.available }
            FilterChip(
                selected = selectedProviderId == "auto",
                onClick = { onSelectProvider("auto") },
                shape = RoundedCornerShape(12.dp),
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = {
                    Text(if (anyConnected) "Auto" else "Auto (Offline)")
                },
                modifier = Modifier.testTag("image_provider_auto")
            )
            providers.forEach { cap ->
                FilterChip(
                    selected = selectedProviderId.equals(cap.providerId, ignoreCase = true),
                    onClick = { onSelectProvider(cap.providerId) },
                    shape = RoundedCornerShape(12.dp),
                    leadingIcon = if (cap.available) {
                        {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    } else null,
                    label = {
                        val suffix = if (cap.available) "" else " · Setup needed"
                        Text("${cap.displayName}$suffix")
                    },
                    modifier = Modifier.testTag("image_provider_${cap.providerId}")
                )
            }
        }

        if (availableModels.isNotEmpty() && selectedProviderId != "auto") {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .testTag("image_model_selector")
            ) {
                FilterChip(
                    selected = selectedModelId == null,
                    onClick = { onSelectModel(null) },
                    shape = RoundedCornerShape(12.dp),
                    label = { Text("Default model") }
                )
                availableModels.forEach { model ->
                    FilterChip(
                        selected = selectedModelId == model,
                        onClick = { onSelectModel(model) },
                        shape = RoundedCornerShape(12.dp),
                        label = { Text(model) }
                    )
                }
            }
        }
    }
}

/**
 * UI-only checkerboard backdrop drawn behind genuinely transparent alpha PNGs in preview.
 * Never written into saved/exported image files.
 */
@Composable
fun TransparencyCheckerboardBox(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val light = MaterialTheme.colorScheme.surfaceContainerLow
    val dark = MaterialTheme.colorScheme.surfaceContainerHighest
    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val tile = 14.dp.toPx()
            val cols = ceil(size.width / tile).toInt()
            val rows = ceil(size.height / tile).toInt()
            for (r in 0..rows) {
                for (c in 0..cols) {
                    val color = if ((r + c) % 2 == 0) light else dark
                    drawRect(
                        color = color,
                        topLeft = Offset(c * tile, r * tile),
                        size = Size(tile, tile)
                    )
                }
            }
        }
        content()
    }
}

fun styleIcon(style: ImageStyle): ImageVector = when (style) {
    ImageStyle.REALISTIC -> Icons.Outlined.CameraAlt
    ImageStyle.ARTISTIC -> Icons.Outlined.Palette
    ImageStyle.ILLUSTRATION -> Icons.Outlined.Draw
    ImageStyle.CARTOON -> Icons.Outlined.Face
    ImageStyle.ANIME -> Icons.Outlined.Animation
    ImageStyle.CINEMATIC -> Icons.Outlined.Movie
    ImageStyle.THREE_D -> Icons.Outlined.ViewInAr
    ImageStyle.MINIMALIST -> Icons.Outlined.CropSquare
    ImageStyle.WATERCOLOR -> Icons.Outlined.ColorLens
    ImageStyle.DIGITAL_ART -> Icons.Outlined.Brush
    ImageStyle.PHOTOGRAPHY -> Icons.Outlined.PhotoCamera
    ImageStyle.OIL_PAINTING -> Icons.Outlined.Palette
    ImageStyle.POSTER -> Icons.Outlined.Layers
    ImageStyle.LOGO_CONCEPT -> Icons.Outlined.Verified
    ImageStyle.PRODUCT_PHOTOGRAPHY -> Icons.Outlined.Inventory2
    ImageStyle.NATURE -> Icons.Outlined.Forest
    ImageStyle.DOCUMENTARY -> Icons.Outlined.Public
}
