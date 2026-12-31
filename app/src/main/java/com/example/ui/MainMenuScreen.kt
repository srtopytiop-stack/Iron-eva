package com.example.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsMma
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.R
import com.example.engine.CombatEngine
import com.example.i18n.AppLanguage
import com.example.i18n.UiText
import com.example.model.GameMode
import com.example.model.RenderDebugFlags
import com.example.ui.theme.ForgeCyan
import com.example.ui.theme.ForgeEmber
import com.example.ui.theme.ForgeGold
import com.example.ui.theme.ForgeObsidian
import com.example.ui.theme.ForgeSteelBorder
import com.example.ui.theme.ForgeSurface
import com.example.ui.theme.ForgeTextMuted
import com.example.ui.theme.ForgeTextPrimary

@Composable
fun MainMenuScreen(
    dioramaEngine: CombatEngine,
    debugFlags: RenderDebugFlags,
    text: UiText,
    language: AppLanguage,
    onToggleLanguage: () -> Unit,
    onStartMode: (GameMode) -> Unit,
    onOpenStudio: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize().background(ForgeObsidian)) {
        // Live OpenGL ES 3.0 CPU vs CPU duel diorama background
        ForgeGLSurface(
            engine = dioramaEngine,
            debugFlags = debugFlags,
            modifier = Modifier.fillMaxSize()
        )

        // Contrast scrim so menu controls pop effortlessly over the live fight
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            ForgeObsidian.copy(alpha = 0.72f),
                            ForgeObsidian.copy(alpha = 0.34f),
                            ForgeObsidian.copy(alpha = 0.88f)
                        )
                    )
                )
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            val isWide = maxWidth >= 600.dp

            // Top utility bar (EN/AR toggle + Settings)
            Row(
                modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MenuLogoBadge(
                        contentDescription = text.appTitle,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.5.dp, ForgeEmber.copy(alpha = 0.8f), RoundedCornerShape(10.dp))
                    )
                    Column {
                        Text(
                            text = text.appTitle,
                            style = MaterialTheme.typography.titleLarge.copy(
                                color = ForgeTextPrimary,
                                letterSpacing = 1.6.sp
                            )
                        )
                        Text(
                            text = text.appSubtitle,
                            style = MaterialTheme.typography.labelSmall.copy(color = ForgeCyan)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = ForgeSurface.copy(alpha = 0.82f),
                        modifier = Modifier
                            .border(1.dp, ForgeSteelBorder, RoundedCornerShape(20.dp))
                            .clickable(onClick = onToggleLanguage)
                            .testTag("lang_toggle_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.Language, contentDescription = text.language, tint = ForgeGold, modifier = Modifier.size(18.dp))
                            Text(
                                text = if (language == AppLanguage.EN) "العربية" else "EN",
                                style = MaterialTheme.typography.labelLarge.copy(color = ForgeTextPrimary)
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = ForgeSurface.copy(alpha = 0.82f),
                        modifier = Modifier
                            .size(48.dp)
                            .border(1.dp, ForgeSteelBorder, CircleShape)
                            .clickable(onClick = onOpenSettings)
                            .testTag("settings_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Settings, contentDescription = text.settingsTitle, tint = ForgeTextPrimary, modifier = Modifier.size(22.dp))
                        }
                    }
                }
            }

            // Bottom arcade mode selector deck (adaptive grid on portrait vs row on landscape)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .widthIn(max = 820.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MenuModeTile(text.arcadeMode, Icons.Rounded.EmojiEvents, ForgeGold, "mode_arcade", Modifier.weight(1f)) { onStartMode(GameMode.ARCADE) }
                        MenuModeTile(text.versusMode, Icons.Rounded.SportsMma, ForgeEmber, "mode_versus", Modifier.weight(1f)) { onStartMode(GameMode.VERSUS) }
                        MenuModeTile(text.trainingMode, Icons.Rounded.FitnessCenter, ForgeCyan, "mode_training", Modifier.weight(1f)) { onStartMode(GameMode.TRAINING) }
                        MenuModeTile(text.studioMode, Icons.Rounded.Build, Color(0xFFA855F7), "mode_studio", Modifier.weight(1f), onOpenStudio)
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MenuModeTile(text.arcadeMode, Icons.Rounded.EmojiEvents, ForgeGold, "mode_arcade", Modifier.weight(1f)) { onStartMode(GameMode.ARCADE) }
                        MenuModeTile(text.versusMode, Icons.Rounded.SportsMma, ForgeEmber, "mode_versus", Modifier.weight(1f)) { onStartMode(GameMode.VERSUS) }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MenuModeTile(text.trainingMode, Icons.Rounded.FitnessCenter, ForgeCyan, "mode_training", Modifier.weight(1f)) { onStartMode(GameMode.TRAINING) }
                        MenuModeTile(text.studioMode, Icons.Rounded.Build, Color(0xFFA855F7), "mode_studio", Modifier.weight(1f), onOpenStudio)
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuModeTile(
    title: String,
    icon: ImageVector,
    accent: Color,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ForgeSurface.copy(alpha = 0.88f),
        modifier = modifier
            .height(68.dp)
            .border(1.5.dp, accent.copy(alpha = 0.82f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.22f), Color.Transparent)))
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.20f))
                    .border(1.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(22.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    color = ForgeTextPrimary,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 2
            )
        }
    }
}

@Composable
private fun MenuLogoBadge(
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var logoBitmap by remember { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(context) {
        val decoded = withContext(Dispatchers.IO) {
            val opts = BitmapFactory.Options().apply { inSampleSize = 8 }
            BitmapFactory.decodeResource(
                context.resources,
                R.drawable.iron_fist_icon_1798710260808,
                opts
            )?.asImageBitmap()
        }
        logoBitmap = decoded
    }

    val bmp = logoBitmap
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = contentDescription,
            modifier = modifier
        )
    } else {
        Box(
            modifier = modifier.background(ForgeSurface),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.SportsMma,
                contentDescription = contentDescription,
                tint = ForgeEmber,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
