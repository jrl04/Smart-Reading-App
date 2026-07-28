package com.sgbread.app.screens.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.sgbread.app.R
import com.sgbread.app.audio.AudioManager
import com.sgbread.app.data.Modules
import com.sgbread.app.ui.components.ActivityScaffold
import com.sgbread.app.ui.icons.FarmIcon
import com.sgbread.app.ui.theme.CreamWhite
import com.sgbread.app.ui.theme.RiceGreenDark
import com.sgbread.app.ui.theme.SgbReadTheme
import com.sgbread.app.ui.theme.TextBrown

/**
 * Reads versionName from the installed package rather than BuildConfig so this screen
 * doesn't require enabling the buildConfig feature flag for one label.
 */
@Composable
private fun appVersionName(): String {
    val context = LocalContext.current
    return remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "1.0"
    }
}

@Composable
fun AboutScreen(audio: AudioManager, onBack: () -> Unit) {
    val versionName = appVersionName()

    ActivityScaffold(title = "About SGB-READ", onBack = onBack, onReplayInstructions = null, audio = audio) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(padding)
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(R.drawable.logo),
                contentDescription = "SGB-READ logo",
                modifier = Modifier
                    .size(96.dp)
                    .clip(CircleShape)
            )

            Text(
                "SGB-READ",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = TextBrown,
                modifier = Modifier.padding(top = 12.dp)
            )
            Text(
                "Smart Guide for Basic Reading",
                style = MaterialTheme.typography.bodyMedium,
                color = TextBrown,
                textAlign = TextAlign.Center
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 20.dp)
                    .background(CreamWhite.copy(alpha = 0.92f), RoundedCornerShape(16.dp))
                    .padding(16.dp)
            ) {
                Text(
                    "A friendly farm-themed companion for early readers, built around the " +
                        "SGB-READ curriculum. Kids trace letters, listen for sounds, blend " +
                        "words, and explore digraphs alongside a growing rice farm -- with " +
                        "gentle spoken feedback for every answer.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextBrown
                )
            }

            Text(
                "What's Inside",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = TextBrown,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 20.dp, bottom = 8.dp)
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CreamWhite.copy(alpha = 0.92f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Modules.all.forEach { module ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        FarmIcon(module.icon, modifier = Modifier.size(32.dp))
                        Column {
                            Text(
                                "${module.number}. ${module.title}",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold,
                                color = TextBrown
                            )
                            Text(
                                "${module.activities.size} activities",
                                style = MaterialTheme.typography.bodySmall,
                                color = RiceGreenDark
                            )
                        }
                    }
                }
            }

            Text(
                "Version $versionName",
                style = MaterialTheme.typography.labelMedium,
                color = TextBrown,
                modifier = Modifier.padding(top = 24.dp)
            )
            Text(
                "Made with care for early readers on the farm.",
                style = MaterialTheme.typography.labelSmall,
                color = TextBrown,
                modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
            )
        }
    }
}

@Preview(device = "spec:width=360dp,height=800dp,orientation=portrait", showBackground = true)
@Composable
private fun AboutScreenPreview() {
    SgbReadTheme {
        AboutScreen(audio = AudioManager.getInstance(LocalContext.current), onBack = {})
    }
}
