/*
 * Copyright (C) 2026 minjaalfred
 *
 * This file is part of D-Player.
 *
 * D-Player is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * D-Player is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with D-Player.  If not, see <https://www.gnu.org/licenses/>.
 */
package com.dplayer.ui.settings

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dplayer.R
import com.dplayer.BuildConfig
import com.dplayer.ui.theme.DPlayerTheme

/**
 * Phase 11 — About screen.
 * Shows app version, license info, third-party notices, and support links.
 */
@OptIn(ExperimentalMaterial3Api::class)
class AboutActivity : ComponentActivity() {
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        setContent {
            DPlayerTheme {
                MaterialTheme {
                    Scaffold(
                        topBar = {
                            TopAppBar(
                                title = { Text(stringResource(R.string.about)) },
                                navigationIcon = {
                                    IconButton(onClick = { finish() }) {
                                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                                    }
                                }
                            )
                        }
                    ) { padding ->
                        AboutScreen(modifier = Modifier.padding(padding))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    
    Column(modifier = modifier.fillMaxSize()) {
        // App branding header card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        ) {
            Column(modifier = Modifier.padding(24.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Image(
                    painter = painterResource(R.drawable.ic_dplayer_logo),
                    contentDescription = "D-Player logo",
                    modifier = Modifier.size(72.dp),
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    "D-Player",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    stringResource(R.string.offline_music_player),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                    modifier = Modifier.padding(vertical = 2.dp, horizontal = 8.dp)
                ) {
                    Text(
                        "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Info cards in a scrollable column
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                AboutCard(
                    icon = Icons.Default.Info,
                    title = "App Info",
                    items = listOf(
                        AboutItem(stringResource(R.string.version), BuildConfig.VERSION_NAME),
                        AboutItem("Build Type", if (BuildConfig.DEBUG) "Debug" else "Release"),
                        AboutItem("Min SDK", "API 28 (Android 9)"),
                        AboutItem("Target SDK", "API 36 (Android 15)"),
                    )
                )
            }

            item {
                AboutCard(
                    icon = Icons.Default.Person,
                    title = "Developer",
                    items = listOf(
                        AboutItem("Developer", "minjaalfred"),
                    )
                )
            }

            item {
                AboutCard(
                    icon = Icons.Default.Description,
                    title = "License",
                    items = listOf(
                        AboutItem(stringResource(R.string.license), stringResource(R.string.full_version)),
                        AboutItem("Type", "GNU GPL v3.0"),
                    ),
                    actionLabel = if (BuildConfig.DEBUG) "View License Text" else null,
                    onActionClick = { /* Show license text dialog */ }
                )
            }

            item {
                ThirdPartyLicensesCard()
            }

            item {
                AboutCard(
                    icon = Icons.Default.SupportAgent,
                    title = stringResource(R.string.support),
                    items = listOf(),
                    actionLabel = "Contact Support",
                    onActionClick = {
                        val email = Intent(Intent.ACTION_SENDTO).apply {
                            data = Uri.parse("mailto:support@dplayer.app")
                            putExtra(Intent.EXTRA_SUBJECT, "D-Player Support Request")
                        }
                        if (email.resolveActivity(context.packageManager) != null) {
                            context.startActivity(email)
                        }
                    },
                    actionLabel2 = stringResource(R.string.share_app),
                    onActionClick2 = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "D-Player")
                            putExtra(
                                Intent.EXTRA_TEXT,
                                "Check out D-Player — a powerful offline music player! https://github.com/dplayer"
                            )
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Share D-Player"))
                    }
                )
            }

            item { Spacer(modifier = Modifier.height(32.dp)) }
        }
    }
}

/** A simple card showing a list of key-value pairs. */
@Composable
fun AboutCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    items: List<AboutItem>,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    actionLabel2: String? = null,
    onActionClick2: (() -> Unit)? = null,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium)
            }

            if (items.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                items.forEachIndexed { idx, item ->
                    AboutItemRow(item)
                    if (idx < items.lastIndex) Spacer(modifier = Modifier.height(4.dp))
                }
            }

            // Action buttons
            when {
                actionLabel != null && onActionClick != null && actionLabel2 != null && onActionClick2 != null -> {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(onClick = onActionClick, modifier = Modifier.weight(1f)) { Text(actionLabel) }
                        OutlinedButton(onClick = onActionClick2, modifier = Modifier.weight(1f)) { Text(actionLabel2) }
                    }
                }
                actionLabel != null && onActionClick != null -> {
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(onClick = onActionClick, modifier = Modifier.fillMaxWidth()) { Text(actionLabel) }
                }
            }
        }
    }
}

data class AboutItem(val label: String, val value: String)

@Composable
fun AboutItemRow(item: AboutItem) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            item.label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            item.value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/** Card listing third-party open-source licenses used by the app. */
@Composable
fun ThirdPartyLicensesCard() {
    val libs = listOf(
        "AndroidX Core & Compose" to "Apache-2.0",
        "Media3 (ExoPlayer)" to "Apache-2.0",
        "Room Database" to "Apache-2.0",
        "DataStore Preferences" to "Apache-2.0",
        "Kotlin Coroutines" to "Apache-2.0 / MIT",
        "OkHttp" to "Apache-2.0",
        "Coil (Image Loading)" to "MIT",
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Source, contentDescription = null, modifier = Modifier.size(24.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.third_party_licenses), style = MaterialTheme.typography.titleMedium)
            }

            Spacer(modifier = Modifier.height(12.dp))

            libs.forEachIndexed { idx, (name, license) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(name, style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = MaterialTheme.shapes.extraSmall,
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.3f),
                        modifier = Modifier.padding(vertical = 2.dp, horizontal = 6.dp)
                    ) {
                        Text(license, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                }
                if (idx < libs.lastIndex) Spacer(modifier = Modifier.height(4.dp))
            }
        }
    }
}


