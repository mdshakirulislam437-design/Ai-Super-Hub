package com.example.ui.components.video

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BurstMode
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.MovieCreation
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.VideoStudioStrings
import com.example.video.VideoProjectType
import com.example.video.VideoStudioRoutes

data class VideoCreationOption(
    val type: VideoProjectType,
    val route: String,
    val icon: ImageVector,
    val title: (VideoStudioStrings) -> String,
    val description: (VideoStudioStrings) -> String
)

fun videoCreationOptions(): List<VideoCreationOption> = listOf(
    VideoCreationOption(
        type = VideoProjectType.TEXT_TO_VIDEO,
        route = VideoStudioRoutes.TEXT_TO_VIDEO,
        icon = Icons.Outlined.MovieCreation,
        title = { it.textToVideoTitle },
        description = { it.textToVideoDesc }
    ),
    VideoCreationOption(
        type = VideoProjectType.IMAGE_TO_VIDEO,
        route = VideoStudioRoutes.IMAGE_TO_VIDEO,
        icon = Icons.Outlined.BurstMode,
        title = { it.imageToVideoTitle },
        description = { it.imageToVideoDesc }
    ),
    VideoCreationOption(
        type = VideoProjectType.SCRIPT_TO_VIDEO,
        route = VideoStudioRoutes.SCRIPT_TO_VIDEO,
        icon = Icons.AutoMirrored.Outlined.Article,
        title = { it.scriptToVideoTitle },
        description = { it.scriptToVideoDesc }
    ),
    VideoCreationOption(
        type = VideoProjectType.VIDEO_EDITOR,
        route = VideoStudioRoutes.VIDEO_EDITOR,
        icon = Icons.Outlined.ContentCut,
        title = { it.editVideoTitle },
        description = { it.editVideoDesc }
    ),
    VideoCreationOption(
        type = VideoProjectType.PHOTO_SLIDESHOW,
        route = VideoStudioRoutes.PHOTO_SLIDESHOW,
        icon = Icons.Outlined.Slideshow,
        title = { it.photoSlideshowTitle },
        description = { it.photoSlideshowDesc }
    ),
    VideoCreationOption(
        type = VideoProjectType.AI_VIDEO_ASSISTANT,
        route = VideoStudioRoutes.AI_VIDEO_ASSISTANT,
        icon = Icons.Outlined.AutoAwesome,
        title = { it.aiAssistantTitle },
        description = { it.aiAssistantDesc }
    )
)

fun VideoProjectType.iconVector(): ImageVector = when (this) {
    VideoProjectType.TEXT_TO_VIDEO -> Icons.Outlined.MovieCreation
    VideoProjectType.IMAGE_TO_VIDEO -> Icons.Outlined.BurstMode
    VideoProjectType.SCRIPT_TO_VIDEO -> Icons.AutoMirrored.Outlined.Article
    VideoProjectType.VIDEO_EDITOR -> Icons.Outlined.ContentCut
    VideoProjectType.PHOTO_SLIDESHOW -> Icons.Outlined.Slideshow
    VideoProjectType.AI_VIDEO_ASSISTANT -> Icons.Outlined.AutoAwesome
}

fun VideoProjectType.localizedTitle(strings: VideoStudioStrings): String = when (this) {
    VideoProjectType.TEXT_TO_VIDEO -> strings.textToVideoTitle
    VideoProjectType.IMAGE_TO_VIDEO -> strings.imageToVideoTitle
    VideoProjectType.SCRIPT_TO_VIDEO -> strings.scriptToVideoTitle
    VideoProjectType.VIDEO_EDITOR -> strings.editVideoTitle
    VideoProjectType.PHOTO_SLIDESHOW -> strings.photoSlideshowTitle
    VideoProjectType.AI_VIDEO_ASSISTANT -> strings.aiAssistantTitle
}

fun VideoProjectType.destinationRoute(): String = when (this) {
    VideoProjectType.TEXT_TO_VIDEO -> VideoStudioRoutes.TEXT_TO_VIDEO
    VideoProjectType.IMAGE_TO_VIDEO -> VideoStudioRoutes.IMAGE_TO_VIDEO
    VideoProjectType.SCRIPT_TO_VIDEO -> VideoStudioRoutes.SCRIPT_TO_VIDEO
    VideoProjectType.VIDEO_EDITOR -> VideoStudioRoutes.VIDEO_EDITOR
    VideoProjectType.PHOTO_SLIDESHOW -> VideoStudioRoutes.PHOTO_SLIDESHOW
    VideoProjectType.AI_VIDEO_ASSISTANT -> VideoStudioRoutes.AI_VIDEO_ASSISTANT
}

@Composable
fun VideoCreationCard(
    option: VideoCreationOption,
    strings: VideoStudioStrings,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardTitle = option.title(strings)
    val cardDesc = option.description(strings)

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 112.dp)
            .testTag("video_create_card_${option.type.wireId}")
    ) {
        Column(
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f))
            ) {
                Icon(
                    imageVector = option.icon,
                    contentDescription = cardTitle,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = cardTitle,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = cardDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
