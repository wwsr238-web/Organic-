package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CountryContentTip
import com.example.model.ReelCampaign
import com.example.model.TargetCountry
import com.example.model.UiState
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.PolicyIntegrityBanner
import com.example.ui.components.TargetCountrySelector
import com.example.ui.theme.LocalTier1Colors
import com.example.viewmodel.DashboardViewModel
import com.example.viewmodel.DiscoveryUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiscoveryScreen(
    viewModel: DashboardViewModel,
    campaignsState: UiState<List<ReelCampaign>>,
    discoveryState: DiscoveryUiState,
    preselectedCampaignId: String?,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tier1Colors = LocalTier1Colors.current
    val campaigns = (campaignsState as? UiState.Success)?.data.orEmpty()

    var selectedCampaignId by rememberSaveable { mutableStateOf(preselectedCampaignId) }
    var customNiche by rememberSaveable { mutableStateOf("") }
    var customTitle by rememberSaveable { mutableStateOf("") }
    var selectedCountries by remember {
        mutableStateOf(listOf(TargetCountry.USA, TargetCountry.UK, TargetCountry.GERMANY))
    }

    val selectedCampaign = campaigns.firstOrNull { it.id == selectedCampaignId }

    LaunchedEffect(preselectedCampaignId) {
        if (preselectedCampaignId != null) {
            selectedCampaignId = preselectedCampaignId
        }
    }

    LaunchedEffect(selectedCampaign) {
        if (selectedCampaign != null) {
            customTitle = selectedCampaign.title
            customNiche = selectedCampaign.nicheTopic
            val mapped = selectedCampaign.targetCountries.map { TargetCountry.fromDisplayName(it) }
            if (mapped.isNotEmpty()) {
                selectedCountries = mapped.distinct()
            }
        }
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
                        .height(145.dp)
                        .clip(RoundedCornerShape(22.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_audience_discovery_banner),
                        contentDescription = "Organic audience discovery wave graphic",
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
                            text = "Real Audience Discovery",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Communities, clean hashtags & cultural tips per country",
                            style = MaterialTheme.typography.bodySmall,
                            color = tier1Colors.cyanAccent
                        )
                    }
                }
            }

            if (campaigns.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Link to Saved Campaign (Optional)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedCampaignId == null,
                                    onClick = { selectedCampaignId = null },
                                    label = { Text("Custom Draft") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                                    ),
                                    modifier = Modifier.testTag("discovery_draft_chip")
                                )
                            }
                            items(campaigns, key = { it.id }) { campaign ->
                                FilterChip(
                                    selected = selectedCampaignId == campaign.id,
                                    onClick = { selectedCampaignId = campaign.id },
                                    label = { Text(campaign.title) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                                    ),
                                    modifier = Modifier.testTag("discovery_campaign_chip_${campaign.id}")
                                )
                            }
                        }
                    }
                }
            }

            item {
                GlassCard(highlighted = true) {
                    Text(
                        text = "Organic Discovery Parameters",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = customTitle,
                        onValueChange = { customTitle = it },
                        label = { Text("Reel Title / Hook") },
                        placeholder = { Text("e.g., 30-Second Espresso Dial-In Guide") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = tier1Colors.cyanAccent,
                            unfocusedBorderColor = tier1Colors.borderStroke
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("discovery_title_input")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = customNiche,
                        onValueChange = { customNiche = it },
                        label = { Text("Niche / Audience Topic") },
                        placeholder = { Text("e.g., Home barista, indie SaaS, trail running") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = tier1Colors.cyanAccent,
                            unfocusedBorderColor = tier1Colors.borderStroke
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("discovery_niche_input")
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Target Tier-1 Audiences",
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
                        text = if (discoveryState is DiscoveryUiState.Loading) {
                            "Generating Country Strategy..."
                        } else if (selectedCampaign != null) {
                            "Generate & Save to Campaign"
                        } else {
                            "Generate Organic Discovery Plan"
                        },
                        onClick = {
                            viewModel.generateAudienceDiscovery(
                                title = customTitle,
                                nicheTopic = customNiche,
                                countries = selectedCountries,
                                shortcode = selectedCampaign?.reelShortcode ?: "reel_draft",
                                saveToCampaignId = selectedCampaign?.id
                            )
                        },
                        enabled = discoveryState !is DiscoveryUiState.Loading,
                        icon = Icons.Rounded.AutoAwesome,
                        testTag = "generate_discovery_button"
                    )
                }
            }

            when (discoveryState) {
                is DiscoveryUiState.Idle -> {
                    if (selectedCampaign != null && selectedCampaign.aiHashtags.isNotEmpty()) {
                        item {
                            SavedCampaignBlueprintCard(
                                campaign = selectedCampaign,
                                onCopyHashtags = {
                                    copyToClipboard(
                                        context,
                                        selectedCampaign.aiHashtags.joinToString(" ")
                                    )
                                    onShowMessage("Copied ${selectedCampaign.aiHashtags.size} hashtags")
                                }
                            )
                        }
                    } else {
                        item {
                            PolicyIntegrityBanner(
                                title = "100% Organic Reach Strategy",
                                body = "Discover relevant local communities, culturally adapted hooks, and clean searchable hashtags without engagement pods, bots, or paid boosts."
                            )
                        }
                    }
                }
                is DiscoveryUiState.Loading -> {
                    item {
                        GlassCard {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    strokeWidth = 2.5.dp,
                                    color = tier1Colors.cyanAccent
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = "Building country-specific discovery blueprint...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }
                    }
                }
                is DiscoveryUiState.Error -> {
                    item {
                        GlassCard {
                            Text(
                                text = discoveryState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
                is DiscoveryUiState.Success -> {
                    val blueprint = discoveryState.blueprint
                    item {
                        GlassCard(highlighted = true) {
                            Text(
                                text = "Organic Positioning Summary",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = blueprint.organicSummary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (blueprint.combinedPeakWindow.isNotBlank()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.Schedule,
                                        contentDescription = null,
                                        tint = tier1Colors.cyanAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Cross-Region Window: ${blueprint.combinedPeakWindow}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = tier1Colors.cyanAccent
                                    )
                                }
                            }
                        }
                    }

                    item {
                        GlassCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.Tag,
                                        contentDescription = null,
                                        tint = tier1Colors.violetAccent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Curated Organic Hashtags (${blueprint.allHashtags.size})",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        copyToClipboard(context, blueprint.allHashtags.joinToString(" "))
                                        onShowMessage("Copied all hashtags to clipboard.")
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("copy_hashtags_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = "Copy all hashtags",
                                        tint = tier1Colors.cyanAccent
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                blueprint.allHashtags.forEach { tag ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                        border = BorderStroke(1.dp, tier1Colors.borderStroke),
                                        modifier = Modifier.clickable {
                                            copyToClipboard(context, tag)
                                            onShowMessage("Copied $tag")
                                        }
                                    ) {
                                        Text(
                                            text = tag,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = tier1Colors.cyanAccent,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    items(blueprint.countryTips) { tip ->
                        CountryTipCard(tip = tip)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CountryTipCard(tip: CountryContentTip) {
    val tier1Colors = LocalTier1Colors.current
    val country = TargetCountry.fromDisplayName(tip.country)
    GlassCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${country.flagEmoji}  ${tip.country}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Bold
            )
            if (tip.peakWindow.isNotBlank()) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Text(
                        text = tip.peakWindow,
                        style = MaterialTheme.typography.labelSmall,
                        color = tier1Colors.cyanAccent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = tip.localizationTip,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (tip.communities.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Groups,
                    contentDescription = null,
                    tint = tier1Colors.violetAccent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Communities: ${tip.communities.joinToString(" • ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
        }

        if (tip.hashtags.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                tip.hashtags.forEach { tag ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Text(
                            text = tag,
                            style = MaterialTheme.typography.labelSmall,
                            color = tier1Colors.cyanAccent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SavedCampaignBlueprintCard(
    campaign: ReelCampaign,
    onCopyHashtags: () -> Unit
) {
    val tier1Colors = LocalTier1Colors.current
    GlassCard(highlighted = true) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Saved Blueprint: ${campaign.title}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onCopyHashtags) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = "Copy saved hashtags",
                    tint = tier1Colors.cyanAccent
                )
            }
        }
        if (campaign.aiRecommendations.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = campaign.aiRecommendations,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (campaign.aiCommunities.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Target Communities: ${campaign.aiCommunities.joinToString(" • ")}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            campaign.aiHashtags.forEach { tag ->
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Text(
                        text = tag,
                        style = MaterialTheme.typography.labelSmall,
                        color = tier1Colors.cyanAccent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText("Tier1 Reach Hashtags", text))
}
