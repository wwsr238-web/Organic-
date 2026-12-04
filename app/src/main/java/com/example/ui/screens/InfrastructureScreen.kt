package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Https
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VideoSettings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.EdgeNodeTelemetry
import com.example.model.TargetCountry
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.PolicyIntegrityBanner
import com.example.ui.theme.LocalTier1Colors
import com.example.viewmodel.DashboardViewModel
import com.example.viewmodel.EdgeBenchmarkUiState

@Composable
fun InfrastructureScreen(
    viewModel: DashboardViewModel,
    edgeState: EdgeBenchmarkUiState,
    modifier: Modifier = Modifier
) {
    val tier1Colors = LocalTier1Colors.current
    var inspectUrlInput by rememberSaveable { mutableStateOf("") }
    val urlValidation = remember(inspectUrlInput) {
        if (inspectUrlInput.isBlank()) null else viewModel.validateReelUrl(inspectUrlInput)
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(155.dp)
                        .clip(RoundedCornerShape(22.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_global_edge_hero),
                        contentDescription = "Distributed global edge server nodes",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Transparent,
                                        MaterialTheme.colorScheme.background.copy(alpha = 0.92f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp)
                    ) {
                        Text(
                            text = "Global Server Distribution",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Regional cloud CDN & TLS diagnostics across Tier-1 countries",
                            style = MaterialTheme.typography.bodySmall,
                            color = tier1Colors.cyanAccent
                        )
                    }
                }
            }

            item {
                GlassCard(highlighted = true) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Https,
                            contentDescription = null,
                            tint = tier1Colors.cyanAccent,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Secure Video URL Processing & Edge Probe",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Sanitize Instagram Reel links (strips tracking tokens, enforces HTTPS/TLS) and benchmark live HTTPS RTT from your device to regional Tier-1 cloud endpoints.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = inspectUrlInput,
                        onValueChange = { inspectUrlInput = it },
                        label = { Text("Reel URL to Inspect (Optional)") },
                        placeholder = { Text("https://www.instagram.com/reel/...") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Link,
                                contentDescription = null,
                                tint = tier1Colors.cyanAccent
                            )
                        },
                        singleLine = true,
                        isError = urlValidation != null && !urlValidation.valid,
                        supportingText = {
                            if (urlValidation != null) {
                                Text(
                                    text = if (urlValidation.valid) {
                                        "Clean HTTPS URL: ${urlValidation.sanitizedUrl}"
                                    } else {
                                        urlValidation.errorMessage ?: "Invalid URL"
                                    },
                                    color = if (urlValidation.valid) tier1Colors.verifiedGreen else MaterialTheme.colorScheme.error
                                )
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = tier1Colors.cyanAccent,
                            unfocusedBorderColor = tier1Colors.borderStroke
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edge_inspect_url_input")
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    GradientPrimaryButton(
                        text = if (edgeState is EdgeBenchmarkUiState.Running) {
                            "Probing Regional Nodes..."
                        } else {
                            "Run Live Multi-Region Edge Benchmark"
                        },
                        onClick = {
                            viewModel.runGlobalEdgeBenchmark(
                                reelUrl = inspectUrlInput.takeIf { it.isNotBlank() },
                                countries = TargetCountry.entries
                            )
                        },
                        enabled = edgeState !is EdgeBenchmarkUiState.Running,
                        icon = Icons.Rounded.NetworkCheck,
                        testTag = "run_edge_benchmark_button"
                    )
                }
            }

            when (edgeState) {
                is EdgeBenchmarkUiState.Idle -> {
                    item {
                        GlassCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.CloudQueue,
                                    contentDescription = null,
                                    tint = tier1Colors.cyanAccent,
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "5 Tier-1 Regional Edge Endpoints Ready",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    Text(
                                        text = "Tap the button above to measure real HTTPS latency to Virginia (US), London (UK), Frankfurt (DE), Montreal (CA), and Sydney (AU).",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
                is EdgeBenchmarkUiState.Running -> {
                    item {
                        GlassCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    strokeWidth = 2.5.dp,
                                    color = tier1Colors.cyanAccent
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = "Measuring live TLS handshakes & edge RTT...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }
                    }
                }
                is EdgeBenchmarkUiState.Error -> {
                    item {
                        GlassCard {
                            Text(
                                text = edgeState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
                is EdgeBenchmarkUiState.Ready -> {
                    val report = edgeState.report
                    item {
                        GlassCard(highlighted = true) {
                            Text(
                                text = "Live Network Diagnostic Summary",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                DiagnosticPill(
                                    label = "Active Edge PoP",
                                    value = report.activeEdgePop,
                                    modifier = Modifier.weight(1f)
                                )
                                DiagnosticPill(
                                    label = "Fastest Route",
                                    value = "${report.fastestRegion} (${report.fastestLatencyMs}ms)",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (report.urlVerified) Icons.Rounded.Security else Icons.Rounded.WarningAmber,
                                        contentDescription = null,
                                        tint = if (report.urlVerified) tier1Colors.verifiedGreen else tier1Colors.cautionAmber,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "${report.tlsVersion} • ${report.urlStatusMessage}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    items(report.nodes, key = { it.country.code }) { node ->
                        EdgeNodeCard(node = node)
                    }
                }
            }

            item {
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.VideoSettings,
                            contentDescription = null,
                            tint = tier1Colors.violetAccent,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Video Delivery Speed Checklist",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    DeliverySpecRow("Resolution & Aspect", "1080 × 1920 px (9:16 vertical) for zero server downscale")
                    DeliverySpecRow("Codec & Container", "H.264 High Profile or HEVC MP4 with fast-start moov atom")
                    DeliverySpecRow("Target Bitrate", "6–10 Mbps CBR/VBR (30 or 60 fps) + AAC 48 kHz audio")
                    DeliverySpecRow("Zero Artificial Traffic", "CDN routing accelerates asset checks only — never auto-plays Reels")
                }
            }

            item {
                PolicyIntegrityBanner(
                    title = "Anti-Manipulation Guarantee",
                    body = "Servers are strictly used for secure HTTPS validation, edge latency optimization, and creator analytics storage — never to simulate views or manipulate Instagram metrics."
                )
            }
        }
    }
}

@Composable
private fun DiagnosticPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val tier1Colors = LocalTier1Colors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, tier1Colors.borderStroke)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                color = tier1Colors.cyanAccent,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun EdgeNodeCard(node: EdgeNodeTelemetry) {
    val tier1Colors = LocalTier1Colors.current
    GlassCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Text(
                    text = node.country.flagEmoji,
                    style = MaterialTheme.typography.headlineSmall
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = node.country.edgeRegion,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${node.country.displayName} • ${node.country.timezoneLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Surface(
                shape = CircleShape,
                color = if (node.reachable) {
                    tier1Colors.verifiedGreen.copy(alpha = 0.16f)
                } else {
                    MaterialTheme.colorScheme.errorContainer
                }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Icon(
                        imageVector = if (node.reachable) Icons.Rounded.Speed else Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = if (node.reachable) tier1Colors.verifiedGreen else MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (node.reachable) "${node.latencyMs} ms" else "Offline",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (node.reachable) tier1Colors.verifiedGreen else MaterialTheme.colorScheme.error
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "${node.protocol} • ${node.note}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun DeliverySpecRow(label: String, value: String) {
    val tier1Colors = LocalTier1Colors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = tier1Colors.verifiedGreen,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(16.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
