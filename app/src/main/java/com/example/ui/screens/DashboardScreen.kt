package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CampaignStatus
import com.example.model.ReelCampaign
import com.example.model.TargetCountry
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.ui.components.FreePlatformBadgeRow
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.PolicyIntegrityBanner
import com.example.ui.components.TargetCountrySelector
import com.example.ui.components.formatCompactCount
import com.example.ui.theme.LocalTier1Colors
import com.example.viewmodel.DashboardViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    campaignsState: UiState<List<ReelCampaign>>,
    profileState: UiState<UserProfile?>,
    isSubmitting: Boolean,
    onOpenAccountSheet: () -> Unit,
    onNavigateToDiscovery: (ReelCampaign?) -> Unit,
    onNavigateToAnalytics: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tier1Colors = LocalTier1Colors.current
    var reelUrlInput by rememberSaveable { mutableStateOf("") }
    var titleInput by rememberSaveable { mutableStateOf("") }
    var nicheInput by rememberSaveable { mutableStateOf("") }
    var selectedCountries by remember {
        mutableStateOf(listOf(TargetCountry.USA, TargetCountry.UK, TargetCountry.CANADA))
    }

    val urlValidation = remember(reelUrlInput) {
        if (reelUrlInput.isBlank()) null else viewModel.validateReelUrl(reelUrlInput)
    }

    val campaigns = (campaignsState as? UiState.Success)?.data.orEmpty()
    val profile = (profileState as? UiState.Success)?.data
    val activeCount = campaigns.count { it.parsedStatus() == CampaignStatus.ACTIVE }
    val authorizedCampaigns = campaigns.filter { it.hasAuthorizedAnalytics() }
    val totalVerifiedViews = authorizedCampaigns.sumOf { it.totalVerifiedViews }
    val avgLatencyMs = campaigns.filter { it.cdnLatencyMs > 0L }
        .takeIf { it.isNotEmpty() }
        ?.map { it.cdnLatencyMs }
        ?.average()
        ?.toLong()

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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        FreePlatformBadgeRow()
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Creator Command",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        val greeting = profile?.displayName?.takeIf { it.isNotBlank() } ?: "Creator"
                        Text(
                            text = "Welcome back, $greeting",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onOpenAccountSheet,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("account_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccountCircle,
                            contentDescription = "Account & Policy Settings",
                            tint = tier1Colors.cyanAccent,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
            }

            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_audience_discovery_banner),
                        contentDescription = "Tier1 Reach creator analytics wave background",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(148.dp)
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.background.copy(alpha = 0.85f),
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Performance Snapshot",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            KpiTile(
                                label = "Active Reels",
                                value = activeCount.toString(),
                                icon = Icons.Rounded.RocketLaunch,
                                modifier = Modifier.weight(1f)
                            )
                            KpiTile(
                                label = "Verified Views",
                                value = if (authorizedCampaigns.isEmpty()) "Pending" else formatCompactCount(totalVerifiedViews),
                                icon = Icons.Rounded.Visibility,
                                modifier = Modifier.weight(1f)
                            )
                            KpiTile(
                                label = "Edge RTT",
                                value = if (avgLatencyMs != null) "${avgLatencyMs}ms" else "--",
                                icon = Icons.Rounded.Speed,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            item {
                GlassCard(highlighted = true) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Submit Instagram Reel",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Public URL only — never asks for your Instagram password.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            tint = tier1Colors.cyanAccent,
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedTextField(
                        value = reelUrlInput,
                        onValueChange = { reelUrlInput = it },
                        label = { Text("Instagram Reel URL") },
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
                                        "Sanitized HTTPS • Shortcode: ${urlValidation.shortcode}"
                                    } else {
                                        urlValidation.errorMessage ?: "Invalid Reel URL"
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
                            .testTag("reel_url_input")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = titleInput,
                        onValueChange = { titleInput = it },
                        label = { Text("Campaign Title") },
                        placeholder = { Text("e.g., Morning Coffee Pour-Over Reel") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = tier1Colors.cyanAccent,
                            unfocusedBorderColor = tier1Colors.borderStroke
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("campaign_title_input")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = nicheInput,
                        onValueChange = { nicheInput = it },
                        label = { Text("Content Niche / Topic") },
                        placeholder = { Text("e.g., Specialty coffee, minimal lifestyle, tech setups") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = tier1Colors.cyanAccent,
                            unfocusedBorderColor = tier1Colors.borderStroke
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("niche_topic_input")
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "Target Tier-1 Countries (${selectedCountries.size}/5)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    TargetCountrySelector(
                        selectedCountries = selectedCountries,
                        onToggleCountry = { country ->
                            selectedCountries = if (country in selectedCountries) {
                                if (selectedCountries.size > 1) selectedCountries - country else selectedCountries
                            } else {
                                selectedCountries + country
                            }
                        }
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    GradientPrimaryButton(
                        text = if (isSubmitting) "Verifying Edge & Saving..." else "Launch Campaign & Check Edge",
                        onClick = {
                            viewModel.submitReelCampaign(
                                rawUrl = reelUrlInput,
                                title = titleInput,
                                nicheTopic = nicheInput,
                                selectedCountries = selectedCountries,
                                onCreated = {
                                    reelUrlInput = ""
                                    titleInput = ""
                                    nicheInput = ""
                                }
                            )
                        },
                        enabled = !isSubmitting,
                        icon = Icons.Rounded.RocketLaunch,
                        testTag = "submit_campaign_button"
                    )
                }
            }

            item {
                PolicyIntegrityBanner(
                    title = "Delivery vs. Distribution Distinction",
                    body = "Global edge servers optimize video URL validation and regional routing speed only. Instagram's own organic algorithm determines real audience distribution — we never simulate views or guarantee reach."
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recent Reel Campaigns",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    TextButton(
                        onClick = onNavigateToAnalytics,
                        modifier = Modifier.testTag("view_all_campaigns_button")
                    ) {
                        Text("Analytics & History", color = tier1Colors.cyanAccent)
                    }
                }
            }

            when (campaignsState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = tier1Colors.cyanAccent)
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        GlassCard {
                            Text(
                                text = campaignsState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
                is UiState.Success -> {
                    if (campaigns.isEmpty()) {
                        item {
                            GlassCard {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CloudDone,
                                        contentDescription = null,
                                        tint = tier1Colors.cyanAccent,
                                        modifier = Modifier.size(40.dp)
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = "No Reel Campaigns Yet",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Paste an Instagram Reel link above to verify regional edge readiness and build a Tier-1 organic discovery plan.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(campaigns.take(4), key = { it.id }) { campaign ->
                            CampaignSummaryCard(
                                campaign = campaign,
                                onDiscoverClick = { onNavigateToDiscovery(campaign) },
                                onAnalyticsClick = onNavigateToAnalytics
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiTile(
    label: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    val tier1Colors = LocalTier1Colors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.background.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, tier1Colors.borderStroke.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tier1Colors.cyanAccent,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CampaignSummaryCard(
    campaign: ReelCampaign,
    onDiscoverClick: () -> Unit,
    onAnalyticsClick: () -> Unit
) {
    val tier1Colors = LocalTier1Colors.current
    GlassCard(
        modifier = Modifier
            .clickable { onAnalyticsClick() }
            .testTag("campaign_card_${campaign.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = campaign.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = campaign.nicheTopic,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = CircleShape,
                color = when (campaign.parsedStatus()) {
                    CampaignStatus.ACTIVE -> tier1Colors.verifiedGreen.copy(alpha = 0.16f)
                    CampaignStatus.PAUSED -> tier1Colors.cautionAmber.copy(alpha = 0.16f)
                    else -> MaterialTheme.colorScheme.surface
                }
            ) {
                Text(
                    text = campaign.status,
                    style = MaterialTheme.typography.labelSmall,
                    color = when (campaign.parsedStatus()) {
                        CampaignStatus.ACTIVE -> tier1Colors.verifiedGreen
                        CampaignStatus.PAUSED -> tier1Colors.cautionAmber
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            campaign.targetCountries.forEach { name ->
                val country = TargetCountry.fromDisplayName(name)
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Text(
                        text = "${country.flagEmoji} ${country.displayName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = if (campaign.cdnVerified) tier1Colors.verifiedGreen else tier1Colors.cautionAmber,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "${campaign.cdnEdgeRegion} • ${campaign.cdnLatencyMs}ms",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(
                onClick = onDiscoverClick,
                modifier = Modifier.testTag("discover_for_${campaign.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = tier1Colors.cyanAccent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (campaign.aiHashtags.isEmpty()) "Discover Tags" else "View Blueprint",
                    color = tier1Colors.cyanAccent
                )
            }
        }
    }
}
